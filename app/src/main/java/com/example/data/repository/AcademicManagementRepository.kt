package com.example.data.repository

import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.firestore.isFirestorePermissionDenied
import com.example.data.firestore.toFriendlyAdminFirestoreError
import com.example.data.model.AppNotificationType
import com.example.data.model.AttendanceDelegation
import com.example.data.model.ClassSectionSubjectBatchItem
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.NotificationExpiryPreset
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherArrangement
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.util.GeneratedTimetableSlot
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Firestore repository managing:
 * - Class Teacher Assignments (`class_teacher_assignments`)
 * - Substitute Attendance Delegations (`attendance_delegations`)
 * - Teacher–Subject–Class Mappings (`teacher_subject_mappings`)
 * - School Timetable Entries (`timetable_entries`)
 */
class AcademicManagementRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) throw IllegalStateException("Google साइन-इन आवश्यक है।")
        return uid
    }

    private fun currentUserName(): String {
        val user = auth.currentUser
        return (user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")
            ?: "Principal").take(100)
    }

    private fun sanitizeId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)

    private fun safeAuthorizedList(authorizedUids: List<String>, ownerId: String, uid: String): List<String> =
        (authorizedUids + ownerId + uid).filter { it.isNotBlank() }.distinct().take(50)

    private val _permissionNotice = MutableStateFlow<String?>(null)
    val permissionNotice: StateFlow<String?> = _permissionNotice.asStateFlow()

    fun clearPermissionNotice() {
        _permissionNotice.value = null
    }

    private fun reportIfPermissionDenied(error: Throwable, path: String) {
        if (error.isFirestorePermissionDenied()) {
            _permissionNotice.value = error.toFriendlyAdminFirestoreError(
                fallbackMessage = "Firestore अनुमति आवश्यक है।",
                collectionHint = path.substringBefore("/")
            )
        }
    }

    // --- REALTIME STREAMS ---

    private inline fun <reified T : Any> observeWorkspaceCollection(
        collectionPath: String,
        userId: String,
        ownerId: String
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = ownerId.ifBlank { uid }

        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "${collectionPath}_$targetOwner",
                collectionGroup = collectionPath,
                queryProvider = { db.collection(collectionPath).whereEqualTo("ownerId", targetOwner) },
                mapper = { snap ->
                    snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                },
                onError = { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, collectionPath, uid)
                    reportIfPermissionDenied(error, collectionPath)
                }
            )
        )
    }

    fun observeClassTeacherAssignments(userId: String, ownerId: String): Flow<List<ClassTeacherAssignment>> =
        observeWorkspaceCollection<ClassTeacherAssignment>("class_teacher_assignments", userId, ownerId)
            .map { list ->
                list.sortedWith(
                    compareBy(
                        { it.className.toIntOrNull() ?: 99 },
                        { it.className },
                        { it.section }
                    )
                )
            }

    fun observeAttendanceDelegations(userId: String, ownerId: String): Flow<List<AttendanceDelegation>> =
        observeWorkspaceCollection<AttendanceDelegation>("attendance_delegations", userId, ownerId)
            .map { list ->
                list.sortedWith(compareByDescending<AttendanceDelegation> { it.active }.thenByDescending { it.dateIso })
            }

    fun observeTeacherSubjectMappings(userId: String, ownerId: String): Flow<List<TeacherSubjectMapping>> =
        observeWorkspaceCollection<TeacherSubjectMapping>("teacher_subject_mappings", userId, ownerId)
            .map { list ->
                list.sortedWith(
                    compareBy(
                        { it.className.toIntOrNull() ?: 99 },
                        { it.className },
                        { it.section },
                        { it.subjectName.lowercase() }
                    )
                )
            }

    fun observeTimetableEntries(userId: String, ownerId: String): Flow<List<TimetableEntry>> =
        observeWorkspaceCollection<TimetableEntry>("timetable_entries", userId, ownerId)
            .map { list ->
                list.sortedWith(
                    compareBy(
                        { it.dayEnum.sortOrder },
                        { it.periodNumber },
                        { it.className.toIntOrNull() ?: 99 },
                        { it.section }
                    )
                )
            }

    // --- CLASS TEACHER ASSIGNMENT WRITES ---

    suspend fun saveClassTeacherAssignment(
        ownerId: String,
        authorizedUids: List<String>,
        className: String,
        section: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        teacherEmail: String,
        teacherMobile: String,
        academicSession: String = "2026-27"
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanClass = className.trim().take(20)
        val cleanSection = section.trim().ifBlank { "A" }.uppercase().take(10)
        val cleanTeacherId = teacherUserId.trim().take(64)
        val cleanTeacherName = teacherName.trim().take(120)
        val cleanEmail = teacherEmail.trim().lowercase().take(150)
        val docId = sanitizeId("${ownerId}_${cleanClass}_${cleanSection}")
        val docPath = "class_teacher_assignments/$docId"
        return try {
            require(cleanClass.isNotBlank()) { "कक्षा चुनें।" }
            require(cleanTeacherId.length >= 2) { "मान्य शिक्षक ID आवश्यक है।" }
            require(cleanTeacherName.isNotBlank()) { "शिक्षक का नाम आवश्यक है।" }

            // Resolve teacherAuthUid from staff_profiles / registered_users if not provided yet
            var resolvedAuthUid = teacherAuthUid.trim().take(128)
            if (resolvedAuthUid.isBlank() && cleanEmail.contains("@")) {
                resolvedAuthUid = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection("staff_profiles")
                        .whereEqualTo("ownerId", ownerId)
                        .whereEqualTo("email", cleanEmail)
                        .limit(1)
                )?.documents?.firstOrNull()?.id.orEmpty()
            }
            if (resolvedAuthUid.isBlank() && cleanEmail.contains("@")) {
                resolvedAuthUid = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection(UserRegistrationRepository.COLLECTION)
                        .whereEqualTo("email", cleanEmail)
                        .limit(1)
                )?.documents?.firstOrNull()?.getString("linkedAuthUid").orEmpty()
            }

            val docRef = db.collection("class_teacher_assignments").document(docId)
            val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
            val safeAuthUids = safeAuthorizedList(authorizedUids + resolvedAuthUid, ownerId, uid)

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "authorizedUids" to safeAuthUids,
                "className" to cleanClass,
                "section" to cleanSection,
                "teacherUserId" to cleanTeacherId,
                "teacherAuthUid" to resolvedAuthUid,
                "teacherName" to cleanTeacherName,
                "teacherEmail" to cleanEmail,
                "teacherMobile" to teacherMobile.trim().take(20),
                "academicSession" to academicSession.trim().ifBlank { "2026-27" }.take(30),
                "assignmentType" to "CLASS_TEACHER",
                "active" to true,
                "assignedByUid" to uid,
                "assignedByName" to currentUserName(),
                "createdAt" to (existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection("class_teacher_assignments")

            // Keep school_settings, /users/{uid}, staff_profiles/{uid}, and teacher_permission_grants synchronized
            syncClassTeacherPermissionsToBackend(
                ownerId = ownerId,
                actorUid = uid,
                teacherAuthUid = resolvedAuthUid,
                teacherUserId = cleanTeacherId,
                teacherName = cleanTeacherName,
                teacherEmail = cleanEmail,
                className = cleanClass,
                section = cleanSection
            )
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection("teacher_permission_grants")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun syncClassTeacherPermissionsToBackend(
        ownerId: String,
        actorUid: String,
        teacherAuthUid: String,
        teacherUserId: String,
        teacherName: String,
        teacherEmail: String,
        className: String,
        section: String
    ) {
        val normKey = "${className.trim().uppercase()}_${section.trim().ifBlank { "A" }.uppercase()}"
        val cleanEmail = teacherEmail.trim().lowercase()

        // 1. Ensure teacher is authorized with TEACHER role in school_settings/{ownerId}
        runCatching {
            val settingsRef = db.collection("school_settings").document(ownerId)
            val snap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
            if (snap != null && snap.exists()) {
                val adminRoles = setOf("SUPER_ADMIN", "ADMIN", "PRINCIPAL", "VICE_PRINCIPAL")
                val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (teacherAuthUid.isNotBlank()) {
                    updates["authorizedUids"] = FieldValue.arrayUnion(teacherAuthUid)
                    @Suppress("UNCHECKED_CAST")
                    val roleByUid = ((snap.get("roleByUid") as? Map<String, Any?>) ?: emptyMap())
                        .mapNotNull { (k, v) -> (v as? String)?.let { k to it } }
                        .toMap()
                        .toMutableMap()
                    val existingUidRole = roleByUid[teacherAuthUid]
                    if (existingUidRole == null || existingUidRole !in adminRoles) {
                        roleByUid[teacherAuthUid] = com.example.data.model.StaffRole.TEACHER.name
                        updates["roleByUid"] = roleByUid
                    }
                }
                if (cleanEmail.contains("@")) {
                    updates["authorizedEmails"] = FieldValue.arrayUnion(cleanEmail)
                    @Suppress("UNCHECKED_CAST")
                    val roleByEmail = ((snap.get("roleByEmail") as? Map<String, Any?>) ?: emptyMap())
                        .mapNotNull { (k, v) -> (v as? String)?.let { k to it } }
                        .toMap()
                        .toMutableMap()
                    val existingEmailRole = roleByEmail[cleanEmail]
                    if (existingEmailRole == null || existingEmailRole !in adminRoles) {
                        roleByEmail[cleanEmail] = com.example.data.model.StaffRole.TEACHER.name
                        updates["roleByEmail"] = roleByEmail
                    }
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(settingsRef.update(updates))
            }
        }

        if (teacherAuthUid.isBlank()) return

        // 2. Sync /users/{teacherAuthUid} matching isValidUserAuthRole schema without removing existing assignments
        runCatching {
            val userRef = db.collection("users").document(teacherAuthUid)
            val userSnap = FirestoreCacheConfigurator.safeGetDocument(userRef)
            if (userSnap != null && userSnap.exists()) {
                @Suppress("UNCHECKED_CAST")
                val existingClasses = (userSnap.get("assignedClasses") as? List<String>).orEmpty()
                @Suppress("UNCHECKED_CAST")
                val existingSectionsOnly = (userSnap.get("assignedSections") as? List<String>).orEmpty()
                @Suppress("UNCHECKED_CAST")
                val existingSections = (userSnap.get("assignedClassSections") as? List<String>).orEmpty()
                val mergedClasses = (existingClasses + className).distinct().take(30)
                val mergedSectionsOnly = (existingSectionsOnly + section).distinct().take(20)
                val mergedSections = (existingSections + normKey).distinct().take(60)
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    userRef.update(
                        mapOf(
                            "isClassTeacher" to true,
                            "classTeacherClass" to className,
                            "classTeacherSection" to section,
                            "assignedClasses" to mergedClasses,
                            "assignedSections" to mergedSectionsOnly,
                            "assignedClassSections" to mergedSections,
                            "canMarkClassAttendance" to true,
                            "updatedByUid" to actorUid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    userRef.set(
                        mapOf(
                            "uid" to teacherAuthUid,
                            "ownerId" to ownerId,
                            "email" to cleanEmail,
                            "displayName" to teacherName.ifBlank { "Teacher" }.take(120),
                            "role" to com.example.data.model.StaffRole.TEACHER.name,
                            "accountStatus" to com.example.data.model.AccountStatus.APPROVED.name,
                            "isClassTeacher" to true,
                            "classTeacherClass" to className,
                            "classTeacherSection" to section,
                            "assignedClasses" to listOf(className),
                            "assignedSections" to listOf(section),
                            "assignedClassSections" to listOf(normKey),
                            "assignedBusRouteIds" to emptyList<String>(),
                            "assignedBusRouteNos" to emptyList<String>(),
                            "canMarkClassAttendance" to true,
                            "canMarkBusAttendance" to false,
                            "updatedByUid" to actorUid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }

        // 3. Sync /staff_profiles/{teacherAuthUid} Class Teacher fields (preserving other fields)
        runCatching {
            val profRef = db.collection("staff_profiles").document(teacherAuthUid)
            val profSnap = FirestoreCacheConfigurator.safeGetDocument(profRef)
            if (profSnap != null && profSnap.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    profRef.update(
                        mapOf(
                            "classTeacherClass" to className,
                            "classTeacherSection" to section,
                            "assignedClass" to className,
                            "assignedSection" to section,
                            "canMarkAttendance" to true,
                            "canAccessStudents" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }

        // 4. Sync /teacher_permission_grants/{ownerId}_{teacherAuthUid} preserving existing classSpecificGrants
        runCatching {
            val grantDocId = "${ownerId}_${teacherAuthUid}"
            val grantRef = db.collection("teacher_permission_grants").document(grantDocId)
            val grantSnap = FirestoreCacheConfigurator.safeGetDocument(grantRef)
            if (grantSnap != null && grantSnap.exists()) {
                @Suppress("UNCHECKED_CAST")
                val existingAdditional = (grantSnap.get("additionalClassTeacherSections") as? List<String>).orEmpty()
                val existingPrimaryCls = grantSnap.getString("classTeacherClass").orEmpty()
                val existingPrimarySec = grantSnap.getString("classTeacherSection").orEmpty()
                val additionalUpdated = if (existingPrimaryCls.isNotBlank() &&
                    !(existingPrimaryCls.equals(className, true) && existingPrimarySec.equals(section, true))
                ) {
                    (existingAdditional + "${existingPrimaryCls.trim().uppercase()}_${existingPrimarySec.trim().ifBlank { "A" }.uppercase()}").distinct().take(10)
                } else existingAdditional
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    grantRef.update(
                        mapOf(
                            "isClassTeacher" to true,
                            "classTeacherClass" to className,
                            "classTeacherSection" to section,
                            "additionalClassTeacherSections" to additionalUpdated,
                            "classSpecificGrants.$normKey" to mapOf(
                                "canViewStudents" to true,
                                "canViewAttendance" to true,
                                "canMarkAttendance" to true,
                                "canEditAttendanceBeforeLock" to true,
                                "canEditStudentProfile" to true,
                                "canUpdateStudentMobile" to true,
                                "canUpdateStudentAddress" to true,
                                "canUpdateStudentInfo" to true,
                                "canViewReports" to true,
                                "canExportReports" to true,
                                "canManageAssignedClasses" to true
                            ),
                            "updatedByUid" to actorUid,
                            "updatedByName" to currentUserName().take(100),
                            "updatedAtMillis" to System.currentTimeMillis(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    grantRef.set(
                        mapOf(
                            "ownerId" to ownerId,
                            "teacherUid" to teacherAuthUid,
                            "teacherUserId" to teacherUserId,
                            "teacherName" to teacherName,
                            "teacherEmail" to cleanEmail,
                            "isClassTeacher" to true,
                            "classTeacherClass" to className,
                            "classTeacherSection" to section,
                            "additionalClassTeacherSections" to emptyList<String>(),
                            "subjectAssignedClasses" to emptyList<String>(),
                            "globalViewStudents" to true,
                            "globalViewAttendance" to true,
                            "globalMarkAttendance" to false,
                            "globalEditAttendanceBeforeLock" to true,
                            "globalEditStudentProfile" to false,
                            "globalUpdateStudentMobile" to false,
                            "globalUpdateStudentAddress" to false,
                            "globalUpdateStudentInfo" to false,
                            "globalViewReports" to true,
                            "globalExportReports" to false,
                            "globalManageAssignedClasses" to false,
                            "classSpecificGrants" to mapOf(
                                normKey to mapOf(
                                    "canViewStudents" to true,
                                    "canViewAttendance" to true,
                                    "canMarkAttendance" to true,
                                    "canEditAttendanceBeforeLock" to true,
                                    "canEditStudentProfile" to true,
                                    "canUpdateStudentMobile" to true,
                                    "canUpdateStudentAddress" to true,
                                    "canUpdateStudentInfo" to true,
                                    "canViewReports" to true,
                                    "canExportReports" to true,
                                    "canManageAssignedClasses" to true
                                )
                            ),
                            "updatedByUid" to actorUid,
                            "updatedByName" to currentUserName().take(100),
                            "updatedAtMillis" to System.currentTimeMillis(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }
    }

    suspend fun deleteClassTeacherAssignment(assignmentId: String): Result<Unit> {
        val docPath = "class_teacher_assignments/$assignmentId"
        return try {
            val actorUid = requireUserId()
            require(assignmentId.isNotBlank()) { "अमान्य असाइनमेंट आईडी।" }
            val docRef = db.collection("class_teacher_assignments").document(assignmentId)
            val snap = FirestoreCacheConfigurator.safeGetDocument(docRef)
            val ownerId = snap?.getString("ownerId").orEmpty()
            val teacherAuthUid = snap?.getString("teacherAuthUid").orEmpty()
            val removedCls = snap?.getString("className").orEmpty()
            val removedSec = snap?.getString("section").orEmpty()

            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.delete())

            // Clear ONLY Class Teacher fields on backend docs if this was their active Class Teacher assignment,
            // strictly preserving all Subject Teacher mappings and other class assignments!
            if (ownerId.isNotBlank() && teacherAuthUid.isNotBlank()) {
                val remainingCtSnap = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection("class_teacher_assignments")
                        .whereEqualTo("ownerId", ownerId)
                        .whereEqualTo("teacherAuthUid", teacherAuthUid)
                )
                val nextCt = remainingCtSnap?.documents?.firstOrNull { it.getBoolean("active") != false }
                val nextCls = nextCt?.getString("className").orEmpty()
                val nextSec = nextCt?.getString("section").orEmpty()
                val stillCt = nextCt != null

                runCatching {
                    val userRef = db.collection("users").document(teacherAuthUid)
                    if (FirestoreCacheConfigurator.safeGetDocument(userRef)?.exists() == true) {
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            userRef.update(
                                mapOf(
                                    "isClassTeacher" to stillCt,
                                    "classTeacherClass" to nextCls,
                                    "classTeacherSection" to nextSec,
                                    "updatedByUid" to actorUid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
                runCatching {
                    val profRef = db.collection("staff_profiles").document(teacherAuthUid)
                    if (FirestoreCacheConfigurator.safeGetDocument(profRef)?.exists() == true) {
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            profRef.update(
                                mapOf(
                                    "classTeacherClass" to nextCls,
                                    "classTeacherSection" to nextSec,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
                runCatching {
                    val grantRef = db.collection("teacher_permission_grants").document("${ownerId}_${teacherAuthUid}")
                    val grantSnap = FirestoreCacheConfigurator.safeGetDocument(grantRef)
                    if (grantSnap != null && grantSnap.exists()) {
                        val removedKey = "${removedCls.trim().uppercase()}_${removedSec.trim().ifBlank { "A" }.uppercase()}"
                        @Suppress("UNCHECKED_CAST")
                        val existingAdd = (grantSnap.get("additionalClassTeacherSections") as? List<String>).orEmpty()
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            grantRef.update(
                                mapOf(
                                    "isClassTeacher" to stillCt,
                                    "classTeacherClass" to nextCls,
                                    "classTeacherSection" to nextSec,
                                    "additionalClassTeacherSections" to existingAdd.filterNot {
                                        it.trim().uppercase().replace("-", "_") == removedKey
                                    },
                                    "updatedByUid" to actorUid,
                                    "updatedAtMillis" to System.currentTimeMillis(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
            }
            FirestoreCachedQueryStore.invalidateCollection("class_teacher_assignments")
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection("teacher_permission_grants")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- SUBSTITUTE ATTENDANCE DELEGATION WRITES ---

    suspend fun saveAttendanceDelegation(
        ownerId: String,
        authorizedUids: List<String>,
        className: String,
        section: String,
        dateIso: String,
        endDateIso: String,
        absentTeacherUserId: String,
        absentTeacherName: String,
        substituteTeacherUserId: String,
        substituteTeacherAuthUid: String,
        substituteTeacherName: String,
        substituteTeacherEmail: String,
        reason: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanClass = className.trim().take(20)
        val cleanSection = section.trim().ifBlank { "A" }.take(10)
        val cleanDate = dateIso.trim()
        val cleanEndDate = endDateIso.trim().ifBlank { cleanDate }
        val cleanSubId = substituteTeacherUserId.trim().take(64)
        val cleanSubName = substituteTeacherName.trim().take(120)
        val docId = sanitizeId("${ownerId}_${cleanClass}_${cleanSection}_${cleanDate}_${cleanSubId}")
        val docPath = "attendance_delegations/$docId"
        return try {
            require(cleanClass.isNotBlank()) { "कक्षा चुनें।" }
            require(cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "मान्य प्रारंभ दिनांक (YYYY-MM-DD) चुनें।" }
            require(cleanEndDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "मान्य अंतिम दिनांक (YYYY-MM-DD) चुनें।" }
            require(cleanEndDate >= cleanDate) { "अंतिम दिनांक प्रारंभ दिनांक से पहले नहीं हो सकता।" }
            require(cleanSubId.length >= 2 && cleanSubName.isNotBlank()) { "वैकल्पिक शिक्षक चुनें।" }

            val docRef = db.collection("attendance_delegations").document(docId)
            val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
            val safeAuthUids = safeAuthorizedList(authorizedUids + substituteTeacherAuthUid, ownerId, uid)

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "authorizedUids" to safeAuthUids,
                "className" to cleanClass,
                "section" to cleanSection,
                "dateIso" to cleanDate,
                "endDateIso" to cleanEndDate,
                "absentTeacherUserId" to absentTeacherUserId.trim().take(64),
                "absentTeacherName" to absentTeacherName.trim().take(120),
                "substituteTeacherUserId" to cleanSubId,
                "substituteTeacherAuthUid" to substituteTeacherAuthUid.trim().take(128),
                "substituteTeacherName" to cleanSubName,
                "substituteTeacherEmail" to substituteTeacherEmail.trim().lowercase().take(150),
                "reason" to reason.trim().ifBlank { "कक्षा शिक्षक अनुपस्थित" }.take(200),
                "active" to true,
                "grantedByUid" to uid,
                "grantedByName" to currentUserName(),
                "createdAt" to (existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection("attendance_delegations")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setDelegationActive(delegationId: String, active: Boolean): Result<Unit> {
        val docPath = "attendance_delegations/$delegationId"
        return try {
            requireUserId()
            require(delegationId.isNotBlank()) { "अमान्य डेलिगेशन आईडी।" }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("attendance_delegations").document(delegationId).update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            FirestoreCachedQueryStore.invalidateCollection("attendance_delegations")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAttendanceDelegation(delegationId: String): Result<Unit> {
        val docPath = "attendance_delegations/$delegationId"
        return try {
            requireUserId()
            require(delegationId.isNotBlank()) { "अमान्य डेलिगेशन आईडी।" }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("attendance_delegations").document(delegationId).delete()
            )
            FirestoreCachedQueryStore.invalidateCollection("attendance_delegations")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- TEACHER–SUBJECT–CLASS MAPPING WRITES ---

    suspend fun saveTeacherSubjectMapping(
        ownerId: String,
        authorizedUids: List<String>,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        teacherEmail: String,
        subjectName: String,
        className: String,
        section: String,
        periodsPerWeek: Int,
        maxPeriodsPerDay: Int = 2,
        preferredDays: List<String> = emptyList(),
        preferredPeriods: List<Int> = emptyList(),
        constraintsNote: String = "",
        academicSession: String = "2026-27",
        assignmentStatus: String = "ACTIVE",
        existingMappingId: String = ""
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanTeacherId = teacherUserId.trim().take(64)
        val cleanTeacherName = teacherName.trim().take(120)
        val cleanSubject = subjectName.trim().take(80)
        val cleanClass = className.trim().take(20)
        val cleanSection = section.trim().ifBlank { "A" }.uppercase().take(10)
        val docId = existingMappingId.trim().takeIf { it.isNotBlank() }
            ?: sanitizeId("${ownerId}_${cleanTeacherId}_${cleanClass}_${cleanSection}_${cleanSubject.lowercase().hashCode().toUInt()}")
        val docPath = "teacher_subject_mappings/$docId"
        return try {
            require(cleanTeacherId.length >= 2 && cleanTeacherName.isNotBlank()) { "शिक्षक चुनें।" }
            require(cleanSubject.isNotBlank()) { "विषय का नाम दर्ज करें।" }
            require(cleanClass.isNotBlank()) { "कक्षा चुनें।" }
            val safePeriods = periodsPerWeek.coerceIn(1, 42)
            val safeMaxDay = maxPeriodsPerDay.coerceIn(1, 8)
            val safePrefDays = preferredDays.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct().take(7)
            val safePrefPeriods = preferredPeriods.filter { it in 1..12 }.distinct().take(12)
            val safeStatus = if (assignmentStatus in setOf("ACTIVE", "COMPLETE", "INCOMPLETE", "CONFLICT", "ARCHIVED")) {
                assignmentStatus
            } else "ACTIVE"

            val docRef = db.collection("teacher_subject_mappings").document(docId)
            val existing = FirestoreCacheConfigurator.getCacheFirst(docRef)
            val safeAuthUids = safeAuthorizedList(authorizedUids + teacherAuthUid, ownerId, uid)

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "authorizedUids" to safeAuthUids,
                "teacherUserId" to cleanTeacherId,
                "teacherAuthUid" to teacherAuthUid.trim().take(128),
                "teacherName" to cleanTeacherName,
                "teacherEmail" to teacherEmail.trim().lowercase().take(150),
                "subjectName" to cleanSubject,
                "className" to cleanClass,
                "section" to cleanSection,
                "periodsPerWeek" to safePeriods,
                "maxPeriodsPerDay" to safeMaxDay,
                "preferredDays" to safePrefDays,
                "preferredPeriods" to safePrefPeriods,
                "constraintsNote" to constraintsNote.trim().take(200),
                "academicSession" to academicSession.trim().ifBlank { "2026-27" }.take(30),
                "assignmentStatus" to safeStatus,
                "active" to true,
                "createdByUid" to (existing?.getString("createdByUid")?.takeIf { it.isNotBlank() } ?: uid),
                "createdAt" to (existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection("teacher_subject_mappings")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTeacherSubjectMapping(mappingId: String): Result<Unit> {
        val docPath = "teacher_subject_mappings/$mappingId"
        return try {
            requireUserId()
            require(mappingId.isNotBlank()) { "अमान्य मैपिंग आईडी।" }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("teacher_subject_mappings").document(mappingId).delete()
            )
            FirestoreCachedQueryStore.invalidateCollection("teacher_subject_mappings")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Saves a guided batch Teacher Assignment (Class Teacher, Subject Teacher, or Both) across
     * multiple class-section pairs and subjects:
     * - Enforces one active Class Teacher per class-section (logs previous teacher to `audit_logs`
     *   and NEVER removes the previous teacher's subject mappings).
     * - Writes all selected Subject Teacher mappings cleanly without duplicating existing keys.
     * - Syncs teacher's assigned classes/sections/subjects into `/staff_records` and `/staff_profiles`
     *   so the Teacher Directory & Teacher Dashboard stay immediately up to date.
     */
    suspend fun saveTeacherClassSubjectAssignmentsBatch(
        ownerId: String,
        authorizedUids: List<String>,
        actorRole: com.example.data.model.StaffRole,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        teacherEmail: String,
        teacherMobile: String,
        staffRecordId: String,
        classTeacherPairs: List<Pair<String, String>>,
        subjectPairs: List<Pair<String, String>>,
        subjects: List<String>,
        periodsPerWeek: Int = 6,
        existingClassTeacherAssignments: List<ClassTeacherAssignment> = emptyList()
    ): Result<Pair<Int, Int>> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanTeacherId = teacherUserId.trim().take(64)
        val cleanTeacherName = teacherName.trim().take(120)
        val cleanTeacherEmail = teacherEmail.trim().lowercase().take(150)
        val cleanTeacherAuthUid = teacherAuthUid.trim().take(128)
        return try {
            require(ownerId.isNotBlank()) { "विद्यालय डेटाबेस तैयार नहीं है।" }
            require(cleanTeacherId.length >= 2 && cleanTeacherName.isNotBlank()) { "कृपया मान्य शिक्षक चुनें।" }

            var savedClassTeacherCount = 0
            var savedSubjectMappingCount = 0

            // 1. Save Class Teacher assignments (recording replacement history in audit_logs, never deleting previous teacher's subject mappings)
            for ((rawCls, rawSec) in classTeacherPairs.distinct()) {
                val cls = rawCls.trim()
                val sec = rawSec.trim().uppercase().ifBlank { "A" }
                if (cls.isBlank()) continue
                val previous = existingClassTeacherAssignments.firstOrNull {
                    it.active && it.className.equals(cls, ignoreCase = true) && it.section.equals(sec, ignoreCase = true)
                }
                val res = saveClassTeacherAssignment(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    className = cls,
                    section = sec,
                    teacherUserId = cleanTeacherId,
                    teacherAuthUid = cleanTeacherAuthUid,
                    teacherName = cleanTeacherName,
                    teacherEmail = cleanTeacherEmail,
                    teacherMobile = teacherMobile
                )
                if (res.isFailure) return Result.failure(res.exceptionOrNull() ?: IllegalStateException("Class teacher save failed"))
                savedClassTeacherCount++

                val auditDetails = if (previous != null && !previous.teacherName.equals(cleanTeacherName, ignoreCase = true)) {
                    "Class $cls-$sec Class Teacher changed from ${previous.teacherName} (${previous.teacherUserId}) to $cleanTeacherName ($cleanTeacherId). Previous subject assignments preserved."
                } else {
                    "Assigned $cleanTeacherName ($cleanTeacherId) as Class Teacher of Class $cls-$sec."
                }
                runCatching {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        db.collection(TeacherApprovalRepository.COLLECTION_AUDIT_LOGS).document().set(
                            mapOf(
                                "ownerId" to ownerId.take(128),
                                "action" to com.example.data.model.AuditLogAction.CLASS_TEACHER_CHANGED.name,
                                "actorUid" to uid,
                                "actorName" to currentUserName().take(120),
                                "actorRole" to actorRole.name,
                                "targetUid" to cleanTeacherAuthUid.ifBlank { cleanTeacherId },
                                "targetName" to cleanTeacherName,
                                "targetEmail" to cleanTeacherEmail,
                                "details" to auditDetails.take(600),
                                "timestampMillis" to System.currentTimeMillis(),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }

            // 2. Batch-save Subject Teacher mappings across all selected class-section combinations & subjects in ONE atomic WriteBatch
            val cleanSubjects = subjects.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val safePeriods = periodsPerWeek.coerceIn(1, 42)
            val safeAuthUids = safeAuthorizedList(authorizedUids + cleanTeacherAuthUid, ownerId, uid)
            val mappingPayloads = mutableListOf<Pair<String, HashMap<String, Any>>>()
            for ((rawCls, rawSec) in subjectPairs.distinct()) {
                val cls = rawCls.trim().take(20)
                val sec = rawSec.trim().uppercase().ifBlank { "A" }.take(10)
                if (cls.isBlank()) continue
                for (subject in cleanSubjects) {
                    val cleanSub = subject.trim().take(80)
                    val docId = sanitizeId("${ownerId}_${cleanTeacherId}_${cls}_${sec}_${cleanSub.lowercase().hashCode().toUInt()}")
                    val docRef = db.collection("teacher_subject_mappings").document(docId)
                    val cached = FirestoreCacheConfigurator.getCacheFirst(docRef)
                    val payload = hashMapOf<String, Any>(
                        "ownerId" to ownerId,
                        "authorizedUids" to safeAuthUids,
                        "teacherUserId" to cleanTeacherId,
                        "teacherAuthUid" to cleanTeacherAuthUid,
                        "teacherName" to cleanTeacherName,
                        "teacherEmail" to cleanTeacherEmail,
                        "subjectName" to cleanSub,
                        "className" to cls,
                        "section" to sec,
                        "periodsPerWeek" to safePeriods,
                        "maxPeriodsPerDay" to 2,
                        "preferredDays" to emptyList<String>(),
                        "preferredPeriods" to emptyList<Int>(),
                        "constraintsNote" to "",
                        "academicSession" to "2026-27",
                        "assignmentStatus" to "ACTIVE",
                        "active" to true,
                        "createdByUid" to (cached?.getString("createdByUid")?.takeIf { it.isNotBlank() } ?: uid),
                        "createdAt" to (cached?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    mappingPayloads.add(docId to payload)
                }
            }
            val writeOps = mappingPayloads.map { (docId, payload) ->
                FirestoreCacheConfigurator.BatchWriteOp.Set(
                    ref = db.collection("teacher_subject_mappings").document(docId),
                    data = payload
                )
            }
            FirestoreCacheConfigurator.commitBatchedWrites(db, writeOps, chunkSize = 350)
            savedSubjectMappingCount = mappingPayloads.size

            // 3. Best-effort sync of primary Class Teacher & Subject metadata onto staff_records & staff_profiles
            val allAssignedClasses = (classTeacherPairs.map { it.first } + subjectPairs.map { it.first })
                .map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val allAssignedSections = (classTeacherPairs.map { it.second } + subjectPairs.map { it.second })
                .map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct()
            val primaryCt = classTeacherPairs.firstOrNull()

            if (staffRecordId.isNotBlank()) {
                runCatching {
                    val staffRef = db.collection(StaffManagementRepository.COLLECTION_STAFF_RECORDS).document(staffRecordId)
                    val snap = FirestoreCacheConfigurator.safeGetDocument(staffRef)
                    if (snap != null && snap.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val existingSubjs = (snap.get("assignedSubjects") as? List<String>).orEmpty()
                        val mergedSubjs = (existingSubjs + cleanSubjects).distinct().take(20)
                        val updateMap = mutableMapOf<String, Any>(
                            "assignedSubjects" to mergedSubjs,
                            "updatedByUid" to uid,
                            "updatedByName" to currentUserName().take(120),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (primaryCt != null) {
                            updateMap["isClassTeacher"] = true
                            updateMap["assignedClass"] = primaryCt.first.trim().take(24)
                            updateMap["assignedSection"] = primaryCt.second.trim().uppercase().take(12)
                        } else if (snap.getString("assignedClass").isNullOrBlank() && allAssignedClasses.isNotEmpty()) {
                            updateMap["assignedClass"] = allAssignedClasses.first().take(24)
                            updateMap["assignedSection"] = allAssignedSections.firstOrNull().orEmpty().take(12)
                        }
                        FirestoreCacheConfigurator.awaitOfflineSafe(staffRef.update(updateMap))
                    }
                }
            }

            if (cleanTeacherAuthUid.isNotBlank()) {
                runCatching {
                    val profRef = db.collection("staff_profiles").document(cleanTeacherAuthUid)
                    val snap = FirestoreCacheConfigurator.safeGetDocument(profRef)
                    if (snap != null && snap.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val existingClasses = (snap.get("assignedClasses") as? List<String>).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val existingSections = (snap.get("assignedSections") as? List<String>).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val existingSubjs = (snap.get("assignedSubjects") as? List<String>).orEmpty()
                        val mergedClasses = (existingClasses + allAssignedClasses).distinct().take(20)
                        val mergedSections = (existingSections + allAssignedSections).distinct().take(12)
                        val mergedSubjs = (existingSubjs + cleanSubjects).distinct().take(20)
                        val updateMap = mutableMapOf<String, Any>(
                            "assignedClasses" to mergedClasses,
                            "assignedSections" to mergedSections,
                            "class_ids" to com.example.data.model.TeacherClassIdMapper.toClassIds(mergedClasses),
                            "section_ids" to com.example.data.model.TeacherClassIdMapper.toSectionIds(mergedSections),
                            "assignedSubjects" to mergedSubjs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (primaryCt != null) {
                            updateMap["classTeacherClass"] = primaryCt.first.trim().take(20)
                            updateMap["classTeacherSection"] = primaryCt.second.trim().uppercase().take(10)
                            updateMap["assignedClass"] = primaryCt.first.trim().take(20)
                            updateMap["assignedSection"] = primaryCt.second.trim().uppercase().take(10)
                        }
                        FirestoreCacheConfigurator.awaitOfflineSafe(profRef.update(updateMap))
                    }
                }
            }

            FirestoreCachedQueryStore.invalidateCollection("class_teacher_assignments")
            FirestoreCachedQueryStore.invalidateCollection("teacher_subject_mappings")
            FirestoreCachedQueryStore.invalidateCollection("staff_records")
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection("audit_logs")
            Result.success(savedClassTeacherCount to savedSubjectMappingCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "teacher_subject_mappings/batch")
            Result.failure(e)
        }
    }

    // --- TIMETABLE ENTRY WRITES ---

    suspend fun saveTimetableEntry(
        ownerId: String,
        authorizedUids: List<String>,
        className: String,
        section: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        startTime: String,
        endTime: String,
        subjectName: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        roomNo: String,
        assignmentId: String = "",
        syncStatus: String = "VALID",
        syncNote: String = "",
        activityTags: String = ""
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanClass = className.trim().take(20)
        val cleanSection = section.trim().ifBlank { "A" }.uppercase().take(10)
        val safePeriod = periodNumber.coerceIn(1, 12)
        val cleanSubject = subjectName.trim().take(80)
        val cleanTeacherId = teacherUserId.trim().take(64)
        val cleanTeacherName = teacherName.trim().take(120)
        val safeSyncStatus = if (syncStatus in setOf("VALID", "REVIEW_REQUIRED", "CONFLICT")) syncStatus else "VALID"
        val docId = sanitizeId("${ownerId}_${cleanClass}_${cleanSection}_${dayOfWeek.name}_P$safePeriod")
        val docPath = "timetable_entries/$docId"
        return try {
            require(cleanClass.isNotBlank()) { "कक्षा चुनें।" }
            require(cleanSubject.isNotBlank()) { "विषय चुनें।" }
            require(cleanTeacherId.length >= 2 && cleanTeacherName.isNotBlank()) { "शिक्षक चुनें।" }

            val docRef = db.collection("timetable_entries").document(docId)
            val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
            val safeAuthUids = safeAuthorizedList(authorizedUids + teacherAuthUid, ownerId, uid)

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "authorizedUids" to safeAuthUids,
                "className" to cleanClass,
                "section" to cleanSection,
                "dayOfWeek" to dayOfWeek.name,
                "periodNumber" to safePeriod,
                "startTime" to startTime.trim().take(20),
                "endTime" to endTime.trim().take(20),
                "subjectName" to cleanSubject,
                "teacherUserId" to cleanTeacherId,
                "teacherAuthUid" to teacherAuthUid.trim().take(128),
                "teacherName" to cleanTeacherName,
                "roomNo" to roomNo.trim().take(30),
                "activityTags" to activityTags.trim().take(120),
                "assignmentId" to assignmentId.trim().take(160),
                "syncStatus" to safeSyncStatus,
                "syncNote" to syncNote.trim().take(240),
                "createdByUid" to (existing?.getString("createdByUid")?.takeIf { it.isNotBlank() } ?: uid),
                "createdAt" to (existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection("timetable_entries")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTimetableEntry(slotId: String): Result<Unit> {
        val docPath = "timetable_entries/$slotId"
        return try {
            requireUserId()
            require(slotId.isNotBlank()) { "अमान्य टाइमटेबल स्लॉट आईडी।" }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("timetable_entries").document(slotId).delete()
            )
            FirestoreCachedQueryStore.invalidateCollection("timetable_entries")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeTeacherArrangements(userId: String, ownerId: String): Flow<List<TeacherArrangement>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = ownerId.ifBlank { uid }
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "${COLLECTION_DAILY_ARRANGEMENTS}_$targetOwner",
                collectionGroup = COLLECTION_DAILY_ARRANGEMENTS,
                queryProvider = {
                    db.collection(COLLECTION_DAILY_ARRANGEMENTS)
                        .whereEqualTo("ownerId", targetOwner)
                        .orderBy("dateIso", Query.Direction.DESCENDING)
                        .limit(120)
                },
                mapper = { snap ->
                    snap.toObjects(TeacherArrangement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<TeacherArrangement> { it.dateIso }
                                .thenBy { it.periodNumber }
                                .thenBy { it.className.toIntOrNull() ?: 99 }
                        )
                },
                onError = { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_DAILY_ARRANGEMENTS, uid)
                    reportIfPermissionDenied(error, COLLECTION_DAILY_ARRANGEMENTS)
                }
            )
        )
    }

    suspend fun saveTimetableBatchEntries(
        ownerId: String,
        authorizedUids: List<String>,
        slots: List<GeneratedTimetableSlot>
    ): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (slots.isEmpty()) return Result.success(0)
        return try {
            // Preserve existing createdAt & createdByUid on updates so firestore.rules immutability checks pass cleanly.
            val existingMetaById = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("timetable_entries").whereEqualTo("ownerId", ownerId)
            )?.documents?.associate { doc ->
                doc.id to (doc.getTimestamp("createdAt") to doc.getString("createdByUid"))
            } ?: emptyMap()

            val writeOps = slots.map { slot ->
                val cleanClass = slot.className.trim().take(20)
                val cleanSection = slot.section.trim().ifBlank { "A" }.uppercase().take(10)
                val safePeriod = slot.periodNumber.coerceIn(1, 12)
                val docId = sanitizeId("${ownerId}_${cleanClass}_${cleanSection}_${slot.dayOfWeek.name}_P$safePeriod")
                val docRef = db.collection("timetable_entries").document(docId)
                val safeAuthUids = safeAuthorizedList(authorizedUids + slot.teacherAuthUid, ownerId, uid)
                val existingMeta = existingMetaById[docId]
                val payload = hashMapOf<String, Any>(
                    "ownerId" to ownerId,
                    "authorizedUids" to safeAuthUids,
                    "className" to cleanClass,
                    "section" to cleanSection,
                    "dayOfWeek" to slot.dayOfWeek.name,
                    "periodNumber" to safePeriod,
                    "startTime" to slot.startTime.trim().take(20),
                    "endTime" to slot.endTime.trim().take(20),
                    "subjectName" to slot.subjectName.trim().take(80),
                    "teacherUserId" to slot.teacherUserId.trim().take(64),
                    "teacherAuthUid" to slot.teacherAuthUid.trim().take(128),
                    "teacherName" to slot.teacherName.trim().take(120),
                    "roomNo" to slot.roomNo.trim().take(30),
                    "activityTags" to slot.activityTags.trim().take(120),
                    "assignmentId" to slot.assignmentId.trim().take(160),
                    "syncStatus" to "VALID",
                    "syncNote" to "",
                    "createdByUid" to (existingMeta?.second?.takeIf { it.isNotBlank() } ?: uid),
                    "createdAt" to (existingMeta?.first ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                FirestoreCacheConfigurator.BatchWriteOp.Set(docRef, payload)
            }
            val written = FirestoreCacheConfigurator.commitBatchedWrites(db, writeOps, chunkSize = 400)
            FirestoreCachedQueryStore.invalidateCollection("timetable_entries")
            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "timetable_entries/batch")
            reportIfPermissionDenied(e, "timetable_entries/batch")
            Result.failure(e)
        }
    }

    suspend fun saveTeacherArrangement(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        startTime: String,
        endTime: String,
        className: String,
        section: String,
        subjectName: String,
        absentTeacherUserId: String,
        absentTeacherAuthUid: String,
        absentTeacherName: String,
        substituteTeacherUserId: String,
        substituteTeacherAuthUid: String,
        substituteTeacherName: String,
        substituteTeacherEmail: String,
        reason: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanDate = dateIso.trim().take(12)
        val cleanClass = className.trim().take(20)
        val cleanSection = section.trim().ifBlank { "A" }.take(10)
        val safePeriod = periodNumber.coerceIn(1, 10)
        val docId = sanitizeId("${ownerId}_${cleanDate}_${cleanClass}_${cleanSection}_P$safePeriod")
        val docPath = "$COLLECTION_DAILY_ARRANGEMENTS/$docId"
        return try {
            require(cleanDate.length >= 8) { "अमान्य दिनांक।" }
            require(cleanClass.isNotBlank()) { "कक्षा चुनें।" }
            require(substituteTeacherName.isNotBlank()) { "वैकल्पिक (फ्री) शिक्षक चुनें।" }

            val docRef = db.collection(COLLECTION_DAILY_ARRANGEMENTS).document(docId)
            val safeAuthUids = safeAuthorizedList(
                authorizedUids + absentTeacherAuthUid + substituteTeacherAuthUid,
                ownerId,
                uid
            )
            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId.take(128),
                "authorizedUids" to safeAuthUids,
                "dateIso" to cleanDate,
                "dayOfWeek" to dayOfWeek.name,
                "periodNumber" to safePeriod,
                "startTime" to startTime.trim().take(20),
                "endTime" to endTime.trim().take(20),
                "className" to cleanClass,
                "section" to cleanSection,
                "subjectName" to subjectName.trim().take(80),
                "absentTeacherUserId" to absentTeacherUserId.trim().take(64),
                "absentTeacherAuthUid" to absentTeacherAuthUid.trim().take(128),
                "absentTeacherName" to absentTeacherName.trim().take(120),
                "substituteTeacherUserId" to substituteTeacherUserId.trim().take(64),
                "substituteTeacherAuthUid" to substituteTeacherAuthUid.trim().take(128),
                "substituteTeacherName" to substituteTeacherName.trim().take(120),
                "substituteTeacherEmail" to substituteTeacherEmail.trim().lowercase().take(120),
                "reason" to reason.trim().take(200),
                "active" to true,
                "createdByUid" to uid,
                "createdByName" to currentUserName(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_DAILY_ARRANGEMENTS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTeacherArrangement(arrangementId: String): Result<Unit> {
        val docPath = "$COLLECTION_DAILY_ARRANGEMENTS/$arrangementId"
        return try {
            requireUserId()
            require(arrangementId.isNotBlank()) { "अमान्य अरेंजमेंट आईडी।" }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(COLLECTION_DAILY_ARRANGEMENTS).document(arrangementId).delete()
            )
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_DAILY_ARRANGEMENTS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun dispatchAcademicChangeNotification(
        ownerId: String,
        targetAudience: String,
        targetUid: String,
        type: AppNotificationType,
        title: String,
        message: String,
        targetName: String = "",
        targetEmail: String = "",
        expiryPreset: NotificationExpiryPreset = NotificationExpiryPreset.INFINITE,
        customExpiresAtMillis: Long? = null
    ) {
        val uid = auth.currentUser?.uid?.trim().orEmpty()
        if (uid.isBlank() || ownerId.isBlank()) return
        val now = System.currentTimeMillis()
        val computedExpiry = customExpiresAtMillis ?: expiryPreset.computeExpiresAtMillis(now)
        val isInf = computedExpiry <= 0L
        val expLabel = if (isInf) {
            "स्थायी (Infinite)"
        } else {
            expiryPreset.hindiLabel
        }
        val payload = hashMapOf<String, Any>(
            "ownerId" to ownerId.trim().take(128),
            "targetAudience" to targetAudience.trim().take(40),
            "targetUid" to targetUid.trim().take(128),
            "type" to type.name,
            "title" to title.trim().take(140),
            "message" to message.trim().take(500),
            "applicantUid" to targetUid.trim().take(128),
            "applicantName" to targetName.trim().take(120),
            "applicantEmail" to targetEmail.trim().lowercase().take(140),
            "applicantMobile" to "",
            "applicantDesignation" to "",
            "applicantSubject" to "",
            "registrationStatus" to "APPROVED",
            "actorUid" to uid,
            "actorName" to currentUserName(),
            "readByUids" to emptyList<String>(),
            "isRead" to false,
            "isInfinite" to isInf,
            "expiresAtMillis" to computedExpiry,
            "expiryLabel" to expLabel.take(60),
            "createdAtMillis" to now,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching {
            FirestoreCacheConfigurator.awaitTaskOfflineSafe(
                db.collection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS).add(payload)
            )
            FirestoreCachedQueryStore.invalidateCollection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS)
        }
    }

    // --- TIMETABLE CONFIGURATION (/timetable_configs/{ownerId}) ---

    fun observeTimetableConfig(ownerId: String): Flow<TimetableConfig> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(TimetableConfig())
        val docPath = "$COLLECTION_TIMETABLE_CONFIGS/$cleanOwner"
        return FirestoreCachedQueryStore.observeCachedDocument(
            cacheKey = "timetable_config_$cleanOwner",
            collectionGroup = COLLECTION_TIMETABLE_CONFIGS,
            docRefProvider = { db.collection(COLLECTION_TIMETABLE_CONFIGS).document(cleanOwner) },
            mapper = { snap ->
                snap?.toObject(TimetableConfig::class.java) ?: TimetableConfig(ownerId = cleanOwner)
            },
            onError = { err ->
                logStreamErrorIfActive(err, OperationType.GET, docPath, auth.currentUser?.uid.orEmpty())
            }
        )
    }

    suspend fun saveTimetableConfig(
        ownerId: String,
        config: TimetableConfig
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanOwner = ownerId.trim().take(128)
        val docPath = "$COLLECTION_TIMETABLE_CONFIGS/$cleanOwner"
        return try {
            require(cleanOwner.isNotBlank()) { "विद्यालय स्वामी आईडी आवश्यक है।" }
            val docRef = db.collection(COLLECTION_TIMETABLE_CONFIGS).document(cleanOwner)
            val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
            val safeDays = config.workingDays.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct()
                .ifEmpty { listOf(SchoolDayOfWeek.MONDAY.name) }
                .take(7)
            val safeLimits = config.subjectWeeklyLimits
                .filterKeys { it.trim().isNotBlank() }
                .mapValues { (_, v) -> v.coerceIn(1, 30) }
            val payload = hashMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "academicSession" to config.academicSession.trim().ifBlank { "2026-27" }.take(30),
                "workingDays" to safeDays,
                "schoolStartTime" to config.schoolStartTime.trim().ifBlank { "10:30" }.take(16),
                "schoolEndTime" to config.schoolEndTime.trim().ifBlank { "16:30" }.take(16),
                "periodsPerDay" to config.periodsPerDay.coerceIn(1, 12),
                "periodDurationMinutes" to config.periodDurationMinutes.coerceIn(15, 120),
                "assemblyMinutes" to config.assemblyMinutes.coerceIn(0, 60),
                "shortBreakAfterPeriod" to config.shortBreakAfterPeriod.coerceIn(0, 12),
                "shortBreakMinutes" to config.shortBreakMinutes.coerceIn(0, 60),
                "lunchBreakAfterPeriod" to config.lunchBreakAfterPeriod.coerceIn(0, 12),
                "lunchBreakMinutes" to config.lunchBreakMinutes.coerceIn(0, 90),
                "subjectWeeklyLimits" to safeLimits,
                "maxTeacherPeriodsPerWeek" to config.maxTeacherPeriodsPerWeek.coerceIn(1, 60),
                "maxTeacherPeriodsPerDay" to config.maxTeacherPeriodsPerDay.coerceIn(1, 12),
                "allowTeamTeaching" to config.allowTeamTeaching,
                "published" to config.published,
                "fixedSixDayMode" to config.fixedSixDayMode,
                "headerTitle" to config.headerTitle.trim().ifBlank { "SVBP SANDIPANI HSS SHAJAPUR TIME TABLE" }.take(160),
                "effectiveDate" to config.effectiveDate.trim().take(40),
                "prayerLabel" to config.prayerLabel.trim().ifBlank { "PRAYER" }.take(40),
                "prayerStartTime" to config.prayerStartTime.trim().ifBlank { "10:30" }.take(20),
                "prayerEndTime" to config.prayerEndTime.trim().ifBlank { "11:00" }.take(20),
                "lunchLabel" to config.lunchLabel.trim().ifBlank { "LUNCH TIME" }.take(40),
                "lunchStartTime" to config.lunchStartTime.trim().ifBlank { "01:20" }.take(20),
                "lunchEndTime" to config.lunchEndTime.trim().ifBlank { "01:50" }.take(20),
                "customPeriodTimings" to config.customPeriodTimings.map { it.trim().take(32) }.filter { it.isNotBlank() }.take(12),
                "fixedSchoolWidePeriod" to config.fixedSchoolWidePeriod.coerceIn(0, 12),
                "fixedSchoolWideLabel" to config.fixedSchoolWideLabel.trim().take(60),
                "preventActivityTagClash" to config.preventActivityTagClash,
                "updatedByUid" to uid,
                "updatedByName" to currentUserName().take(120),
                "createdAt" to (existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_TIMETABLE_CONFIGS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Append-only, duplicate-safe batch save for the Multi-Subject Teacher Assignment Wizard.
     * Supports different subjects per class-section without overwriting any prior assignments.
     */
    suspend fun saveMultiSubjectBatchItems(
        ownerId: String,
        authorizedUids: List<String>,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        teacherEmail: String,
        items: List<ClassSectionSubjectBatchItem>
    ): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanTeacherId = teacherUserId.trim().take(64)
        val cleanTeacherName = teacherName.trim().take(120)
        val cleanEmail = teacherEmail.trim().lowercase().take(150)
        val cleanAuthUid = teacherAuthUid.trim().take(128)
        val deduped = items.distinctBy {
            "${it.className.trim().uppercase()}|${it.section.trim().uppercase()}|${it.subjectName.trim().lowercase()}"
        }
        if (deduped.isEmpty()) return Result.success(0)
        return try {
            require(cleanTeacherId.length >= 2 && cleanTeacherName.isNotBlank()) { "शिक्षक चुनें।" }
            val safeAuthUids = safeAuthorizedList(authorizedUids + cleanAuthUid, ownerId, uid)
            val writeOps = deduped.map { item ->
                val cleanSubject = item.subjectName.trim().take(80)
                val cleanClass = item.className.trim().take(20)
                val cleanSection = item.section.trim().ifBlank { "A" }.uppercase().take(10)
                require(cleanSubject.isNotBlank()) { "विषय का नाम दर्ज करें।" }
                require(cleanClass.isNotBlank()) { "कक्षा चुनें।" }
                val docId = item.existingMappingId.trim().takeIf { it.isNotBlank() }
                    ?: sanitizeId("${ownerId}_${cleanTeacherId}_${cleanClass}_${cleanSection}_${cleanSubject.lowercase().hashCode().toUInt()}")
                val docRef = db.collection("teacher_subject_mappings").document(docId)
                val existing = FirestoreCacheConfigurator.getCacheFirst(docRef)
                val payload = hashMapOf<String, Any>(
                    "ownerId" to ownerId,
                    "authorizedUids" to safeAuthUids,
                    "teacherUserId" to cleanTeacherId,
                    "teacherAuthUid" to cleanAuthUid,
                    "teacherName" to cleanTeacherName,
                    "teacherEmail" to cleanEmail,
                    "subjectName" to cleanSubject,
                    "className" to cleanClass,
                    "section" to cleanSection,
                    "periodsPerWeek" to item.periodsPerWeek.coerceIn(1, 42),
                    "maxPeriodsPerDay" to item.maxPeriodsPerDay.coerceIn(1, 8),
                    "preferredDays" to item.preferredDays.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct().take(7),
                    "preferredPeriods" to item.preferredPeriods.filter { it in 1..12 }.distinct().take(12),
                    "constraintsNote" to item.constraintsNote.trim().take(200),
                    "academicSession" to "2026-27",
                    "assignmentStatus" to "ACTIVE",
                    "active" to true,
                    "createdByUid" to (existing?.getString("createdByUid")?.takeIf { it.isNotBlank() } ?: uid),
                    "createdAt" to (existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                FirestoreCacheConfigurator.BatchWriteOp.Set(docRef, payload)
            }
            val saved = FirestoreCacheConfigurator.commitBatchedWrites(db, writeOps, chunkSize = 350)
            FirestoreCachedQueryStore.invalidateCollection("teacher_subject_mappings")
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "teacher_subject_mappings/batch")
            Result.failure(e)
        }
    }

    /**
     * Transactional teacher subject-allocation reconciliation:
     * - Updates existing mappings IN-PLACE (preserving doc IDs & `createdAt`, zero duplicates)
     * - Creates newly added mappings
     * - Removes unselected mappings
     * - Flags affected `timetable_entries` with `syncStatus = "REVIEW_REQUIRED"` + `syncNote`
     *   (NEVER silently deleting existing timetable slots!)
     * - Leaves `class_teacher_assignments` strictly untouched
     * - Records an immutable `audit_logs` entry
     */
    suspend fun reconcileTeacherAllocations(
        ownerId: String,
        authorizedUids: List<String>,
        actorRole: com.example.data.model.StaffRole,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        teacherEmail: String,
        staffRecordId: String,
        plan: com.example.util.AllocationReconcilePlan,
        academicSession: String = "2026-27"
    ): Result<Triple<Int, Int, Int>> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanTeacherId = teacherUserId.trim().take(64)
        val cleanTeacherName = teacherName.trim().take(120)
        val cleanEmail = teacherEmail.trim().lowercase().take(150)
        val cleanAuthUid = teacherAuthUid.trim().take(128)
        return try {
            require(ownerId.isNotBlank()) { "विद्यालय डेटाबेस तैयार नहीं है।" }
            require(cleanTeacherId.length >= 2 && cleanTeacherName.isNotBlank()) { "मान्य शिक्षक चुनें।" }

            // 1–4. Atomically apply updates, creates, deletes, and timetable review flags in chunked WriteBatches
            //      (eliminates N sequential network round-trips and enables instant offline-first saves).
            val safeAuthUids = safeAuthorizedList(authorizedUids + cleanAuthUid, ownerId, uid)
            val cleanSession = academicSession.trim().ifBlank { "2026-27" }.take(30)
            val batchOps = mutableListOf<FirestoreCacheConfigurator.BatchWriteOp>()

            for ((existing, desired) in plan.toUpdate) {
                val docId = existing.id.trim().ifBlank {
                    sanitizeId("${ownerId}_${cleanTeacherId}_${desired.className.trim()}_${desired.section.trim().uppercase()}_${desired.subjectName.trim().lowercase().hashCode().toUInt()}")
                }
                val payload = hashMapOf<String, Any>(
                    "ownerId" to ownerId,
                    "authorizedUids" to safeAuthUids,
                    "teacherUserId" to cleanTeacherId,
                    "teacherAuthUid" to cleanAuthUid,
                    "teacherName" to cleanTeacherName,
                    "teacherEmail" to cleanEmail,
                    "subjectName" to desired.subjectName.trim().take(80),
                    "className" to desired.className.trim().take(20),
                    "section" to desired.section.trim().ifBlank { "A" }.uppercase().take(10),
                    "periodsPerWeek" to desired.periodsPerWeek.coerceIn(1, 42),
                    "maxPeriodsPerDay" to desired.maxPeriodsPerDay.coerceIn(1, 8),
                    "preferredDays" to desired.preferredDays.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct().take(7),
                    "preferredPeriods" to desired.preferredPeriods.filter { it in 1..12 }.distinct().take(12),
                    "constraintsNote" to desired.constraintsNote.trim().take(200),
                    "academicSession" to cleanSession,
                    "assignmentStatus" to "ACTIVE",
                    "active" to true,
                    "createdByUid" to existing.createdByUid.ifBlank { uid },
                    "createdAt" to (existing.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batchOps.add(
                    FirestoreCacheConfigurator.BatchWriteOp.Set(
                        ref = db.collection("teacher_subject_mappings").document(docId),
                        data = payload
                    )
                )
            }

            for (desired in plan.toCreate) {
                val cls = desired.className.trim().take(20)
                val sec = desired.section.trim().ifBlank { "A" }.uppercase().take(10)
                val sub = desired.subjectName.trim().take(80)
                val docId = sanitizeId("${ownerId}_${cleanTeacherId}_${cls}_${sec}_${sub.lowercase().hashCode().toUInt()}")
                val payload = hashMapOf<String, Any>(
                    "ownerId" to ownerId,
                    "authorizedUids" to safeAuthUids,
                    "teacherUserId" to cleanTeacherId,
                    "teacherAuthUid" to cleanAuthUid,
                    "teacherName" to cleanTeacherName,
                    "teacherEmail" to cleanEmail,
                    "subjectName" to sub,
                    "className" to cls,
                    "section" to sec,
                    "periodsPerWeek" to desired.periodsPerWeek.coerceIn(1, 42),
                    "maxPeriodsPerDay" to desired.maxPeriodsPerDay.coerceIn(1, 8),
                    "preferredDays" to desired.preferredDays.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct().take(7),
                    "preferredPeriods" to desired.preferredPeriods.filter { it in 1..12 }.distinct().take(12),
                    "constraintsNote" to desired.constraintsNote.trim().take(200),
                    "academicSession" to cleanSession,
                    "assignmentStatus" to "ACTIVE",
                    "active" to true,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batchOps.add(
                    FirestoreCacheConfigurator.BatchWriteOp.Set(
                        ref = db.collection("teacher_subject_mappings").document(docId),
                        data = payload
                    )
                )
            }

            for (removed in plan.toRemove) {
                if (removed.id.isNotBlank()) {
                    batchOps.add(
                        FirestoreCacheConfigurator.BatchWriteOp.Delete(
                            db.collection("teacher_subject_mappings").document(removed.id)
                        )
                    )
                }
            }

            for (impact in plan.affectedTimetableEntries) {
                val entry = impact.entry
                if (entry.id.isNotBlank()) {
                    batchOps.add(
                        FirestoreCacheConfigurator.BatchWriteOp.Update(
                            ref = db.collection("timetable_entries").document(entry.id),
                            fields = mapOf(
                                "syncStatus" to "REVIEW_REQUIRED",
                                "syncNote" to impact.reason.take(240),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }

            FirestoreCacheConfigurator.commitBatchedWrites(db, batchOps, chunkSize = 350)

            // 5. Sync subject list onto staff_records & staff_profiles (strictly preserving Class Teacher fields)
            val finalSubjects = (plan.toCreate.map { it.subjectName } +
                plan.toUpdate.map { it.second.subjectName } +
                plan.unchanged.map { it.subjectName })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(20)

            val finalClasses = (plan.toCreate.map { it.className } +
                plan.toUpdate.map { it.second.className } +
                plan.unchanged.map { it.className })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(20)

            val finalSections = (plan.toCreate.map { it.section } +
                plan.toUpdate.map { it.second.section } +
                plan.unchanged.map { it.section })
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(12)

            if (staffRecordId.isNotBlank()) {
                runCatching {
                    val staffRef = db.collection(StaffManagementRepository.COLLECTION_STAFF_RECORDS).document(staffRecordId)
                    if (FirestoreCacheConfigurator.safeGetDocument(staffRef)?.exists() == true) {
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            staffRef.update(
                                mapOf(
                                    "assignedSubjects" to finalSubjects,
                                    "updatedByUid" to uid,
                                    "updatedByName" to currentUserName().take(120),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
            }
            if (cleanAuthUid.isNotBlank()) {
                runCatching {
                    val profRef = db.collection("staff_profiles").document(cleanAuthUid)
                    val snap = FirestoreCacheConfigurator.safeGetDocument(profRef)
                    if (snap != null && snap.exists()) {
                        val existingCtCls = snap.getString("classTeacherClass").orEmpty()
                        val existingCtSec = snap.getString("classTeacherSection").orEmpty()
                        val mergedClasses = (finalClasses + existingCtCls).filter { it.isNotBlank() }.distinct().take(20)
                        val mergedSections = (finalSections + existingCtSec).filter { it.isNotBlank() }.distinct().take(12)
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            profRef.update(
                                mapOf(
                                    "assignedSubjects" to finalSubjects,
                                    "assignedClasses" to mergedClasses,
                                    "assignedSections" to mergedSections,
                                    "class_ids" to com.example.data.model.TeacherClassIdMapper.toClassIds(mergedClasses),
                                    "section_ids" to com.example.data.model.TeacherClassIdMapper.toSectionIds(mergedSections),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
            }

            // 6. Append immutable audit log(s)
            val summaryDetails = "Updated subject allocations for $cleanTeacherName ($cleanTeacherId): " +
                "+${plan.toCreate.size} added, ${plan.toUpdate.size} updated, -${plan.toRemove.size} removed. " +
                "Timetable slots flagged for review: ${plan.affectedTimetableEntries.size}."
            writeAuditLog(
                ownerId = ownerId,
                actorUid = uid,
                actorRole = actorRole,
                action = com.example.data.model.AuditLogAction.TEACHER_ALLOCATION_UPDATED,
                targetUid = cleanAuthUid.ifBlank { cleanTeacherId },
                targetName = cleanTeacherName,
                targetEmail = cleanEmail,
                details = summaryDetails
            )
            if (plan.affectedTimetableEntries.isNotEmpty()) {
                writeAuditLog(
                    ownerId = ownerId,
                    actorUid = uid,
                    actorRole = actorRole,
                    action = com.example.data.model.AuditLogAction.TIMETABLE_SYNC_FLAGGED,
                    targetUid = cleanAuthUid.ifBlank { cleanTeacherId },
                    targetName = cleanTeacherName,
                    targetEmail = cleanEmail,
                    details = "Flagged ${plan.affectedTimetableEntries.size} timetable slot(s) for review after allocation edit for $cleanTeacherName."
                )
            }

            FirestoreCachedQueryStore.invalidateCollection("teacher_subject_mappings")
            FirestoreCachedQueryStore.invalidateCollection("timetable_entries")
            FirestoreCachedQueryStore.invalidateCollection("staff_records")
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection("audit_logs")
            Result.success(Triple(plan.toCreate.size, plan.toUpdate.size, plan.affectedTimetableEntries.size))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "teacher_subject_mappings/reconcile")
            Result.failure(e)
        }
    }

    suspend fun writeAuditLog(
        ownerId: String,
        actorUid: String,
        actorRole: com.example.data.model.StaffRole,
        action: com.example.data.model.AuditLogAction,
        targetUid: String,
        targetName: String,
        targetEmail: String,
        details: String
    ) {
        if (ownerId.isBlank() || actorUid.isBlank()) return
        runCatching {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(TeacherApprovalRepository.COLLECTION_AUDIT_LOGS).document().set(
                    mapOf(
                        "ownerId" to ownerId.take(128),
                        "action" to action.name,
                        "actorUid" to actorUid.take(128),
                        "actorName" to currentUserName().take(120),
                        "actorRole" to actorRole.name,
                        "targetUid" to targetUid.take(128),
                        "targetName" to targetName.take(120),
                        "targetEmail" to targetEmail.trim().lowercase().take(150),
                        "details" to details.take(600),
                        "timestampMillis" to System.currentTimeMillis(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
        }
    }

    /**
     * Replaces obsolete timetable slots (when preserveExisting=false, optionally scoped to a single
     * class-section so other classes are NEVER deleted) and commits all conflict-free generated slots.
     */
    suspend fun replaceTimetableWithGeneratedSlots(
        ownerId: String,
        authorizedUids: List<String>,
        slots: List<GeneratedTimetableSlot>,
        existingEntries: List<TimetableEntry>,
        preserveExisting: Boolean,
        targetClassName: String? = null,
        targetSection: String? = null,
        targetWing: com.example.data.model.SchoolWing? = null
    ): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            val scopedClass = targetClassName?.trim().orEmpty()
            val scopedSection = targetSection?.trim()?.uppercase().orEmpty()
            val newDocIds = slots.map { slot ->
                val cleanClass = slot.className.trim().take(20)
                val cleanSection = slot.section.trim().ifBlank { "A" }.uppercase().take(10)
                val safePeriod = slot.periodNumber.coerceIn(1, 12)
                sanitizeId("${ownerId}_${cleanClass}_${cleanSection}_${slot.dayOfWeek.name}_P$safePeriod")
            }.toSet()

            if (!preserveExisting) {
                val obsolete = existingEntries.filter { entry ->
                    val inScope = when {
                        scopedClass.isNotBlank() && scopedSection.isNotBlank() ->
                            entry.className.trim().equals(scopedClass, ignoreCase = true) &&
                                entry.section.trim().ifBlank { "A" }.equals(scopedSection, ignoreCase = true)
                        scopedClass.isNotBlank() ->
                            entry.className.trim().equals(scopedClass, ignoreCase = true)
                        targetWing != null ->
                            targetWing.containsClass(entry.className)
                        else -> true
                    }
                    inScope && entry.id.isNotBlank() && entry.id !in newDocIds
                }
                val deleteOps = obsolete.map { entry ->
                    FirestoreCacheConfigurator.BatchWriteOp.Delete(
                        db.collection("timetable_entries").document(entry.id)
                    )
                }
                FirestoreCacheConfigurator.commitBatchedWrites(db, deleteOps, chunkSize = 350)
            }
            saveTimetableBatchEntries(ownerId, authorizedUids, slots)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "timetable_entries/replace")
            Result.failure(e)
        }
    }

    // --- DAILY TEACHER ATTENDANCE (/staff_daily_attendance/{docId}) ---

    fun observeDailyTeacherAttendance(
        userId: String,
        ownerId: String,
        isAdminOrPrincipal: Boolean = false
    ): Flow<List<com.example.data.model.DailyTeacherAttendanceRecord>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = ownerId.ifBlank { uid }
        val cacheKey = if (isAdminOrPrincipal) {
            "${COLLECTION_STAFF_DAILY_ATTENDANCE}_admin_$targetOwner"
        } else {
            "${COLLECTION_STAFF_DAILY_ATTENDANCE}_user_${targetOwner}_$uid"
        }
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = cacheKey,
                collectionGroup = COLLECTION_STAFF_DAILY_ATTENDANCE,
                queryProvider = {
                    val base = db.collection(COLLECTION_STAFF_DAILY_ATTENDANCE)
                        .whereEqualTo("ownerId", targetOwner)
                    val filtered = if (isAdminOrPrincipal) {
                        base
                    } else {
                        base.whereEqualTo("teacherAuthUid", uid)
                    }
                    filtered.orderBy("dateIso", Query.Direction.DESCENDING).limit(120)
                },
                mapper = { snap ->
                    snap.toObjects(
                        com.example.data.model.DailyTeacherAttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<com.example.data.model.DailyTeacherAttendanceRecord> { it.dateIso }
                            .thenBy { it.teacherName.lowercase() }
                    )
                },
                onError = { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_STAFF_DAILY_ATTENDANCE, uid)
                    reportIfPermissionDenied(error, COLLECTION_STAFF_DAILY_ATTENDANCE)
                }
            )
        )
    }

    suspend fun loadDailyTeacherAttendancePage(
        userId: String,
        ownerId: String,
        isAdminOrPrincipal: Boolean,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 120
    ): FirestoreCachedQueryStore.FirestorePageResult<com.example.data.model.DailyTeacherAttendanceRecord> {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = ownerId.ifBlank { uid }
        val cacheKey = if (isAdminOrPrincipal) {
            "${COLLECTION_STAFF_DAILY_ATTENDANCE}_page_admin_$targetOwner"
        } else {
            "${COLLECTION_STAFF_DAILY_ATTENDANCE}_page_user_${targetOwner}_$uid"
        }
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = cacheKey,
            collectionGroup = COLLECTION_STAFF_DAILY_ATTENDANCE,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                val base = db.collection(COLLECTION_STAFF_DAILY_ATTENDANCE)
                    .whereEqualTo("ownerId", targetOwner)
                val filtered = if (isAdminOrPrincipal) base else base.whereEqualTo("teacherAuthUid", uid)
                filtered.orderBy("dateIso", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            com.example.data.model.DailyTeacherAttendanceRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                }
            }
        )
    }

    suspend fun saveDailyTeacherAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        teacherKey: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        status: com.example.data.model.TeacherDailyAttendanceStatus,
        remark: String = ""
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanOwner = ownerId.trim().take(128)
        val cleanDate = dateIso.trim().take(12)
        val cleanKey = teacherKey.trim().ifBlank { teacherUserId.ifBlank { teacherName } }.take(140)
        val docId = sanitizeId("${cleanOwner}_${cleanDate}_${cleanKey}")
        val docPath = "$COLLECTION_STAFF_DAILY_ATTENDANCE/$docId"
        return try {
            require(cleanOwner.isNotBlank() && cleanDate.length >= 8 && cleanKey.isNotBlank()) {
                "तिथि और शिक्षक विवरण आवश्यक हैं।"
            }
            val docRef = db.collection(COLLECTION_STAFF_DAILY_ATTENDANCE).document(docId)
            val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
            val safeAuthUids = safeAuthorizedList(authorizedUids + teacherAuthUid, cleanOwner, uid)
            val payload = hashMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "authorizedUids" to safeAuthUids,
                "dateIso" to cleanDate,
                "teacherKey" to cleanKey,
                "teacherUserId" to teacherUserId.trim().take(64),
                "teacherAuthUid" to teacherAuthUid.trim().take(128),
                "teacherName" to teacherName.trim().take(120),
                "status" to status.name,
                "remark" to remark.trim().take(240),
                "markedByUid" to uid,
                "markedByName" to currentUserName().take(120),
                "createdAt" to (existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STAFF_DAILY_ATTENDANCE)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            reportIfPermissionDenied(e, docPath)
            Result.failure(e)
        }
    }

    suspend fun bulkMarkAllTeachersPresent(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        teachers: List<com.example.data.model.DailyTeacherAttendanceRecord>
    ): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanOwner = ownerId.trim().take(128)
        val cleanDate = dateIso.trim().take(12)
        if (cleanOwner.isBlank() || cleanDate.length < 8 || teachers.isEmpty()) return Result.success(0)
        return try {
            // Preserve existing createdAt on updates so re-running 'Mark All Present' passes firestore.rules immutability check.
            val existingCreatedAtById = FirestoreCacheConfigurator.safeGetQuery(
                db.collection(COLLECTION_STAFF_DAILY_ATTENDANCE)
                    .whereEqualTo("ownerId", cleanOwner)
                    .whereEqualTo("dateIso", cleanDate)
            )?.documents?.associate { doc -> doc.id to doc.getTimestamp("createdAt") } ?: emptyMap()

            val actorName = currentUserName().take(120)
            val writeOps = teachers.map { t ->
                val key = t.teacherKey.ifBlank { t.teacherUserId.ifBlank { t.teacherName } }.take(140)
                val docId = sanitizeId("${cleanOwner}_${cleanDate}_${key}")
                val docRef = db.collection(COLLECTION_STAFF_DAILY_ATTENDANCE).document(docId)
                val safeAuthUids = safeAuthorizedList(authorizedUids + t.teacherAuthUid, cleanOwner, uid)
                val payload = hashMapOf<String, Any>(
                    "ownerId" to cleanOwner,
                    "authorizedUids" to safeAuthUids,
                    "dateIso" to cleanDate,
                    "teacherKey" to key,
                    "teacherUserId" to t.teacherUserId.trim().take(64),
                    "teacherAuthUid" to t.teacherAuthUid.trim().take(128),
                    "teacherName" to t.teacherName.trim().take(120),
                    "status" to com.example.data.model.TeacherDailyAttendanceStatus.PRESENT.name,
                    "remark" to "",
                    "markedByUid" to uid,
                    "markedByName" to actorName,
                    "createdAt" to (existingCreatedAtById[docId] ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                FirestoreCacheConfigurator.BatchWriteOp.Set(docRef, payload)
            }
            val count = FirestoreCacheConfigurator.commitBatchedWrites(db, writeOps, chunkSize = 350)
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STAFF_DAILY_ATTENDANCE)
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_STAFF_DAILY_ATTENDANCE/bulk")
            reportIfPermissionDenied(e, "$COLLECTION_STAFF_DAILY_ATTENDANCE/bulk")
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_DAILY_ARRANGEMENTS = "daily_teacher_arrangements"
        const val COLLECTION_TIMETABLE_CONFIGS = "timetable_configs"
        const val COLLECTION_STAFF_DAILY_ATTENDANCE = "staff_daily_attendance"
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
}
