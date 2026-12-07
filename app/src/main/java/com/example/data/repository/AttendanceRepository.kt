package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Aggregated counts for a single class-section daily attendance register.
 */
data class AttendanceCounts(
    val totalStudents: Long,
    val presentCount: Long,
    val absentCount: Long,
    val leaveCount: Long
)

/**
 * Dedicated repository contract for saving, loading, and observing student daily attendance
 * records in Cloud Firestore (`attendance_records`).
 */
interface AttendanceRepository {

    /**
     * Streams all daily attendance records accessible to [userId] in real time,
     * sorted by date descending, then class and section.
     */
    fun observeAttendanceRecords(userId: String): Flow<List<AttendanceRecord>>

    /**
     * Streams ALL daily attendance records belonging to the shared central school ([schoolOwnerId]).
     */
    fun observeAttendanceForSchool(userId: String, schoolOwnerId: String): Flow<List<AttendanceRecord>>

    /**
     * Streams daily attendance records for a specific ISO date (`yyyy-MM-dd`) in real time.
     */
    fun observeAttendanceByDate(userId: String, dateIso: String): Flow<List<AttendanceRecord>>

    /**
     * Streams the attendance register for a specific [dateIso], [className], and [section].
     */
    fun observeClassAttendance(
        userId: String,
        dateIso: String,
        className: String,
        section: String
    ): Flow<AttendanceRecord?>

    /**
     * One-shot retrieval of all daily attendance records accessible to [userId].
     */
    suspend fun getAttendanceRecords(userId: String): Result<List<AttendanceRecord>>

    /**
     * One-shot retrieval of all daily attendance records in the shared central school ([schoolOwnerId]).
     */
    suspend fun getAttendanceForSchool(userId: String, schoolOwnerId: String): Result<List<AttendanceRecord>>

    /**
     * One-shot retrieval of all attendance records for a specific [dateIso] (`yyyy-MM-dd`).
     */
    suspend fun getAttendanceByDate(
        userId: String,
        dateIso: String
    ): Result<List<AttendanceRecord>>

    /**
     * One-shot retrieval of the attendance register document for [ownerId], [dateIso],
     * [className], and [section]. Returns `Result.success(null)` if not yet marked.
     */
    suspend fun getAttendanceForClassAndDate(
        ownerId: String,
        dateIso: String,
        className: String,
        section: String
    ): Result<AttendanceRecord?>

    /**
     * Creates or updates the class-section attendance register document for [dateIso]
     * in Cloud Firestore (`attendance_records/{recordId}`).
     */
    suspend fun saveAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, String>,
        markedByRole: StaffRole,
        markedByNameOverride: String? = null
    ): Result<Unit>

    /**
     * Records or updates a single student's attendance for [dateIso] by merging their status
     * into the class-section's Firestore document without overwriting other students' entries.
     */
    suspend fun saveSingleStudentAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        student: Student,
        dateIso: String,
        status: AttendanceStatus,
        markedByRole: StaffRole,
        markedByNameOverride: String? = null
    ): Result<Unit>

    /**
     * Permanently deletes an attendance register document by [recordId] (Admin / Principal only).
     */
    suspend fun deleteAttendanceRecord(recordId: String): Result<Unit>
}

/**
 * Cloud Firestore implementation of [AttendanceRepository] bound to the provisioned named
 * database (`R.string.firestore_database_id`). Enforces fail-fast auth checks, server timestamps,
 * structured error handling, and strict 1:1 parity with `firestore.rules`.
 */
class FirestoreAttendanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : AttendanceRepository {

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

