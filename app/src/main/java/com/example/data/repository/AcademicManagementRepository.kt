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
        teacherMobile: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanClass = className.trim().take(20)
        val cleanSection = section.trim().ifBlank { "A" }.take(10)
        val cleanTeacherId = teacherUserId.trim().take(64)
        val cleanTeacherName = teacherName.trim().take(120)
        val docId = sanitizeId("${ownerId}_${cleanClass}_${cleanSection}")
        val docPath = "class_teacher_assignments/$docId"
        return try {
            require(cleanClass.isNotBlank()) { "कक्षा चुनें।" }
            require(cleanTeacherId.length >= 2) { "मान्य शिक्षक ID आवश्यक है।" }
            require(cleanTeacherName.isNotBlank()) { "शिक्षक का नाम आवश्यक है।" }

            val docRef = db.collection("class_teacher_assignments").document(docId)
            val existing = docRef.get().await()
            val safeAuthUids = safeAuthorizedList(authorizedUids + teacherAuthUid, ownerId, uid)

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "authorizedUids" to safeAuthUids,
                "className" to cleanClass,
                "section" to cleanSection,
                "teacherUserId" to cleanTeacherId,
                "teacherAuthUid" to teacherAuthUid.trim().take(128),
                "teacherName" to cleanTeacherName,
                "teacherEmail" to teacherEmail.trim().lowercase().take(150),
                "teacherMobile" to teacherMobile.trim().take(20),
                "active" to true,
                "assignedByUid" to uid,
                "assignedByName" to currentUserName(),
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

    suspend fun deleteClassTeacherAssignment(assignmentId: String): Result<Unit> {
        val docPath = "class_teacher_assignments/$assignmentId"
        return try {
            requireUserId()
            require(assignmentId.isNotBlank()) { "अमान्य असाइनमेंट आईडी।" }
            db.collection("class_teacher_assignments").document(assignmentId).delete().await()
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
