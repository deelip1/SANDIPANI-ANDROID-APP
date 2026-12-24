package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL
import com.example.data.model.EduPortalStatus
import com.example.data.model.MissingInfoScanReport
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.TransportMode
import com.example.data.model.UdiseStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.example.util.ClassSectionKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Dedicated repository contract for storing and retrieving [Student] records
 * (including name, roll number, class/section information, and full profile metadata)
 * backed by Cloud Firestore.
 */
interface StudentRepository {

    /** Streams all student records accessible to [userId] in real time, sorted by class, section, roll number, and name. */
    fun observeStudents(userId: String): Flow<List<Student>>

    /**
     * Streams ALL students belonging to the shared central school ([schoolOwnerId]) in real time.
     * Protected server-side by `isApprovedSchoolMember(resource.data.ownerId)` in Firestore Rules.
     */
    fun observeStudentsForSchool(userId: String, schoolOwnerId: String): Flow<List<Student>>

    /**
     * Streams ONLY students belonging to the caller's authorized [classSections] via scoped
     * Firestore queries (`whereEqualTo("ownerId", ...).whereEqualTo("className", ...).whereEqualTo("section", ...)`).
     * Emits an empty list immediately with zero Firestore reads when [classSections] is empty.
     */
    fun observeStudentsForClassSections(
        userId: String,
        schoolOwnerId: String,
        classSections: List<ClassSectionKey>
    ): Flow<List<Student>>

    /** Streams student records for a specific [className] (and optional [section]) in real time. */
    fun observeStudentsByClass(
        userId: String,
        className: String,
        section: String? = null
    ): Flow<List<Student>>

    /** Streams a single student record by [studentId] in real time. */
    fun observeStudentById(userId: String, studentId: String): Flow<Student?>

    /**
     * Streams ONLY the specific verified [studentIds] belonging to [schoolOwnerId] using per-document
     * listeners. Enforces database-level privacy for Parent (multiple linked children) and Student
     * (self-only) accounts — emits emptyList immediately with zero Firestore reads when [studentIds] is empty.
     */
    fun observeStudentsByIds(
        userId: String,
        schoolOwnerId: String,
        studentIds: List<String>
    ): Flow<List<Student>>

    /**
     * Streams student records accessible to [userId] filtered by free-text [query]
     * (name, class, section, roll number, parent name, IDs, village, bus route),
     * optional [className], and optional [section].
     */
    fun observeFilteredStudents(
        userId: String,
        query: String = "",
        className: String? = null,
        section: String? = null
    ): Flow<List<Student>>

    /** One-shot retrieval of all student records accessible to [userId]. */
    suspend fun getStudents(userId: String): Result<List<Student>>

    /** One-shot retrieval of all student records in the shared central school ([schoolOwnerId]). */
    suspend fun getStudentsForSchool(userId: String, schoolOwnerId: String): Result<List<Student>>

    /** One-shot search of student records in Firestore by [query], [className], and [section]. */
    suspend fun searchStudents(
        userId: String,
        query: String = "",
        className: String? = null,
        section: String? = null
    ): Result<List<Student>>

    /**
     * Scans student documents directly from Cloud Firestore (optionally scoped by [className]
     * and [section]) and produces a [MissingInfoScanReport] highlighting missing Aadhaar, mobile,
     * Samagra ID, and other profile fields.
     */
    suspend fun scanStudentsMissingInfo(
        userId: String,
        className: String? = null,
        section: String? = null,
        schoolOwnerId: String? = null
    ): Result<MissingInfoScanReport>

    /** One-shot retrieval of student records belonging to [className] (and optional [section]). */
    suspend fun getStudentsByClass(
        userId: String,
        className: String,
        section: String? = null
    ): Result<List<Student>>

    /** One-shot retrieval of a single student record by its Firestore document [studentId]. */
    suspend fun getStudentById(studentId: String): Result<Student?>

    /** Finds a student by [className], [section], and [rollNo] within the user's accessible records. */
    suspend fun findStudentByRollNumber(
        userId: String,
        className: String,
        section: String,
        rollNo: String
    ): Result<Student?>

    /** Creates and stores a new [Student] document in Firestore and returns its generated document ID. */
    suspend fun createStudent(
        student: Student,
        ownerId: String,
        authorizedUids: List<String>
    ): Result<String>

    /** Batch-imports multiple [Student] records in Firestore chunks of 200 and returns the count written. */
    suspend fun importStudentsBatch(
        students: List<Student>,
        ownerId: String,
        authorizedUids: List<String>
    ): Result<Int>

    /**
     * Safely reconciles matched students in-place (preserving Firestore document IDs and all
     * Attendance / Dakshata / Exam links) and creates only genuinely new records in chunks of 200.
     * Returns `(updatedCount, addedCount)`.
     */
    suspend fun reconcileStudentsBatch(
        updates: List<Pair<Student, Student>>,
        additions: List<Student>,
        ownerId: String,
        authorizedUids: List<String>,
        effectiveRoleOverride: StaffRole? = null
    ): Result<Pair<Int, Int>>

    /** Updates changed fields between [existing] and [updated]. Restricted strictly to Admin or Principal roles. */
    suspend fun updateStudent(
        existing: Student,
        updated: Student,
        effectiveRoleOverride: StaffRole? = null
    ): Result<Unit>

    /** Permanently deletes a student record by [studentId]. Restricted strictly to Admin or Principal roles. */
    suspend fun deleteStudent(
        studentId: String,
        effectiveRoleOverride: StaffRole? = null
    ): Result<Unit>