    override fun observeAttendanceRecords(userId: String): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        emitAll(
            db.collection(COLLECTION_ATTENDANCE_RECORDS)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(ATTENDANCE_COMPARATOR)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_ATTENDANCE_RECORDS, uid)
                    throw error
                }
        )
    }

    override fun observeAttendanceForSchool(
        userId: String,
        schoolOwnerId: String
    ): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        emitAll(
            db.collection(COLLECTION_ATTENDANCE_RECORDS)
                .whereEqualTo("ownerId", targetOwner)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(ATTENDANCE_COMPARATOR)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_ATTENDANCE_RECORDS, uid)
                    throw error
                }
        )
    }

    override fun observeAttendanceByDate(
        userId: String,
        dateIso: String
    ): Flow<List<AttendanceRecord>> {
        val targetDate = dateIso.trim()
        return observeAttendanceRecords(userId).map { records ->
            records.filter { it.dateIso == targetDate }
        }
    }

    override fun observeClassAttendance(
        userId: String,
        dateIso: String,
        className: String,
        section: String
    ): Flow<AttendanceRecord?> {
        val targetDate = dateIso.trim()
        val targetClass = className.trim()
        val targetSection = section.trim()
        return observeAttendanceRecords(userId).map { records ->
            records.firstOrNull {
                it.dateIso == targetDate &&
                    it.className.equals(targetClass, ignoreCase = true) &&
                    it.section.equals(targetSection, ignoreCase = true)
            }
        }
    }

    override suspend fun getAttendanceRecords(userId: String): Result<List<AttendanceRecord>> {
        return try {
            val uid = requireUserId()
            require(uid == userId) { "Session mismatch" }
            val snapshot = db.collection(COLLECTION_ATTENDANCE_RECORDS)
                .whereArrayContains("authorizedUids", uid)
                .get()
                .await()
            val records = snapshot.toObjects(
                AttendanceRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedWith(ATTENDANCE_COMPARATOR)
            Result.success(records)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_ATTENDANCE_RECORDS)
            Result.failure(e)
        }
    }

    override suspend fun getAttendanceForSchool(
        userId: String,
        schoolOwnerId: String
    ): Result<List<AttendanceRecord>> {
        return try {
            val uid = requireUserId()
            require(uid == userId) { "Session mismatch" }
            val targetOwner = schoolOwnerId.trim().ifBlank { uid }
            val snapshot = db.collection(COLLECTION_ATTENDANCE_RECORDS)
                .whereEqualTo("ownerId", targetOwner)
                .get()
                .await()
            val records = snapshot.toObjects(
                AttendanceRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedWith(ATTENDANCE_COMPARATOR)
            Result.success(records)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_ATTENDANCE_RECORDS)
            Result.failure(e)
        }
    }

    override suspend fun getAttendanceByDate(
        userId: String,
        dateIso: String
    ): Result<List<AttendanceRecord>> {
        val targetDate = dateIso.trim()
        if (!isValidDateIso(targetDate)) {
            return Result.failure(IllegalArgumentException("अमान्य दिनांक प्रारूप (YYYY-MM-DD आवश्यक)।"))
        }
        return getAttendanceRecords(userId).map { records ->
            records.filter { it.dateIso == targetDate }
        }
    }

    override suspend fun getAttendanceForClassAndDate(
        ownerId: String,
        dateIso: String,
        className: String,
        section: String
    ): Result<AttendanceRecord?> {
        val cleanOwner = ownerId.trim()
        val cleanDate = dateIso.trim()
        val cleanClass = className.trim()
        val cleanSection = section.trim()
        val recordId = buildRecordId(cleanOwner, cleanDate, cleanClass, cleanSection)
        val docPath = "$COLLECTION_ATTENDANCE_RECORDS/$recordId"
        return try {
            requireUserId()
            require(cleanOwner.isNotBlank()) { "स्कूल आईडी आवश्यक है।" }
            require(isValidDateIso(cleanDate)) { "अमान्य दिनांक प्रारूप।" }
            require(cleanClass.isNotBlank() && cleanSection.isNotBlank()) { "कक्षा और सेक्शन आवश्यक हैं।" }

            val snap = db.collection(COLLECTION_ATTENDANCE_RECORDS)
                .document(recordId)
                .get()
                .await()
            val record = if (snap.exists()) {
                snap.toObject(
                    AttendanceRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else {
                null
            }
            Result.success(record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, String>,
        markedByRole: StaffRole,
        markedByNameOverride: String?
    ): Result<Unit> {
        val cleanOwner = ownerId.trim()
        val cleanDate = dateIso.trim()
        val cleanClass = className.trim().take(20)
        val cleanSection = section.trim().take(10)
        val recordId = buildRecordId(cleanOwner, cleanDate, cleanClass, cleanSection)
        val docPath = "$COLLECTION_ATTENDANCE_RECORDS/$recordId"

        return try {
            val uid = requireUserId()
            require(cleanOwner.isNotBlank()) { "स्कूल आईडी आवश्यक है।" }
            require(isValidDateIso(cleanDate)) { "अमान्य दिनांक प्रारूप।" }
            require(cleanClass.isNotBlank() && cleanSection.isNotBlank()) { "कक्षा और सेक्शन आवश्यक हैं।" }

            val sanitizedEntries = sanitizeEntries(entries)
            val counts = summarizeCounts(sanitizedEntries)
            val safeAuthorized = (authorizedUids + cleanOwner + uid)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(50)
            val safeRole = normalizeMarkerRole(markedByRole)
            val markerName = markedByNameOverride
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.take(100)
                ?: currentUserName()

            val docRef = db.collection(COLLECTION_ATTENDANCE_RECORDS).document(recordId)
            val existing = docRef.get().await()

            if (existing.exists()) {
                val existingLock = com.example.data.model.AttendanceLockStatus.safeValueOf(
                    existing.getString("lockStatus")
                )
                if (existingLock.isLockedForNonAdmin && !markedByRole.isAdminOrPrincipal) {
                    return Result.failure(
                        SecurityException("यह उपस्थिति लॉक हो चुकी है। केवल प्राचार्य/एडमिन ही संशोधन कर सकते हैं।")
                    )
                }
                docRef.update(
                    buildUpdatePayload(
                        counts = counts,
                        entries = sanitizedEntries,
                        markedByUid = uid,
                        markedByName = markerName,
                        markedByRole = safeRole
                    )
                ).await()
            } else {
                docRef.set(
                    buildCreatePayload(
                        ownerId = cleanOwner,
                        authorizedUids = safeAuthorized,
                        dateIso = cleanDate,
                        className = cleanClass,
                        section = cleanSection,
                        counts = counts,
                        entries = sanitizedEntries,
                        markedByUid = uid,
                        markedByName = markerName,
                        markedByRole = safeRole
                    )
                ).await()
            }
            val nowMillis = System.currentTimeMillis()
            val classAlert = com.example.util.AttendanceNotificationFormatter.buildClassAttendanceAlert(
                dateIso = cleanDate,
                className = cleanClass,
                section = cleanSection,
                markedByName = markerName,
                markedByRole = markedByRole,
                totalStudents = counts.totalStudents,
                presentCount = counts.presentCount,
                absentCount = counts.absentCount,
                leaveCount = counts.leaveCount,
                isLocked = false,
                nowMillis = nowMillis
            )
            AttendanceNotificationDispatcher.dispatchToAdminAndClassTeachers(
                db = db,
                ownerId = cleanOwner,
                actorUid = uid,
                actorName = markerName,
                alert = classAlert,
                statusTag = "SAVED",
                idPrefix = "cls_${cleanClass}_${cleanSection}_$cleanDate",
                affectedClasses = setOf(cleanClass to cleanSection),
                broadcastToApprovedStaff = false,
                nowMillis = nowMillis
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveSingleStudentAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        student: Student,
        dateIso: String,
        status: AttendanceStatus,
        markedByRole: StaffRole,
        markedByNameOverride: String?
    ): Result<Unit> {
        val cleanOwner = ownerId.trim()
        val cleanDate = dateIso.trim()
        val recordId = buildRecordId(cleanOwner, cleanDate, student.className, student.section)
        val docPath = "$COLLECTION_ATTENDANCE_RECORDS/$recordId"

        return try {
            requireUserId()
            require(student.id.isNotBlank()) { "मान्य विद्यार्थी चुनें।" }
            require(isValidDateIso(cleanDate)) { "अमान्य दिनांक प्रारूप।" }
            require(student.className.isNotBlank() && student.section.isNotBlank()) {
                "विद्यार्थी की कक्षा और सेक्शन आवश्यक हैं।"
            }

            val docRef = db.collection(COLLECTION_ATTENDANCE_RECORDS).document(recordId)
            val existing = docRef.get().await()
            val existingEntries = if (existing.exists()) {
                (existing.get("entries") as? Map<*, *>)
                    ?.entries
                    ?.mapNotNull { (k, v) ->
                        val ks = k as? String
                        val vs = v as? String
                        if (ks != null && vs != null) ks to vs else null
                    }
                    ?.toMap()
                    .orEmpty()
            } else {
                emptyMap()
            }

            val mergedEntries = mergeSingleStudentEntry(
                existingEntries = existingEntries,
                studentId = student.id,
                status = status
            )

            saveAttendance(
                ownerId = cleanOwner,
                authorizedUids = authorizedUids,
                dateIso = cleanDate,
                className = student.className,
                section = student.section,
                entries = mergedEntries,
                markedByRole = markedByRole,
                markedByNameOverride = markedByNameOverride
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteAttendanceRecord(recordId: String): Result<Unit> {
        val cleanId = recordId.trim()
        val docPath = "$COLLECTION_ATTENDANCE_RECORDS/$cleanId"
        return try {
            requireUserId()
            require(cleanId.isNotBlank()) { "अमान्य उपस्थिति रिकॉर्ड आईडी।" }
            db.collection(COLLECTION_ATTENDANCE_RECORDS).document(cleanId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_ATTENDANCE_RECORDS = "attendance_records"
        const val MAX_ENTRIES_PER_RECORD = 500
        private val DATE_ISO_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

        val ATTENDANCE_COMPARATOR: Comparator<AttendanceRecord> = compareByDescending<AttendanceRecord> {
            it.dateIso
        }.thenBy {
            it.className.trim().toIntOrNull() ?: 99
        }.thenBy {
            it.className.lowercase()
        }.thenBy {
            it.section.lowercase()
        }

        fun isValidDateIso(dateIso: String): Boolean =
            DATE_ISO_REGEX.matches(dateIso.trim())

        fun buildRecordId(
            ownerId: String,
            dateIso: String,
            className: String,
            section: String
        ): String {
            val raw = "${ownerId.trim()}_${dateIso.trim()}_${className.trim()}_${section.trim()}"
            return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        }

        fun sanitizeEntries(entries: Map<String, String>): Map<String, String> =
            entries.entries
                .asSequence()
                .mapNotNull { (studentId, rawStatus) ->
                    val key = studentId.trim()
                    if (key.isEmpty()) return@mapNotNull null
                    val normalizedStatus = AttendanceStatus.safeValueOf(rawStatus.trim().uppercase()).name
                    key to normalizedStatus
                }
                .take(MAX_ENTRIES_PER_RECORD)
                .toMap()

        fun summarizeCounts(entries: Map<String, String>): AttendanceCounts {
            val total = entries.size.toLong()
            val present = entries.values.count { it == AttendanceStatus.PRESENT.name }.toLong()
            val absent = entries.values.count { it == AttendanceStatus.ABSENT.name }.toLong()
            val leave = entries.values.count { it == AttendanceStatus.LEAVE.name }.toLong()
            return AttendanceCounts(
                totalStudents = total,
                presentCount = present,
                absentCount = absent,
                leaveCount = leave
            )
        }

        fun mergeSingleStudentEntry(
            existingEntries: Map<String, String>,
            studentId: String,
            status: AttendanceStatus
        ): Map<String, String> {
            require(studentId.isNotBlank()) { "studentId must not be blank" }
            return existingEntries.toMutableMap().apply {
                put(studentId.trim(), status.name)
            }
        }

        /**
         * Ensures `markedByRole` matches Firestore security rule allow-list
         * (`['PRINCIPAL', 'ADMIN', 'TEACHER']`).
         */
        internal fun normalizeMarkerRole(role: StaffRole): StaffRole = when (role) {
            StaffRole.SUPER_ADMIN,
            StaffRole.ADMIN,
            StaffRole.PRINCIPAL,
            StaffRole.VICE_PRINCIPAL,
            StaffRole.TEACHER,
            StaffRole.COMPUTER_OPERATOR -> role
            else -> StaffRole.TEACHER
        }

        internal fun buildCreatePayload(
            ownerId: String,
            authorizedUids: List<String>,
            dateIso: String,
            className: String,
            section: String,
            counts: AttendanceCounts,
            entries: Map<String, String>,
            markedByUid: String,
            markedByName: String,
            markedByRole: StaffRole
        ): Map<String, Any> = mapOf(
            "ownerId" to ownerId,
            "authorizedUids" to authorizedUids,
            "dateIso" to dateIso,
            "className" to className.trim().take(20),
            "section" to section.trim().take(10),
            "totalStudents" to counts.totalStudents,
            "presentCount" to counts.presentCount,
            "absentCount" to counts.absentCount,
            "leaveCount" to counts.leaveCount,
            "entries" to entries,
            "markedByUid" to markedByUid,
            "markedByName" to markedByName.take(100),
            "markedByRole" to normalizeMarkerRole(markedByRole).name,
            "markedBy" to markedByUid,
            "role" to markedByRole.toAttendanceSourceRole(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        internal fun buildUpdatePayload(
            counts: AttendanceCounts,
            entries: Map<String, String>,
            markedByUid: String,
            markedByName: String,
            markedByRole: StaffRole
        ): Map<String, Any> = mapOf(
            "totalStudents" to counts.totalStudents,
            "presentCount" to counts.presentCount,
            "absentCount" to counts.absentCount,
            "leaveCount" to counts.leaveCount,
            "entries" to entries,
            "markedByUid" to markedByUid,
            "markedByName" to markedByName.take(100),
            "markedByRole" to normalizeMarkerRole(markedByRole).name,
            "markedBy" to markedByUid,
            "role" to markedByRole.toAttendanceSourceRole(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
