package com.example.data.repository

import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AttendanceDelegation
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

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

    // --- REALTIME STREAMS ---

    @OptIn(ExperimentalCoroutinesApi::class)
    private inline fun <reified T : Any> observeWorkspaceCollection(
        collectionPath: String,
        userId: String,
        ownerId: String
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = ownerId.ifBlank { uid }

        emitAll(
            db.collection(collectionPath)
                .whereEqualTo("ownerId", targetOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, collectionPath, uid)
                    emit(emptyList())
                }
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
                resolvedAuthUid = runCatching {
                    db.collection("staff_profiles")
                        .whereEqualTo("ownerId", ownerId)
                        .whereEqualTo("email", cleanEmail)
                        .limit(1)
                        .get()
                        .await()
                        .documents
                        .firstOrNull()
                        ?.id
                        .orEmpty()
                }.getOrDefault("")
            }
            if (resolvedAuthUid.isBlank() && cleanEmail.contains("@")) {
                resolvedAuthUid = runCatching {
                    db.collection(UserRegistrationRepository.COLLECTION)
                        .whereEqualTo("email", cleanEmail)
                        .limit(1)
                        .get()
                        .await()
                        .documents
                        .firstOrNull()
                        ?.getString("linkedAuthUid")
                        .orEmpty()
                }.getOrDefault("")
            }

            val docRef = db.collection("class_teacher_assignments").document(docId)
            val existing = docRef.get().await()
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
                "createdAt" to (existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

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

        // 1. Ensure teacher is authorized in school_settings/{ownerId} (fixes PERMISSION_DENIED for imported/new teachers)
        runCatching {
            val settingsRef = db.collection("school_settings").document(ownerId)
            val snap = settingsRef.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (teacherAuthUid.isNotBlank()) {
                    updates["authorizedUids"] = FieldValue.arrayUnion(teacherAuthUid)
                }
                if (cleanEmail.contains("@")) {
                    updates["authorizedEmails"] = FieldValue.arrayUnion(cleanEmail)
                }
                settingsRef.update(updates).await()
            }
        }

        if (teacherAuthUid.isBlank()) return

        // 2. Sync /users/{teacherAuthUid} without removing existing assignedClassSections
        runCatching {
            val userRef = db.collection("users").document(teacherAuthUid)
            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                @Suppress("UNCHECKED_CAST")
                val existingSections = (userSnap.get("assignedClassSections") as? List<String>).orEmpty()
                val mergedSections = (existingSections + normKey).distinct().take(60)
                userRef.update(
                    mapOf(
                        "isClassTeacher" to true,
                        "classTeacherClass" to className,
                        "classTeacherSection" to section,
                        "assignedClassSections" to mergedSections,
                        "canMarkClassAttendance" to true,
                        "updatedByUid" to actorUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userRef.set(
                    mapOf(
                        "uid" to teacherAuthUid,
                        "ownerId" to ownerId,
                        "email" to cleanEmail,
                        "displayName" to teacherName,
                        "role" to com.example.data.model.StaffRole.TEACHER.name,
                        "accountStatus" to com.example.data.model.AccountStatus.APPROVED.name,
                        "isClassTeacher" to true,
                        "classTeacherClass" to className,
                        "classTeacherSection" to section,
                        "assignedClassSections" to listOf(normKey),
                        "canMarkClassAttendance" to true,
                        "canMarkBusAttendance" to false,
                        "assignedBusRoutes" to emptyList<String>(),
                        "updatedByUid" to actorUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

        // 3. Sync /staff_profiles/{teacherAuthUid} Class Teacher fields (preserving other fields)
        runCatching {
            val profRef = db.collection("staff_profiles").document(teacherAuthUid)
            val profSnap = profRef.get().await()
            if (profSnap.exists()) {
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
                ).await()
            }
        }

        // 4. Sync /teacher_permission_grants/{ownerId}_{teacherAuthUid} preserving existing classSpecificGrants
        runCatching {
            val grantDocId = "${ownerId}_${teacherAuthUid}"
            val grantRef = db.collection("teacher_permission_grants").document(grantDocId)
            val grantSnap = grantRef.get().await()
            if (grantSnap.exists()) {
                @Suppress("UNCHECKED_CAST")
                val existingAdditional = (grantSnap.get("additionalClassTeacherSections") as? List<String>).orEmpty()
                val existingPrimaryCls = grantSnap.getString("classTeacherClass").orEmpty()
                val existingPrimarySec = grantSnap.getString("classTeacherSection").orEmpty()
                val additionalUpdated = if (existingPrimaryCls.isNotBlank() &&
                    !(existingPrimaryCls.equals(className, true) && existingPrimarySec.equals(section, true))
                ) {
                    (existingAdditional + "${existingPrimaryCls.trim().uppercase()}_${existingPrimarySec.trim().ifBlank { "A" }.uppercase()}").distinct().take(10)
                } else existingAdditional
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
                ).await()
            } else {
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
                ).await()
            }
        }
    }

    suspend fun deleteClassTeacherAssignment(assignmentId: String): Result<Unit> {
        val docPath = "class_teacher_assignments/$assignmentId"
        return try {
            val actorUid = requireUserId()
            require(assignmentId.isNotBlank()) { "अमान्य असाइनमेंट आईडी।" }
            val docRef = db.collection("class_teacher_assignments").document(assignmentId)
            val snap = runCatching { docRef.get().await() }.getOrNull()
            val ownerId = snap?.getString("ownerId").orEmpty()
            val teacherAuthUid = snap?.getString("teacherAuthUid").orEmpty()
            val removedCls = snap?.getString("className").orEmpty()
            val removedSec = snap?.getString("section").orEmpty()

            docRef.delete().await()

            // Clear ONLY Class Teacher fields on backend docs if this was their active Class Teacher assignment,
            // strictly preserving all Subject Teacher mappings and other class assignments!
            if (ownerId.isNotBlank() && teacherAuthUid.isNotBlank()) {
                val remainingCtSnap = runCatching {
                    db.collection("class_teacher_assignments")
                        .whereEqualTo("ownerId", ownerId)
                        .whereEqualTo("teacherAuthUid", teacherAuthUid)
                        .get()
                        .await()
                }.getOrNull()
                val nextCt = remainingCtSnap?.documents?.firstOrNull { it.getBoolean("active") != false }
                val nextCls = nextCt?.getString("className").orEmpty()
                val nextSec = nextCt?.getString("section").orEmpty()
                val stillCt = nextCt != null

                runCatching {
                    val userRef = db.collection("users").document(teacherAuthUid)
                    if (userRef.get().await().exists()) {
                        userRef.update(
                            mapOf(
                                "isClassTeacher" to stillCt,
                                "classTeacherClass" to nextCls,
                                "classTeacherSection" to nextSec,
                                "updatedByUid" to actorUid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                runCatching {
                    val profRef = db.collection("staff_profiles").document(teacherAuthUid)
                    if (profRef.get().await().exists()) {
                        profRef.update(
                            mapOf(
                                "classTeacherClass" to nextCls,
                                "classTeacherSection" to nextSec,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                runCatching {
                    val grantRef = db.collection("teacher_permission_grants").document("${ownerId}_${teacherAuthUid}")
                    val grantSnap = grantRef.get().await()
                    if (grantSnap.exists()) {
                        val removedKey = "${removedCls.trim().uppercase()}_${removedSec.trim().ifBlank { "A" }.uppercase()}"
                        @Suppress("UNCHECKED_CAST")
                        val existingAdd = (grantSnap.get("additionalClassTeacherSections") as? List<String>).orEmpty()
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
                        ).await()
                    }
                }
            }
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
            val existing = docRef.get().await()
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
                "createdAt" to (existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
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
            db.collection("attendance_delegations").document(delegationId).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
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
            db.collection("attendance_delegations").document(delegationId).delete().await()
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
        periodsPerWeek: Int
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
        val cleanSection = section.trim().ifBlank { "A" }.take(10)
        val docId = sanitizeId("${ownerId}_${cleanTeacherId}_${cleanClass}_${cleanSection}_${cleanSubject.lowercase().hashCode().toUInt()}")
        val docPath = "teacher_subject_mappings/$docId"
        return try {
            require(cleanTeacherId.length >= 2 && cleanTeacherName.isNotBlank()) { "शिक्षक चुनें।" }
            require(cleanSubject.isNotBlank()) { "विषय का नाम दर्ज करें।" }
            require(cleanClass.isNotBlank()) { "कक्षा चुनें।" }
            val safePeriods = periodsPerWeek.coerceIn(1, 42)

            val docRef = db.collection("teacher_subject_mappings").document(docId)
            val existing = docRef.get().await()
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
                "active" to true,
                "createdByUid" to uid,
                "createdAt" to (existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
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
            db.collection("teacher_subject_mappings").document(mappingId).delete().await()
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
                    ).await()
                }
            }

            // 2. Save Subject Teacher mappings across all selected class-section combinations & subjects
            val cleanSubjects = subjects.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            for ((rawCls, rawSec) in subjectPairs.distinct()) {
                val cls = rawCls.trim()
                val sec = rawSec.trim().uppercase().ifBlank { "A" }
                if (cls.isBlank()) continue
                for (subject in cleanSubjects) {
                    val res = saveTeacherSubjectMapping(
                        ownerId = ownerId,
                        authorizedUids = authorizedUids,
                        teacherUserId = cleanTeacherId,
                        teacherAuthUid = cleanTeacherAuthUid,
                        teacherName = cleanTeacherName,
                        teacherEmail = cleanTeacherEmail,
                        subjectName = subject,
                        className = cls,
                        section = sec,
                        periodsPerWeek = periodsPerWeek
                    )
                    if (res.isFailure) return Result.failure(res.exceptionOrNull() ?: IllegalStateException("Subject mapping save failed"))
                    savedSubjectMappingCount++
                }
            }

            // 3. Best-effort sync of primary Class Teacher & Subject metadata onto staff_records & staff_profiles
            val allAssignedClasses = (classTeacherPairs.map { it.first } + subjectPairs.map { it.first })
                .map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val allAssignedSections = (classTeacherPairs.map { it.second } + subjectPairs.map { it.second })
                .map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct()
            val primaryCt = classTeacherPairs.firstOrNull()

            if (staffRecordId.isNotBlank()) {
                runCatching {
                    val staffRef = db.collection(StaffManagementRepository.COLLECTION_STAFF_RECORDS).document(staffRecordId)
                    val snap = staffRef.get().await()
                    if (snap.exists()) {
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
                        staffRef.update(updateMap).await()
                    }
                }
            }

            if (cleanTeacherAuthUid.isNotBlank()) {
                runCatching {
                    val profRef = db.collection("staff_profiles").document(cleanTeacherAuthUid)
                    val snap = profRef.get().await()
                    if (snap.exists()) {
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
                        profRef.update(updateMap).await()
                    }
                }
            }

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
        roomNo: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanClass = className.trim().take(20)
        val cleanSection = section.trim().ifBlank { "A" }.take(10)
        val safePeriod = periodNumber.coerceIn(1, 10)
        val cleanSubject = subjectName.trim().take(80)
        val cleanTeacherId = teacherUserId.trim().take(64)
        val cleanTeacherName = teacherName.trim().take(120)
        val docId = sanitizeId("${ownerId}_${cleanClass}_${cleanSection}_${dayOfWeek.name}_P$safePeriod")
        val docPath = "timetable_entries/$docId"
        return try {
            require(cleanClass.isNotBlank()) { "कक्षा चुनें।" }
            require(cleanSubject.isNotBlank()) { "विषय चुनें।" }
            require(cleanTeacherId.length >= 2 && cleanTeacherName.isNotBlank()) { "शिक्षक चुनें।" }

            val docRef = db.collection("timetable_entries").document(docId)
            val existing = docRef.get().await()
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
                "createdByUid" to uid,
                "createdAt" to (existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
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
            db.collection("timetable_entries").document(slotId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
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