    /**
     * Atomically updates ONLY `isMinority` and `minorityCommunity` (plus audit metadata)
     * across multiple existing student documents in Firestore chunks of 200 without modifying
     * Social Category, Attendance, Marks, or `createdAt`.
     */
    suspend fun bulkUpdateMinorityStatus(
        ownerId: String,
        updates: List<Triple<String, Boolean, String>>,
        effectiveRoleOverride: StaffRole? = null,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Result<Int>

    suspend fun loadStudentsPage(
        userId: String,
        schoolOwnerId: String,
        className: String? = null,
        section: String? = null,
        pageSize: Int = 60,
        cursor: DocumentSnapshot? = null
    ): Result<FirestoreCachedQueryStore.FirestorePageResult<Student>> =
        Result.success(FirestoreCachedQueryStore.FirestorePageResult(emptyList(), null, false))

    suspend fun getStudentFullMedia(studentId: String): Result<Pair<String, String>> =
        Result.success("" to "")
}

/**
 * Thrown (and wrapped in [Result.failure]) when a non-Admin, non-Principal user attempts to
 * Edit or Delete a student record in Firestore.
 */
class StudentRoleAccessDeniedException(message: String) : SecurityException(message)

/**
 * Cloud Firestore implementation of [StudentRepository] bound to the provisioned named database
 * (`R.string.firestore_database_id`). Enforces fail-fast authentication checks, server timestamps,
 * structured error reporting, and 1:1 parity with `firestore.rules`.
 */
class FirestoreStudentRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : StudentRepository {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Google साइन-इन आवश्यक है।")
        }
        return uid
    }

    private fun currentUserName(): String {
        val user = auth.currentUser
        return (user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")
            ?: "Staff").take(100)
    }

    private fun isBootstrapPrincipal(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(BOOTSTRAP_PRINCIPAL_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    /**
     * Resolves the authenticated user's authoritative role from Firestore `staff_profiles/{uid}`
     * (with verified bootstrap Principal and school owner fallback). Defaults to [StaffRole.TEACHER]
     * (least privilege) when no privileged role is found.
     */
    private suspend fun resolveAuthoritativeUserRole(uid: String): StaffRole {
        if (isBootstrapPrincipal()) return StaffRole.SUPER_ADMIN
        val profileSnap = FirestoreCacheConfigurator.safeGetDocument(
            db.collection(COLLECTION_STAFF_PROFILES).document(uid)
        )
        if (profileSnap != null && profileSnap.exists()) {
            return StaffRole.safeValueOf(profileSnap.getString("role"))
        }
        val settingsSnap = FirestoreCacheConfigurator.safeGetDocument(
            db.collection(COLLECTION_SCHOOL_SETTINGS).document(uid)
        )
        return if (settingsSnap != null && settingsSnap.exists()) StaffRole.PRINCIPAL else StaffRole.TEACHER
    }

    /**
     * Evaluates whether the active user is authorized to Edit or Delete a student record based on
     * their authoritative Firestore role and Principal-configured [com.example.data.model.SchoolSettings].
     * Note: [effectiveRoleOverride] can only downgrade privileges (e.g. Principal testing Teacher/Parent
     * mode) and can NEVER elevate a lower role.
     */
    private suspend fun requireAuthorizedForStudentMutation(
        uid: String,
        ownerId: String,
        isDelete: Boolean,
        actionLabel: String,
        effectiveRoleOverride: StaffRole?
    ): StaffRole {
        val authoritativeRole = resolveAuthoritativeUserRole(uid)
        val effectiveRole = resolveEffectiveRole(authoritativeRole, effectiveRoleOverride)
        if (effectiveRole.isAdminOrPrincipal) return effectiveRole

        val settingsSnap = if (ownerId.isNotBlank()) {
            FirestoreCacheConfigurator.safeGetDocument(
                db.collection(COLLECTION_SCHOOL_SETTINGS).document(ownerId)
            )
        } else {
            null
        }
        val settings = settingsSnap?.toObject(
            com.example.data.model.SchoolSettings::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        )
        val perms = settings?.let {
            com.example.data.model.EffectivePermissions.from(it, effectiveRole)
        }

        val allowed = if (isDelete) {
            perms?.canDeleteStudent == true
        } else {
            perms?.canEditAnyStudentField == true
        }
        if (!allowed) {
            throw StudentRoleAccessDeniedException(
                "अनुमति अस्वीकृत: प्रिंसिपल/एडमिन द्वारा '${effectiveRole.hindiLabel}' भूमिका के लिए $actionLabel अधिकार बंद है।"
            )
        }
        return effectiveRole
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    override fun observeStudents(userId: String): Flow<List<Student>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "students:auth:$uid",
                collectionGroup = COLLECTION_STUDENTS,
                queryProvider = {
                    db.collection(COLLECTION_STUDENTS)
                        .whereArrayContains("authorizedUids", uid)
                },
                mapper = { snapshot ->
                    Student.fromQuerySnapshot(snapshot).sortedWith(STUDENT_COMPARATOR)
                },
                onError = { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_STUDENTS, uid)
                }
            )
        )
    }

    override fun observeStudentsForSchool(userId: String, schoolOwnerId: String): Flow<List<Student>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "students:owner:$targetOwner",
                collectionGroup = COLLECTION_STUDENTS,
                queryProvider = {
                    db.collection(COLLECTION_STUDENTS)
                        .whereEqualTo("ownerId", targetOwner)
                },
                mapper = { snapshot ->
                    Student.fromQuerySnapshot(snapshot).sortedWith(STUDENT_COMPARATOR)
                },
                onError = { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_STUDENTS, uid)
                }
            )
        )
    }

    override fun observeStudentsForClassSections(
        userId: String,
        schoolOwnerId: String,
        classSections: List<ClassSectionKey>
    ): Flow<List<Student>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        val distinctScopes = classSections
            .filter { it.normalizedClass.isNotBlank() }
            .distinct()
        if (distinctScopes.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        val perClassFlows: List<Flow<List<Student>>> = distinctScopes.map { scopeKey ->
            val cls = scopeKey.normalizedClass
            val sec = scopeKey.normalizedSection
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "students:scope:$targetOwner:$cls:$sec",
                collectionGroup = COLLECTION_STUDENTS,
                queryProvider = {
                    db.collection(COLLECTION_STUDENTS)
                        .whereEqualTo("ownerId", targetOwner)
                        .whereEqualTo("className", cls)
                        .whereEqualTo("section", sec)
                },
                mapper = { snapshot ->
                    Student.fromQuerySnapshot(snapshot)
                },
                onError = { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, "$COLLECTION_STUDENTS/$cls-$sec", uid)
                }
            )
        }
        emitAll(
            combine(perClassFlows) { arrays ->
                arrays
                    .flatMap { it }
                    .distinctBy { it.id }
                    .sortedWith(STUDENT_COMPARATOR)
            }
        )
    }

    override fun observeStudentsByClass(
        userId: String,
        className: String,
        section: String?
    ): Flow<List<Student>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetClass = className.trim()
        val targetSection = section?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
        if (targetClass.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "students:auth:$uid:cls:$targetClass:${targetSection.orEmpty()}",
                collectionGroup = COLLECTION_STUDENTS,
                queryProvider = {
                    val base = db.collection(COLLECTION_STUDENTS)
                        .whereArrayContains("authorizedUids", uid)
                        .whereEqualTo("className", targetClass)
                    if (targetSection != null) base.whereEqualTo("section", targetSection) else base
                },
                mapper = { snapshot ->
                    Student.fromQuerySnapshot(snapshot).sortedWith(STUDENT_COMPARATOR)
                },
                onError = { error -> logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_STUDENTS, uid) }
            )
        )
    }

    override fun observeStudentById(userId: String, studentId: String): Flow<Student?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        require(studentId.isNotBlank()) { "अमान्य विद्यार्थी आईडी।" }
        val docPath = "$COLLECTION_STUDENTS/$studentId"
        emitAll(
            FirestoreCachedQueryStore.observeCachedDocument(
                cacheKey = "students:doc:$studentId",
                collectionGroup = COLLECTION_STUDENTS,
                docRefProvider = { db.collection(COLLECTION_STUDENTS).document(studentId) },
                mapper = { snap ->
                    Student.fromSnapshot(snap)
                },
                onError = { error ->
                    logStreamErrorIfActive(error, OperationType.GET, docPath, uid)
                }
            )
        )
    }

    override fun observeStudentsByIds(
        userId: String,
        schoolOwnerId: String,
        studentIds: List<String>
    ): Flow<List<Student>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim()
        val distinctIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
        if (targetOwner.isBlank() || distinctIds.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        val docFlows: List<Flow<Student?>> = distinctIds.map { sid ->
            FirestoreCachedQueryStore.observeCachedDocument(
                cacheKey = "students:doc:$targetOwner:$sid",
                collectionGroup = COLLECTION_STUDENTS,
                docRefProvider = { db.collection(COLLECTION_STUDENTS).document(sid) },
                mapper = { snap ->
                    Student.fromSnapshot(snap)?.takeIf { it.ownerId == targetOwner }
                },
                onError = { error ->
                    logStreamErrorIfActive(error, OperationType.GET, "$COLLECTION_STUDENTS/$sid", uid)
                }
            )
        }
        emitAll(
            combine(docFlows) { results ->
                results.filterNotNull().sortedWith(STUDENT_COMPARATOR)
            }
        )
    }

    override fun observeFilteredStudents(
        userId: String,
        query: String,
        className: String?,
        section: String?
    ): Flow<List<Student>> = observeStudents(userId).map { students ->
        students.filter { matchesSearchCriteria(it, query, className, section) }
    }

    override suspend fun getStudents(userId: String): Result<List<Student>> {
        return try {
            val uid = requireUserId()
            require(uid == userId) { "Session mismatch" }
            val query = db.collection(COLLECTION_STUDENTS)
                .whereArrayContains("authorizedUids", uid)
            val snapshot = FirestoreCacheConfigurator.safeGetQuery(query)
            val students = Student.fromQuerySnapshot(snapshot).sortedWith(STUDENT_COMPARATOR)
            Result.success(students)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_STUDENTS)
            Result.failure(e)
        }
    }

    override suspend fun getStudentsForSchool(userId: String, schoolOwnerId: String): Result<List<Student>> {
        return try {
            val uid = requireUserId()
            require(uid == userId) { "Session mismatch" }
            val targetOwner = schoolOwnerId.trim().ifBlank { uid }
            val query = db.collection(COLLECTION_STUDENTS)
                .whereEqualTo("ownerId", targetOwner)
            val snapshot = FirestoreCacheConfigurator.safeGetQuery(query)
            val students = Student.fromQuerySnapshot(snapshot).sortedWith(STUDENT_COMPARATOR)
            Result.success(students)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_STUDENTS)
            Result.failure(e)
        }
    }

    override suspend fun searchStudents(
        userId: String,
        query: String,
        className: String?,
        section: String?
    ): Result<List<Student>> = try {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetClass = className?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
        val targetSection = section?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
        var fsQuery: Query = db.collection(COLLECTION_STUDENTS).whereArrayContains("authorizedUids", uid)
        if (targetClass != null) fsQuery = fsQuery.whereEqualTo("className", targetClass)
        if (targetSection != null) fsQuery = fsQuery.whereEqualTo("section", targetSection)
        val snapshot = FirestoreCacheConfigurator.safeGetQuery(fsQuery.limit(200))
        val students = Student.fromQuerySnapshot(snapshot)
            .filter { matchesSearchCriteria(it, query, className, section) }
            .sortedWith(STUDENT_COMPARATOR)
        Result.success(students)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, COLLECTION_STUDENTS)
        Result.failure(e)
    }

    override suspend fun scanStudentsMissingInfo(
        userId: String,
        className: String?,
        section: String?,
        schoolOwnerId: String?
    ): Result<MissingInfoScanReport> = try {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId?.trim().orEmpty()
        val targetClass = className?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
        val targetSection = section?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
        var fsQuery: Query = if (targetOwner.isNotBlank()) {
            db.collection(COLLECTION_STUDENTS).whereEqualTo("ownerId", targetOwner)
        } else {
            db.collection(COLLECTION_STUDENTS).whereArrayContains("authorizedUids", uid)
        }
        if (targetClass != null) fsQuery = fsQuery.whereEqualTo("className", targetClass)
        if (targetSection != null) fsQuery = fsQuery.whereEqualTo("section", targetSection)
        val snapshot = FirestoreCacheConfigurator.safeGetQuery(fsQuery)
        val scoped = Student.fromQuerySnapshot(snapshot)
            .filter { matchesSearchCriteria(it, "", className, section) }
        Result.success(StudentMissingInfoScanner.analyze(scoped))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, COLLECTION_STUDENTS)
        Result.failure(e)
    }

    override suspend fun getStudentsByClass(
        userId: String,
        className: String,
        section: String?
    ): Result<List<Student>> {
        val targetClass = className.trim()
        val targetSection = section?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
        if (targetClass.isEmpty()) {
            return Result.failure(IllegalArgumentException("कक्षा चुनना आवश्यक है।"))
        }
        return try {
            val uid = requireUserId()
            require(uid == userId) { "Session mismatch" }
            var fsQuery: Query = db.collection(COLLECTION_STUDENTS)
                .whereArrayContains("authorizedUids", uid)
                .whereEqualTo("className", targetClass)
            if (targetSection != null) fsQuery = fsQuery.whereEqualTo("section", targetSection)
            val snapshot = FirestoreCacheConfigurator.safeGetQuery(fsQuery)
            val students = Student.fromQuerySnapshot(snapshot).sortedWith(STUDENT_COMPARATOR)
            Result.success(students)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_STUDENTS)
            Result.failure(e)
        }
    }

    override suspend fun loadStudentsPage(
        userId: String,
        schoolOwnerId: String,
        className: String?,
        section: String?,
        pageSize: Int,
        cursor: DocumentSnapshot?
    ): Result<FirestoreCachedQueryStore.FirestorePageResult<Student>> = runCatching {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        val cls = className?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
        val sec = section?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
        FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "stu_page_${targetOwner}_${cls.orEmpty()}_${sec.orEmpty()}",
            collectionGroup = COLLECTION_STUDENTS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                var q: Query = db.collection(COLLECTION_STUDENTS).whereEqualTo("ownerId", targetOwner)
                if (cls != null) q = q.whereEqualTo("className", cls)
                if (sec != null && cls != null) q = q.whereEqualTo("section", sec)
                q.orderBy("name", Query.Direction.ASCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { snap -> Student.fromSnapshot(snap) }
            },
            onError = { error -> logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_STUDENTS, uid) }
        )
    }

    override suspend fun getStudentFullMedia(studentId: String): Result<Pair<String, String>> = runCatching {
        requireUserId()
        val cleanId = studentId.trim()
        if (cleanId.isBlank()) return@runCatching "" to ""
        val mediaSnap = FirestoreCacheConfigurator.getCacheFirst(
            db.collection(COLLECTION_STUDENT_MEDIA).document(cleanId)
        )
        val photo = mediaSnap?.getString("photoBase64").orEmpty().trim()
        val parentsPhoto = mediaSnap?.getString("parentsPhotoBase64").orEmpty().trim()
        if (photo.isNotBlank() || parentsPhoto.isNotBlank()) {
            return@runCatching photo to parentsPhoto
        }
        val legacySnap = FirestoreCacheConfigurator.getCacheFirst(
            db.collection(COLLECTION_STUDENTS).document(cleanId)
        )
        legacySnap?.getString("photoBase64").orEmpty().trim() to
            legacySnap?.getString("parentsPhotoBase64").orEmpty().trim()
    }

    override suspend fun getStudentById(studentId: String): Result<Student?> {
        val docPath = "$COLLECTION_STUDENTS/$studentId"
        return try {
            requireUserId()
            require(studentId.isNotBlank()) { "अमान्य विद्यार्थी आईडी।" }
            val snap = FirestoreCacheConfigurator.safeGetDocument(
                db.collection(COLLECTION_STUDENTS).document(studentId)
            )
            val student = Student.fromSnapshot(snap)
            Result.success(student)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    override suspend fun findStudentByRollNumber(
        userId: String,
        className: String,
        section: String,
        rollNo: String
    ): Result<Student?> {
        val normalizedRoll = rollNo.trim()
        if (normalizedRoll.isEmpty()) return Result.success(null)
        return getStudentsByClass(userId, className, section).map { list ->
            list.firstOrNull { it.rollNo.trim().equals(normalizedRoll, ignoreCase = true) }
        }
    }

    override suspend fun createStudent(
        student: Student,
        ownerId: String,
        authorizedUids: List<String>
    ): Result<String> {
        var docPath = COLLECTION_STUDENTS
        return try {
            val uid = requireUserId()
            validateRequiredStudentFields(student)

            val docRef = db.collection(COLLECTION_STUDENTS).document()
            docPath = docRef.path
            val safeAuthorized = (authorizedUids + ownerId + uid).distinct().take(50)
            val staffName = currentUserName()
            val payload = buildCreatePayload(student, ownerId, safeAuthorized, uid, staffName)
            val mediaPayload = buildMediaPayloadIfNeeded(student, docRef.id, ownerId, safeAuthorized, uid)
            if (mediaPayload != null) {
                val batch = db.batch()
                batch.set(docRef, payload)
                batch.set(db.collection(COLLECTION_STUDENT_MEDIA).document(docRef.id), mediaPayload)
                FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
            } else {
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            }
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STUDENTS)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun importStudentsBatch(
        students: List<Student>,
        ownerId: String,
        authorizedUids: List<String>
    ): Result<Int> {
        return try {
            val uid = requireUserId()
            require(students.isNotEmpty()) { "इम्पोर्ट करने के लिए कोई विद्यार्थी नहीं है।" }
            val safeAuthorized = (authorizedUids + ownerId + uid).distinct().take(50)
            val staffName = currentUserName()
            var importedCount = 0

            students.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { stu ->
                    if (stu.name.trim().isNotEmpty() && stu.className.trim().isNotEmpty()) {
                        val normalized = if (stu.section.isBlank()) stu.copy(section = "A") else stu
                        val docRef = db.collection(COLLECTION_STUDENTS).document()
                        val payload = buildCreatePayload(normalized, ownerId, safeAuthorized, uid, staffName)
                        batch.set(docRef, payload)
                        importedCount++
                    }
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
            }
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STUDENTS)
            Result.success(importedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, COLLECTION_STUDENTS)
            Result.failure(e)
        }
    }

    override suspend fun reconcileStudentsBatch(
        updates: List<Pair<Student, Student>>,
        additions: List<Student>,
        ownerId: String,
        authorizedUids: List<String>,
        effectiveRoleOverride: StaffRole?
    ): Result<Pair<Int, Int>> {
        return try {
            val uid = requireUserId()
            requireAuthorizedForStudentMutation(
                uid = uid,
                ownerId = ownerId,
                isDelete = false,
                actionLabel = "सुधार एवं मिलान (Reconcile)",
                effectiveRoleOverride = effectiveRoleOverride
            )
            val safeAuthorized = (authorizedUids + ownerId + uid).distinct().take(50)
            val staffName = currentUserName()
            var updatedCount = 0
            var addedCount = 0

            // 1. Update matched students IN-PLACE preserving exact Firestore document ID & createdAt
            val validUpdates = updates.filter { (existing, _) -> existing.id.isNotBlank() }
            validUpdates.chunked(200).forEach { chunk ->
                val batch = db.batch()
                var opsInBatch = 0
                chunk.forEach { (existing, merged) ->
                    val diff = buildUpdateDiff(existing, merged)
                    if (diff.isNotEmpty()) {
                        diff["updatedByUid"] = uid
                        diff["updatedByName"] = staffName
                        diff["updatedAt"] = FieldValue.serverTimestamp()
                        batch.update(db.collection(COLLECTION_STUDENTS).document(existing.id), diff)
                        updatedCount++
                        opsInBatch++
                    }
                }
                if (opsInBatch > 0) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
                }
            }

            // 2. Add only genuinely new students not already in Firestore
            additions.chunked(200).forEach { chunk ->
                val batch = db.batch()
                var opsInBatch = 0
                chunk.forEach { stu ->
                    if (stu.name.trim().isNotEmpty() && stu.className.trim().isNotEmpty()) {
                        val normalized = if (stu.section.isBlank()) stu.copy(section = "A") else stu
                        val docRef = db.collection(COLLECTION_STUDENTS).document()
                        val payload = buildCreatePayload(normalized, ownerId, safeAuthorized, uid, staffName)
                        batch.set(docRef, payload)
                        addedCount++
                        opsInBatch++
                    }
                }
                if (opsInBatch > 0) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
                }
            }

            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STUDENTS)
            Result.success(updatedCount to addedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_STUDENTS/reconcile_batch")
            Result.failure(e)
        }
    }

    override suspend fun updateStudent(
        existing: Student,
        updated: Student,
        effectiveRoleOverride: StaffRole?
    ): Result<Unit> {
        val docPath = "$COLLECTION_STUDENTS/${existing.id}"
        return try {
            val uid = requireUserId()
            requireAuthorizedForStudentMutation(
                uid = uid,
                ownerId = existing.ownerId,
                isDelete = false,
                actionLabel = "एडिट (Edit)",
                effectiveRoleOverride = effectiveRoleOverride
            )
            require(existing.id.isNotBlank()) { "अमान्य विद्यार्थी आईडी।" }
            validateRequiredStudentFields(updated)

            val diff = buildUpdateDiff(existing, updated)
            val hasFullPhotoChange = (existing.photoBase64 != updated.photoBase64 || existing.parentsPhotoBase64 != updated.parentsPhotoBase64) &&
                (updated.photoBase64.isNotBlank() || updated.parentsPhotoBase64.isNotBlank()) &&
                updated.photoThumbnailBase64.isNotBlank()
            if (diff.isEmpty() && !hasFullPhotoChange) {
                return Result.success(Unit)
            }

            if (diff.isNotEmpty()) {
                diff["updatedByUid"] = uid
                diff["updatedByName"] = currentUserName()
                diff["updatedAt"] = FieldValue.serverTimestamp()
            }

            val studentRef = db.collection(COLLECTION_STUDENTS).document(existing.id)
            if (hasFullPhotoChange) {
                val mediaRef = db.collection(COLLECTION_STUDENT_MEDIA).document(existing.id)
                val existingMedia = FirestoreCacheConfigurator.safeGetDocument(mediaRef)
                val mediaPayload = hashMapOf<String, Any>(
                    "ownerId" to existing.ownerId,
                    "authorizedUids" to existing.authorizedUids.ifEmpty { listOf(existing.ownerId, uid) }.distinct().take(50),
                    "studentId" to existing.id,
                    "className" to updated.className.trim().take(20),
                    "section" to updated.section.trim().take(10),
                    "photoBase64" to updated.photoBase64.take(450000),
                    "parentsPhotoBase64" to updated.parentsPhotoBase64.take(250000),
                    "updatedByUid" to uid,
                    "createdAt" to (existingMedia?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val batch = db.batch()
                if (diff.isNotEmpty()) batch.update(studentRef, diff)
                batch.set(mediaRef, mediaPayload)
                FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
            } else {
                FirestoreCacheConfigurator.awaitOfflineSafe(studentRef.update(diff))
            }
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STUDENTS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteStudent(
        studentId: String,
        effectiveRoleOverride: StaffRole?
    ): Result<Unit> {
        val docPath = "$COLLECTION_STUDENTS/$studentId"
        return try {
            val uid = requireUserId()
            require(studentId.isNotBlank()) { "अमान्य विद्यार्थी आईडी।" }
            val existingSnap = FirestoreCacheConfigurator.safeGetDocument(
                db.collection(COLLECTION_STUDENTS).document(studentId)
            )
            val ownerId = existingSnap?.getString("ownerId").orEmpty()
            requireAuthorizedForStudentMutation(
                uid = uid,
                ownerId = ownerId,
                isDelete = true,
                actionLabel = "डिलीट (Delete)",
                effectiveRoleOverride = effectiveRoleOverride
            )
            val delBatch = db.batch()
            delBatch.delete(db.collection(COLLECTION_STUDENTS).document(studentId))
            delBatch.delete(db.collection(COLLECTION_STUDENT_MEDIA).document(studentId))
            FirestoreCacheConfigurator.awaitOfflineSafe(delBatch.commit())
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STUDENTS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun bulkUpdateMinorityStatus(
        ownerId: String,
        updates: List<Triple<String, Boolean, String>>,
        effectiveRoleOverride: StaffRole?,
        onProgress: ((completed: Int, total: Int) -> Unit)?
    ): Result<Int> {
        return try {
            val uid = requireUserId()
            requireAuthorizedForStudentMutation(
                uid = uid,
                ownerId = ownerId,
                isDelete = false,
                actionLabel = "अल्पसंख्यक वर्ग अपडेट (Minority Tagging)",
                effectiveRoleOverride = effectiveRoleOverride
            )
            val validUpdates = updates.filter { it.first.isNotBlank() }
            if (validUpdates.isEmpty()) return Result.success(0)

            val staffName = currentUserName()
            var updatedCount = 0
            val total = validUpdates.size
            onProgress?.invoke(0, total)

            validUpdates.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (studentId, isMin, rawCommunity) ->
                    val normalizedCommunity = if (isMin) {
                        val parsed = com.example.data.model.MinorityCommunity.safeValueOf(rawCommunity)
                        if (parsed == com.example.data.model.MinorityCommunity.NOT_APPLICABLE) {
                            com.example.data.model.MinorityCommunity.OTHER_MINORITY.canonicalValue
                        } else {
                            parsed.canonicalValue
                        }
                    } else {
                        ""
                    }
                    batch.update(
                        db.collection(COLLECTION_STUDENTS).document(studentId),
                        mapOf(
                            "isMinority" to isMin,
                            "minorityCommunity" to normalizedCommunity,
                            "updatedByUid" to uid,
                            "updatedByName" to staffName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    updatedCount++
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
                onProgress?.invoke(updatedCount, total)
            }
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STUDENTS)
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_STUDENTS/minority_batch")
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_STUDENTS = "students"
        const val COLLECTION_STUDENT_MEDIA = "student_media"
        const val COLLECTION_STAFF_PROFILES = "staff_profiles"
        const val COLLECTION_SCHOOL_SETTINGS = "school_settings"

        /**
         * Pure role check helper: returns true only for [StaffRole.ADMIN] or [StaffRole.PRINCIPAL].
         */
        fun canRoleEditOrDeleteStudent(role: StaffRole): Boolean = role.canEditOrDeleteStudents

        /**
         * Pure role check helper for raw Firestore role strings (e.g., "ADMIN", "PRINCIPAL", "TEACHER").
         */
        fun canRoleEditOrDeleteStudent(
            roleRaw: String?,
            isBootstrapPrincipal: Boolean = false
        ): Boolean = isBootstrapPrincipal || StaffRole.safeValueOf(roleRaw).canEditOrDeleteStudents

        /**
         * Combines the authoritative Firestore role with an optional UI preview override.
         * The override can only narrow permissions (e.g. Principal testing Teacher/Staff/Student/Parent)
         * and can NEVER escalate a lower-privilege user.
         */
        fun resolveEffectiveRole(
            authoritativeRole: StaffRole,
            overrideRole: StaffRole?
        ): StaffRole {
            if (overrideRole == null) return authoritativeRole
            val rank: (StaffRole) -> Int = {
                when (it) {
                    StaffRole.SUPER_ADMIN -> 8
                    StaffRole.PRINCIPAL -> 7
                    StaffRole.ADMIN -> 6
                    StaffRole.VICE_PRINCIPAL -> 5
                    StaffRole.WING_INCHARGE -> 4
                    StaffRole.COUNSELOR -> 4
                    StaffRole.CLASS_TEACHER -> 4
                    StaffRole.TEACHER -> 4
                    StaffRole.COMPUTER_OPERATOR -> 4
                    StaffRole.REPORT_VIEWER -> 3
                    StaffRole.STAFF -> 3
                    StaffRole.BUS_STAFF -> 2
                    StaffRole.BUS_INCHARGE -> 2
                    StaffRole.DRIVER -> 2
                    StaffRole.CONDUCTOR -> 2
                    StaffRole.PARENT -> 1
                    StaffRole.STUDENT -> 0
                }
            }
            return if (rank(overrideRole) < rank(authoritativeRole)) overrideRole else authoritativeRole
        }

        /**
         * Throws [StudentRoleAccessDeniedException] if [role] is neither [StaffRole.ADMIN] nor
         * [StaffRole.PRINCIPAL].
         */
        fun requireAdminOrPrincipalRole(role: StaffRole, actionLabel: String = "Edit / Delete") {
            if (!canRoleEditOrDeleteStudent(role)) {
                throw StudentRoleAccessDeniedException(
                    "अनुमति अस्वीकृत: विद्यार्थी रिकॉर्ड $actionLabel करने का अधिकार केवल Admin या Principal को है। (Only Admin or Principal roles can Edit or Delete student records.)"
                )
            }
        }

        val STUDENT_COMPARATOR: Comparator<Student> = compareBy<Student>(
            { classSortIndex(it.className) },
            { it.className },
            { it.section },
            { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE },
            { it.rollNo.trim() },
            { it.name.lowercase() }
        )

        private fun classSortIndex(className: String): Int {
            val idx = SCHOOL_CLASSES.indexOfFirst { it.equals(className.trim(), ignoreCase = true) }
            return if (idx >= 0) idx else (className.trim().toIntOrNull()?.plus(100) ?: 999)
        }

        internal fun validateRequiredStudentFields(student: Student) {
            require(student.name.trim().isNotEmpty()) { "विद्यार्थी का नाम आवश्यक है।" }
            require(student.className.trim().isNotEmpty()) { "कक्षा चुनना आवश्यक है।" }
            require(student.section.trim().isNotEmpty()) { "सेक्शन चुनना आवश्यक है।" }
        }

        /**
         * Evaluates whether [student] matches the given search [query] (supporting multi-token
         * queries across name, class, section, roll number, parent names, IDs, village, and bus route)
         * plus optional [className] and [section] filters.
         */
        fun matchesSearchCriteria(
            student: Student,
            query: String = "",
            className: String? = null,
            section: String? = null
        ): Boolean {
            val targetClass = className?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
            if (targetClass != null && !student.className.trim().equals(targetClass, ignoreCase = true)) {
                return false
            }

            val targetSection = section?.trim()?.takeIf { it.isNotEmpty() && !it.equals("ALL", ignoreCase = true) }
            if (targetSection != null && !student.section.trim().equals(targetSection, ignoreCase = true)) {
                return false
            }

            val tokens = query.trim().lowercase()
                .split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return true

            val cls = student.className.trim().lowercase()
            val sec = student.section.trim().lowercase()
            val searchableFields = listOf(
                student.name.lowercase(),
                cls,
                sec,
                "$cls-$sec",
                "$cls$sec",
                "class $cls",
                "class$cls",
                "कक्षा $cls",
                "section $sec",
                "सेक्शन $sec",
                student.rollNo.lowercase(),
                student.scholarNo.lowercase(),
                student.fatherName.lowercase(),
                student.motherName.lowercase(),
                student.mobileNumber.lowercase(),
                student.alternateMobile.lowercase(),
                student.email.lowercase(),
                student.aadhaarNumber.lowercase(),
                student.samagraId.lowercase(),
                student.apaarId.lowercase(),
                student.penNumber.lowercase(),
                student.villageName.lowercase(),
                student.address.lowercase(),
                student.busRouteNo.lowercase(),
                student.busStopName.lowercase()
            )

            return tokens.all { token ->
                searchableFields.any { field -> field.contains(token) }
            }
        }

        internal fun buildCreatePayload(
            student: Student,
            ownerId: String,
            safeAuthorized: List<String>,
            uid: String,
            staffName: String
        ): Map<String, Any> = mapOf(
            "ownerId" to ownerId,
            "authorizedUids" to safeAuthorized,
            "scholarNo" to student.scholarNo.trim().take(40),
            "rollNo" to student.rollNo.trim().take(20),
            "name" to student.name.trim().take(120),
            "fatherName" to student.fatherName.trim().take(120),
            "motherName" to student.motherName.trim().take(120),
            "dateOfBirth" to student.dateOfBirth.trim().take(20),
            "gender" to StudentGender.safeValueOf(student.gender).name,
            "category" to StudentCategory.safeValueOf(student.category).name,
            "isMinority" to student.isMinority,
            "minorityCommunity" to if (student.isMinority) {
                student.effectiveMinorityCommunity.canonicalValue.take(40)
            } else {
                ""
            },
            "bloodGroup" to student.bloodGroup.trim().take(10),
            "className" to student.className.trim().take(20),
            "section" to student.section.trim().take(10),
            "busRouteNo" to student.busRouteNo.trim().take(40),
            "busStopName" to student.busStopName.trim().take(120),
            "transportMode" to TransportMode.safeValueOf(student.transportMode).name,
            "previousSchool" to student.previousSchool.trim().take(200),
            "mobileNumber" to student.mobileNumber.trim().take(20),
            "alternateMobile" to student.alternateMobile.trim().take(20),
            "email" to student.email.trim().take(150),
            "villageName" to student.villageName.trim().take(100),
            "address" to student.address.trim().take(300),
            "aadhaarNumber" to student.aadhaarNumber.trim().take(20),
            "penNumber" to student.penNumber.trim().uppercase().take(24),
            "samagraId" to student.samagraId.trim().take(20),
            "apaarId" to student.apaarId.trim().take(20),
            "udiseStatus" to UdiseStatus.safeValueOf(student.udiseStatus).name,
            "eduPortalStatus" to EduPortalStatus.safeValueOf(student.eduPortalStatus).name,
            "photoBase64" to if (student.photoThumbnailBase64.isNotBlank()) "" else student.photoBase64.take(350000),
            "photoThumbnailBase64" to student.photoThumbnailBase64.take(65000),
            "parentsPhotoBase64" to if (student.photoThumbnailBase64.isNotBlank()) "" else student.parentsPhotoBase64.take(150000),
            "studentPhotoUrl" to student.studentPhotoUrl.trim().take(500),
            "parentsPhotoUrl" to student.parentsPhotoUrl.trim().take(500),
            "aadhaarCardDocRef" to student.aadhaarCardDocRef.trim().take(300),
            "previousMarksheetDocRef" to student.previousMarksheetDocRef.trim().take(300),
            "documentRefs" to student.documentRefs.entries
                .take(20)
                .associate { (k, v) -> k.take(60) to v.trim().take(300) },
            "documentCount" to 0L,
            "updatedByUid" to uid,
            "updatedByName" to staffName.take(100),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        internal fun buildUpdateDiff(existing: Student, updated: Student): MutableMap<String, Any> {
            val diff = mutableMapOf<String, Any>()
            fun putIfChanged(key: String, oldVal: String, newVal: String, maxLen: Int) {
                val trimmed = newVal.trim().take(maxLen)
                if (oldVal != trimmed) diff[key] = trimmed
            }

            putIfChanged("scholarNo", existing.scholarNo, updated.scholarNo, 40)
            putIfChanged("rollNo", existing.rollNo, updated.rollNo, 20)
            putIfChanged("name", existing.name, updated.name, 120)
            putIfChanged("fatherName", existing.fatherName, updated.fatherName, 120)
            putIfChanged("motherName", existing.motherName, updated.motherName, 120)
            putIfChanged("dateOfBirth", existing.dateOfBirth, updated.dateOfBirth, 20)

            val newGender = StudentGender.safeValueOf(updated.gender).name
            if (existing.gender != newGender) diff["gender"] = newGender

            val newCategory = StudentCategory.safeValueOf(updated.category).name
            if (existing.category != newCategory) diff["category"] = newCategory

            if (existing.isMinority != updated.isMinority) {
                diff["isMinority"] = updated.isMinority
            }
            val newMinorityCommunity = if (updated.isMinority) {
                updated.effectiveMinorityCommunity.canonicalValue.take(40)
            } else {
                ""
            }
            if (existing.minorityCommunity != newMinorityCommunity) {
                diff["minorityCommunity"] = newMinorityCommunity
            }

            putIfChanged("bloodGroup", existing.bloodGroup, updated.bloodGroup, 10)
            putIfChanged("className", existing.className, updated.className, 20)
            putIfChanged("section", existing.section, updated.section, 10)
            putIfChanged("busRouteNo", existing.busRouteNo, updated.busRouteNo, 40)
            putIfChanged("busStopName", existing.busStopName, updated.busStopName, 120)

            val newTransport = TransportMode.safeValueOf(updated.transportMode).name
            if (existing.transportMode != newTransport) diff["transportMode"] = newTransport

            putIfChanged("previousSchool", existing.previousSchool, updated.previousSchool, 200)
            putIfChanged("mobileNumber", existing.mobileNumber, updated.mobileNumber, 20)
            putIfChanged("alternateMobile", existing.alternateMobile, updated.alternateMobile, 20)
            putIfChanged("email", existing.email, updated.email, 150)
            putIfChanged("villageName", existing.villageName, updated.villageName, 100)
            putIfChanged("address", existing.address, updated.address, 300)
            putIfChanged("aadhaarNumber", existing.aadhaarNumber, updated.aadhaarNumber, 20)
            putIfChanged("penNumber", existing.penNumber, updated.penNumber.uppercase(), 24)
            putIfChanged("samagraId", existing.samagraId, updated.samagraId, 20)
            putIfChanged("apaarId", existing.apaarId, updated.apaarId, 20)

            val newUdise = UdiseStatus.safeValueOf(updated.udiseStatus).name
            if (existing.udiseStatus != newUdise) diff["udiseStatus"] = newUdise

            val newPortal = EduPortalStatus.safeValueOf(updated.eduPortalStatus).name
            if (existing.eduPortalStatus != newPortal) diff["eduPortalStatus"] = newPortal

            if (existing.photoThumbnailBase64 != updated.photoThumbnailBase64) {
                diff["photoThumbnailBase64"] = updated.photoThumbnailBase64.take(65000)
            }
            if (updated.photoThumbnailBase64.isNotBlank()) {
                if (existing.photoBase64.isNotBlank()) diff["photoBase64"] = ""
                if (existing.parentsPhotoBase64.isNotBlank()) diff["parentsPhotoBase64"] = ""
            } else {
                if (existing.photoBase64 != updated.photoBase64) {
                    diff["photoBase64"] = updated.photoBase64.take(350000)
                }
                if (existing.parentsPhotoBase64 != updated.parentsPhotoBase64) {
                    diff["parentsPhotoBase64"] = updated.parentsPhotoBase64.take(150000)
                }
            }
            putIfChanged("studentPhotoUrl", existing.studentPhotoUrl, updated.studentPhotoUrl, 500)
            putIfChanged("parentsPhotoUrl", existing.parentsPhotoUrl, updated.parentsPhotoUrl, 500)
            putIfChanged("aadhaarCardDocRef", existing.aadhaarCardDocRef, updated.aadhaarCardDocRef, 300)
            putIfChanged("previousMarksheetDocRef", existing.previousMarksheetDocRef, updated.previousMarksheetDocRef, 300)
            val sanitizedDocRefs = updated.documentRefs.entries
                .take(20)
                .associate { (k, v) -> k.take(60) to v.trim().take(300) }
            if (existing.documentRefs != sanitizedDocRefs) {
                diff["documentRefs"] = sanitizedDocRefs
            }
            return diff
        }

        internal fun buildMediaPayloadIfNeeded(
            student: Student,
            studentId: String,
            ownerId: String,
            safeAuthorized: List<String>,
            uid: String
        ): Map<String, Any>? {
            val hasFullPhoto = student.photoBase64.isNotBlank() || student.parentsPhotoBase64.isNotBlank()
            if (student.photoThumbnailBase64.isBlank() || !hasFullPhoto) return null
            return mapOf(
                "ownerId" to ownerId,
                "authorizedUids" to safeAuthorized,
                "studentId" to studentId,
                "className" to student.className.trim().take(20),
                "section" to student.section.trim().take(10),
                "photoBase64" to student.photoBase64.take(450000),
                "parentsPhotoBase64" to student.parentsPhotoBase64.take(250000),
                "updatedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
    }
}
