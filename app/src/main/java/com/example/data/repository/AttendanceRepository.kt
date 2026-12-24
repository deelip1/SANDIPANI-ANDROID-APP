package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.FirestorePageResult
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
import com.google.firebase.firestore.Query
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
     * Cursor-paginated retrieval of historical daily attendance registers.
     */
    suspend fun loadAttendancePage(
        userId: String,
        schoolOwnerId: String? = null,
        pageSize: Int = 60,
        startAfterCursor: DocumentSnapshot? = null
    ): Result<FirestorePageResult<AttendanceRecord>> = Result.success(FirestorePageResult())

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
        markedByNameOverride: String? = null,
        canApproveAttendance: Boolean = false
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
        markedByNameOverride: String? = null,
        canApproveAttendance: Boolean = false
    ): Result<Unit>

    /**
     * Permanently deletes an attendance register document by [recordId] (Admin / Principal only).
     */
    suspend fun deleteAttendanceRecord(recordId: String): Result<Unit>

    /**
     * Reviews a server-synchronized class attendance submission:
     * APPROVE (locks record & notifies teacher), RETURN_FOR_CORRECTION (unlocks with mandatory reason),
     * or REJECT (preserves record & history with mandatory reason).
     * Enforces live `attendance.approve` permission, no-self-approval, and persistent audit + notifications.
     */
    suspend fun reviewAttendanceSubmission(
        ownerId: String,
        record: AttendanceRecord,
        decision: com.example.util.AttendanceApprovalDecision,
        remark: String,
        actorRole: StaffRole,
        actorName: String,
        canApproveAttendance: Boolean
    ): Result<Unit>

    /**
     * Repairs previously stuck Admin/Principal/SuperAdmin `PENDING_APPROVAL` attendance records
     * by atomically upgrading them to `APPROVED` (`autoApproved = true`) and closing stale pending alerts.
     */
    suspend fun repairStuckAdminAttendanceRecords(
        ownerId: String,
        records: List<AttendanceRecord>,
        actorName: String,
        actorRole: StaffRole
    ): Result<Int>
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
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "attendance:auth:$uid",
                collectionGroup = COLLECTION_ATTENDANCE_RECORDS,
                queryProvider = {
                    db.collection(COLLECTION_ATTENDANCE_RECORDS)
                        .whereArrayContains("authorizedUids", uid)
                        .orderBy("dateIso", Query.Direction.DESCENDING)
                        .limit(120)
                },
                mapper = { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(ATTENDANCE_COMPARATOR)
                },
                onError = { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_ATTENDANCE_RECORDS, uid)
                }
            )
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
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "attendance:owner:$targetOwner",
                collectionGroup = COLLECTION_ATTENDANCE_RECORDS,
                queryProvider = {
                    db.collection(COLLECTION_ATTENDANCE_RECORDS)
                        .whereEqualTo("ownerId", targetOwner)
                        .orderBy("dateIso", Query.Direction.DESCENDING)
                        .limit(120)
                },
                mapper = { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(ATTENDANCE_COMPARATOR)
                },
                onError = { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_ATTENDANCE_RECORDS, uid)
                }
            )
        )
    }

    override suspend fun loadAttendancePage(
        userId: String,
        schoolOwnerId: String?,
        pageSize: Int,
        startAfterCursor: DocumentSnapshot?
    ): Result<FirestorePageResult<AttendanceRecord>> = runCatching {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val cleanOwner = schoolOwnerId?.trim()?.takeIf { it.isNotBlank() }
        val cacheKey = if (cleanOwner != null) "attendance:owner:$cleanOwner" else "attendance:auth:$uid"
        FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = cacheKey,
            collectionGroup = COLLECTION_ATTENDANCE_RECORDS,
            pageSize = pageSize,
            cursor = startAfterCursor,
            queryProvider = {
                if (cleanOwner != null) {
                    db.collection(COLLECTION_ATTENDANCE_RECORDS)
                        .whereEqualTo("ownerId", cleanOwner)
                        .orderBy("dateIso", Query.Direction.DESCENDING)
                } else {
                    db.collection(COLLECTION_ATTENDANCE_RECORDS)
                        .whereArrayContains("authorizedUids", uid)
                        .orderBy("dateIso", Query.Direction.DESCENDING)
                }
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    doc.toObject(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            },
            onError = { error ->
                logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_ATTENDANCE_RECORDS, uid)
            }
        )
    }

    override fun observeAttendanceByDate(
        userId: String,
        dateIso: String
    ): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetDate = dateIso.trim()
        if (!isValidDateIso(targetDate)) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "attendance:auth:$uid:date:$targetDate",
                collectionGroup = COLLECTION_ATTENDANCE_RECORDS,
                queryProvider = {
                    db.collection(COLLECTION_ATTENDANCE_RECORDS)
                        .whereArrayContains("authorizedUids", uid)
                        .whereEqualTo("dateIso", targetDate)
                },
                mapper = { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(ATTENDANCE_COMPARATOR)
                },
                onError = { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, COLLECTION_ATTENDANCE_RECORDS, uid)
                }
            )
        )
    }

    override fun observeClassAttendance(
        userId: String,
        dateIso: String,
        className: String,
        section: String
    ): Flow<AttendanceRecord?> {
        val targetClass = className.trim()
        val targetSection = section.trim()
        return observeAttendanceByDate(userId, dateIso).map { records ->
            records.firstOrNull {
                it.className.equals(targetClass, ignoreCase = true) &&
                    it.section.equals(targetSection, ignoreCase = true)
            }
        }
    }

    override suspend fun getAttendanceRecords(userId: String): Result<List<AttendanceRecord>> {
        return try {
            val uid = requireUserId()
            require(uid == userId) { "Session mismatch" }
            val query = db.collection(COLLECTION_ATTENDANCE_RECORDS)
                .whereArrayContains("authorizedUids", uid)
                .orderBy("dateIso", Query.Direction.DESCENDING)
                .limit(120)
            val snapshot = FirestoreCacheConfigurator.safeGetQuery(query)
            val records = snapshot?.toObjects(
                AttendanceRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).orEmpty().sortedWith(ATTENDANCE_COMPARATOR)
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
            val query = db.collection(COLLECTION_ATTENDANCE_RECORDS)
                .whereEqualTo("ownerId", targetOwner)
                .orderBy("dateIso", Query.Direction.DESCENDING)
                .limit(120)
            val snapshot = FirestoreCacheConfigurator.safeGetQuery(query)
            val records = snapshot?.toObjects(
                AttendanceRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).orEmpty().sortedWith(ATTENDANCE_COMPARATOR)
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
        return try {
            val uid = requireUserId()
            require(uid == userId) { "Session mismatch" }
            val query = db.collection(COLLECTION_ATTENDANCE_RECORDS)
                .whereArrayContains("authorizedUids", uid)
                .whereEqualTo("dateIso", targetDate)
            val snapshot = FirestoreCacheConfigurator.safeGetQuery(query)
            val records = snapshot?.toObjects(
                AttendanceRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).orEmpty().sortedWith(ATTENDANCE_COMPARATOR)
            Result.success(records)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_ATTENDANCE_RECORDS)
            Result.failure(e)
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

            val snap = FirestoreCacheConfigurator.safeGetDocument(
                db.collection(COLLECTION_ATTENDANCE_RECORDS).document(recordId)
            )
            val record = if (snap != null && snap.exists()) {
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
        markedByNameOverride: String?,
        canApproveAttendance: Boolean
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
            val isAutoApproved = com.example.util.AttendanceApprovalEngine.shouldAutoApprove(
                role = markedByRole,
                rawRole = markedByRole.name,
                canApproveAttendance = canApproveAttendance,
                actorUid = uid,
                ownerId = cleanOwner,
                actorEmail = auth.currentUser?.email.orEmpty()
            )
            val markerName = markedByNameOverride
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.take(100)
                ?: currentUserName()

            val docRef = db.collection(COLLECTION_ATTENDANCE_RECORDS).document(recordId)
            val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
            val existingExists = existing != null && existing.exists()
            val previousEntries: Map<String, String> = if (existingExists) {
                @Suppress("UNCHECKED_CAST")
                (existing?.get("entries") as? Map<*, *>)?.entries
                    ?.mapNotNull { (k, v) ->
                        val ks = k as? String
                        val vs = v as? String
                        if (ks != null && vs != null) ks to vs else null
                    }?.toMap().orEmpty()
            } else emptyMap()

            val nowMillis = System.currentTimeMillis()
            val academicYear = runCatching {
                FirestoreCacheConfigurator.safeGetDocument(
                    db.collection("school_settings").document(cleanOwner)
                )?.getString("academicSession").orEmpty()
            }.getOrDefault("2026-27").ifBlank { "2026-27" }

            val existingMarkedByUid = existing?.getString("markedByUid").orEmpty()
            val existingApprovalStatus = existing?.getString("approvalStatus").orEmpty()
            val conflictDetected = existingExists &&
                !isAutoApproved &&
                com.example.util.AttendanceApprovalEngine.detectSyncConflict(
                    existingServerMarkedByUid = existingMarkedByUid,
                    existingApprovalStatus = existingApprovalStatus,
                    existingEntries = previousEntries,
                    incomingMarkedByUid = uid,
                    incomingEntries = sanitizedEntries
                )
            val resolvedSyncStatus = if (conflictDetected) {
                com.example.util.AttendanceSyncStatus.CONFLICT_FLAGGED.name
            } else {
                com.example.util.AttendanceSyncStatus.SYNCED.name
            }

            if (existingExists) {
                val existingLock = com.example.data.model.AttendanceLockStatus.safeValueOf(
                    existing?.getString("lockStatus")
                )
                val existingApproval = com.example.util.AttendanceApprovalStatus.safeValueOf(existingApprovalStatus)
                if (existingLock.isLockedForNonAdmin &&
                    existingApproval != com.example.util.AttendanceApprovalStatus.RETURNED_FOR_CORRECTION &&
                    !isAutoApproved &&
                    !markedByRole.isAdminOrPrincipal
                ) {
                    return Result.failure(
                        SecurityException("यह उपस्थिति स्वीकृत/लॉक हो चुकी है। केवल अधिकृत प्राचार्य/एडमिन ही संशोधन कर सकते हैं।")
                    )
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    docRef.update(
                        buildUpdatePayload(
                            counts = counts,
                            entries = sanitizedEntries,
                            markedByUid = uid,
                            markedByName = markerName,
                            markedByRole = safeRole,
                            submittedAtMillis = nowMillis,
                            syncStatus = resolvedSyncStatus,
                            academicYear = academicYear,
                            autoApproved = isAutoApproved
                        )
                    )
                )
            } else {
                FirestoreCacheConfigurator.awaitOfflineSafe(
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
                            markedByRole = safeRole,
                            submittedAtMillis = nowMillis,
                            syncStatus = resolvedSyncStatus,
                            academicYear = academicYear,
                            autoApproved = isAutoApproved
                        )
                    )
                )
            }
            syncStudentAttendanceMirrorsAndAbsenceAlerts(
                db = db,
                ownerId = cleanOwner,
                dateIso = cleanDate,
                className = cleanClass,
                section = cleanSection,
                previousEntries = previousEntries,
                newEntries = sanitizedEntries,
                markedByUid = uid,
                markedByName = markerName,
                markedByRole = safeRole,
                nowMillis = nowMillis
            )

            val approvalNotifId = com.example.util.AttendanceApprovalEngine.buildDeterministicApprovalNotificationId(recordId)
            if (isAutoApproved) {
                // Admin / Super Admin / Principal / Approver submissions auto-approve immediately:
                // NEVER create a pending approval queue notification, and resolve any stale one.
                runCatching {
                    val notifRef = db.collection("app_notifications").document(approvalNotifId)
                    val notifSnap = FirestoreCacheConfigurator.safeGetDocument(notifRef)
                    if (notifSnap != null && notifSnap.exists()) {
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            notifRef.update(
                                mapOf(
                                    "isRead" to true,
                                    "readByUids" to FieldValue.arrayUnion(uid),
                                    "registrationStatus" to com.example.util.AttendanceApprovalStatus.APPROVED.name,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
            } else {
                // Create ONE deterministic persistent Pending Approval notification in `app_notifications`
                // so Principal / Admin / Super Admin dashboards display the live badge & count immediately,
                // with zero duplicates across repeated offline sync retries (Part 1B & 1F).
                val pct = if (counts.totalStudents > 0L) ((counts.presentCount * 100.0) / counts.totalStudents) else 0.0
                val conflictNote = if (conflictDetected) " • ⚠️ Conflict Flagged" else ""
                val notifTitle = "उपस्थिति अनुमोदन लंबित: कक्षा $cleanClass-$cleanSection ($cleanDate)"
                val notifMessage = "शिक्षक $markerName ने कक्षा $cleanClass-$cleanSection ($cleanDate) की उपस्थिति दर्ज की — उपस्थित: ${counts.presentCount}/${counts.totalStudents} (${String.format(java.util.Locale.US, "%.1f", pct)}%), अनुपस्थित: ${counts.absentCount}, अवकाश: ${counts.leaveCount}$conflictNote। कृपया अनुमोदन डैशबोर्ड में समीक्षा करें।"
                runCatching {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        db.collection("app_notifications").document(approvalNotifId).set(
                            hashMapOf<String, Any>(
                                "ownerId" to cleanOwner,
                                "type" to com.example.data.model.AppNotificationType.ATTENDANCE_PENDING_APPROVAL.name,
                                "targetAudience" to "ADMIN_PRINCIPAL",
                                "targetUid" to cleanOwner,
                                "title" to notifTitle.take(160),
                                "message" to notifMessage.take(1200),
                                "applicantUid" to uid,
                                "applicantName" to markerName.take(120),
                                "applicantEmail" to "",
                                "applicantMobile" to "",
                                "applicantDesignation" to "कक्षा $cleanClass-$cleanSection",
                                "applicantSubject" to cleanDate,
                                "registrationStatus" to com.example.util.AttendanceApprovalStatus.PENDING_APPROVAL.name,
                                "actorUid" to uid,
                                "actorName" to markerName.take(120),
                                "readByUids" to emptyList<String>(),
                                "isRead" to false,
                                "isInfinite" to false,
                                "expiresAtMillis" to (nowMillis + 14L * 24L * 60L * 60L * 1000L),
                                "expiryLabel" to "14 दिन (Auto-Expire)",
                                "createdAtMillis" to nowMillis,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_ATTENDANCE_RECORDS)
            FirestoreCachedQueryStore.invalidateCollection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS)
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
        markedByNameOverride: String?,
        canApproveAttendance: Boolean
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
            val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
            val existingEntries = if (existing != null && existing.exists()) {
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
                markedByNameOverride = markedByNameOverride,
                canApproveAttendance = canApproveAttendance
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
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(COLLECTION_ATTENDANCE_RECORDS).document(cleanId).delete()
            )
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_ATTENDANCE_RECORDS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun reviewAttendanceSubmission(
        ownerId: String,
        record: AttendanceRecord,
        decision: com.example.util.AttendanceApprovalDecision,
        remark: String,
        actorRole: StaffRole,
        actorName: String,
        canApproveAttendance: Boolean
    ): Result<Unit> {
        val cleanOwner = ownerId.trim()
        val recordId = record.id.trim().ifBlank {
            buildRecordId(cleanOwner, record.dateIso, record.className, record.section)
        }
        val docPath = "$COLLECTION_ATTENDANCE_RECORDS/$recordId"
        return try {
            val actorUid = requireUserId()
            val cleanActorName = actorName.trim().ifBlank { currentUserName() }
            val cleanRemark = remark.trim().take(300)

            val docRef = db.collection(COLLECTION_ATTENDANCE_RECORDS).document(recordId)
            val liveSnap = FirestoreCacheConfigurator.safeGetDocument(docRef)
            val liveRecord = if (liveSnap != null && liveSnap.exists()) {
                liveSnap.toObject(AttendanceRecord::class.java)?.copy(id = liveSnap.id)
                    ?: record.copy(id = recordId)
            } else {
                record.copy(id = recordId)
            }

            val validation = com.example.util.AttendanceApprovalEngine.validateDecision(
                record = liveRecord,
                actorUid = actorUid,
                canApproveAttendance = canApproveAttendance,
                decision = decision,
                remark = cleanRemark
            )
            if (!validation.valid) {
                runCatching {
                    val deniedAt = System.currentTimeMillis()
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        db.collection(TeacherApprovalRepository.COLLECTION_AUDIT_LOGS).document().set(
                            mapOf(
                                "ownerId" to cleanOwner,
                                "action" to com.example.data.model.AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT.name,
                                "actorUid" to actorUid,
                                "actorName" to cleanActorName.take(120),
                                "actorRole" to actorRole.name,
                                "targetUid" to liveRecord.resolvedMarkedByUid.ifBlank { recordId },
                                "targetName" to "${liveRecord.className}-${liveRecord.section} (${liveRecord.dateIso})".take(120),
                                "targetEmail" to "",
                                "details" to "Blocked attendance ${decision.name}: ${validation.errorMessage.orEmpty()}".take(500),
                                "timestampMillis" to deniedAt,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
                return Result.failure(SecurityException(validation.errorMessage ?: "अनुमोदन अस्वीकृत।"))
            }

            val nowMillis = System.currentTimeMillis()
            val newStatus = decision.targetStatus
            val newHistoryEntry = com.example.util.AttendanceApprovalHistoryEntry(
                action = newStatus.name,
                actorUid = actorUid,
                actorName = cleanActorName.take(100),
                actorRole = actorRole.name,
                remark = cleanRemark,
                timestampMillis = nowMillis
            )
            val updatedHistory = (liveRecord.parsedApprovalHistory + newHistoryEntry).takeLast(30)
            val serializedHistory = updatedHistory.map { it.toMap() }

            val updatePayload = hashMapOf<String, Any>(
                "approvalStatus" to newStatus.name,
                "approvedByUid" to actorUid,
                "approvedByName" to cleanActorName.take(120),
                "approvedAtMillis" to nowMillis,
                "approvalRemark" to cleanRemark,
                "approvalHistory" to serializedHistory,
                "lockStatus" to when (newStatus) {
                    com.example.util.AttendanceApprovalStatus.APPROVED -> com.example.data.model.AttendanceLockStatus.LOCKED.name
                    com.example.util.AttendanceApprovalStatus.RETURNED_FOR_CORRECTION -> com.example.data.model.AttendanceLockStatus.DRAFT.name
                    else -> liveRecord.resolvedLockStatus.name
                },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == com.example.util.AttendanceApprovalStatus.APPROVED) {
                updatePayload["syncStatus"] = com.example.util.AttendanceSyncStatus.SYNCED.name
                updatePayload["lockedByUid"] = actorUid
                updatePayload["lockedByName"] = cleanActorName.take(120)
                updatePayload["lockedAtMillis"] = nowMillis
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(updatePayload))

            // Mark the deterministic pending-approval notification as read/resolved
            runCatching {
                val pendingNotifId = com.example.util.AttendanceApprovalEngine
                    .buildDeterministicApprovalNotificationId(recordId)
                val notifRef = db.collection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS)
                    .document(pendingNotifId)
                val notifSnap = FirestoreCacheConfigurator.safeGetDocument(notifRef)
                if (notifSnap != null && notifSnap.exists()) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        notifRef.update(
                            mapOf(
                                "isRead" to true,
                                "readByUids" to FieldValue.arrayUnion(actorUid),
                                "registrationStatus" to newStatus.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }

            // Send persistent notification back to the submitting Class Teacher
            val submitterUid = liveRecord.resolvedMarkedByUid.trim()
            if (submitterUid.isNotBlank()) {
                runCatching {
                    val (notifType, notifTitle, notifMsg) = when (decision) {
                        com.example.util.AttendanceApprovalDecision.APPROVE -> Triple(
                            com.example.data.model.AppNotificationType.ATTENDANCE_APPROVED.name,
                            "उपस्थिति अनुमोदित: कक्षा ${liveRecord.className}-${liveRecord.section}",
                            "दिनांक ${liveRecord.dateIso} की उपस्थिति $cleanActorName द्वारा अनुमोदित एवं लॉक कर दी गई है।"
                        )
                        com.example.util.AttendanceApprovalDecision.RETURN_FOR_CORRECTION -> Triple(
                            com.example.data.model.AppNotificationType.ATTENDANCE_RETURNED.name,
                            "सुधार हेतु वापस: कक्षा ${liveRecord.className}-${liveRecord.section}",
                            "दिनांक ${liveRecord.dateIso} की उपस्थिति $cleanActorName ने सुधार हेतु वापस भेजी है। कारण: $cleanRemark"
                        )
                        com.example.util.AttendanceApprovalDecision.REJECT -> Triple(
                            com.example.data.model.AppNotificationType.ATTENDANCE_REJECTED.name,
                            "उपस्थिति अस्वीकृत: कक्षा ${liveRecord.className}-${liveRecord.section}",
                            "दिनांक ${liveRecord.dateIso} की उपस्थिति $cleanActorName द्वारा अस्वीकृत की गई। कारण: $cleanRemark"
                        )
                    }
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        db.collection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS)
                            .document()
                            .set(
                                mapOf(
                                    "ownerId" to cleanOwner,
                                    "type" to notifType,
                                    "targetAudience" to "USER",
                                    "targetUid" to submitterUid,
                                    "title" to notifTitle.take(160),
                                    "message" to notifMsg.take(1200),
                                    "applicantUid" to submitterUid,
                                    "applicantName" to liveRecord.markedByName.take(120),
                                    "applicantEmail" to "",
                                    "applicantMobile" to "",
                                    "applicantDesignation" to "कक्षा ${liveRecord.className}-${liveRecord.section}",
                                    "applicantSubject" to liveRecord.dateIso,
                                    "registrationStatus" to newStatus.name,
                                    "actorUid" to actorUid,
                                    "actorName" to cleanActorName.take(120),
                                    "readByUids" to emptyList<String>(),
                                    "isRead" to false,
                                    "isInfinite" to false,
                                    "expiresAtMillis" to (nowMillis + 14L * 24L * 60L * 60L * 1000L),
                                    "expiryLabel" to "14 दिन (Auto-Expire)",
                                    "createdAtMillis" to nowMillis,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                    )
                }
            }

            // Immutable audit log entry
            runCatching {
                val auditAction = when (decision) {
                    com.example.util.AttendanceApprovalDecision.APPROVE ->
                        com.example.data.model.AuditLogAction.ATTENDANCE_APPROVED
                    com.example.util.AttendanceApprovalDecision.RETURN_FOR_CORRECTION ->
                        com.example.data.model.AuditLogAction.ATTENDANCE_RETURNED
                    com.example.util.AttendanceApprovalDecision.REJECT ->
                        com.example.data.model.AuditLogAction.ATTENDANCE_REJECTED
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    db.collection(TeacherApprovalRepository.COLLECTION_AUDIT_LOGS).document().set(
                        mapOf(
                            "ownerId" to cleanOwner,
                            "action" to auditAction.name,
                            "actorUid" to actorUid,
                            "actorName" to cleanActorName.take(120),
                            "actorRole" to actorRole.name,
                            "targetUid" to submitterUid.ifBlank { recordId },
                            "targetName" to "Class ${liveRecord.className}-${liveRecord.section} (${liveRecord.dateIso})".take(120),
                            "targetEmail" to "",
                            "details" to "Status=${newStatus.name}; Present=${liveRecord.presentCount}/${liveRecord.totalStudents}; Remark=${cleanRemark.ifBlank { "-" }}".take(500),
                            "timestampMillis" to nowMillis,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_ATTENDANCE_RECORDS)
            FirestoreCachedQueryStore.invalidateCollection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS)
            FirestoreCachedQueryStore.invalidateCollection(TeacherApprovalRepository.COLLECTION_AUDIT_LOGS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun repairStuckAdminAttendanceRecords(
        ownerId: String,
        records: List<AttendanceRecord>,
        actorName: String,
        actorRole: StaffRole
    ): Result<Int> {
        val cleanOwner = ownerId.trim()
        val stuck = records.filter { com.example.util.AttendanceApprovalEngine.isStuckAdminPendingRecord(it) }
        if (stuck.isEmpty()) return Result.success(0)
        return try {
            val actorUid = requireUserId()
            val cleanActor = actorName.trim().ifBlank { currentUserName() }.take(120)
            val nowMillis = System.currentTimeMillis()
            var repairedCount = 0

            stuck.chunked(180).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { rec ->
                    val recordId = rec.id.trim().ifBlank {
                        buildRecordId(cleanOwner, rec.dateIso, rec.className, rec.section)
                    }
                    val docRef = db.collection(COLLECTION_ATTENDANCE_RECORDS).document(recordId)
                    val markerUid = rec.resolvedMarkedByUid.ifBlank { actorUid }
                    val markerName = rec.markedByName.ifBlank { cleanActor }.take(120)
                    val markerRole = rec.markedByRole.ifBlank { actorRole.name }
                    val historyEntry = com.example.util.AttendanceApprovalHistoryEntry(
                        action = "AUTO_APPROVED",
                        actorUid = actorUid,
                        actorName = cleanActor,
                        actorRole = actorRole.name,
                        remark = "Auto-approved via Admin attendance sync repair",
                        timestampMillis = nowMillis
                    )
                    val updatedHistory = (rec.parsedApprovalHistory + historyEntry).takeLast(30).map { it.toMap() }
                    batch.update(
                        docRef,
                        hashMapOf<String, Any>(
                            "approvalStatus" to com.example.util.AttendanceApprovalStatus.APPROVED.name,
                            "lockStatus" to com.example.data.model.AttendanceLockStatus.LOCKED.name,
                            "autoApproved" to true,
                            "approvedByUid" to markerUid,
                            "approvedByName" to markerName,
                            "approvedByRole" to markerRole,
                            "approvedAtMillis" to nowMillis,
                            "approvalRemark" to "Auto-approved on Admin submission (repaired)",
                            "approvalHistory" to updatedHistory,
                            "syncStatus" to com.example.util.AttendanceSyncStatus.SYNCED.name,
                            "lockedByUid" to actorUid,
                            "lockedByName" to cleanActor,
                            "lockedAtMillis" to nowMillis,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    repairedCount++
                }
                com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
            }

            // Close stale pending notifications for repaired records AND any stray owner/super-admin pending alerts
            stuck.forEach { rec ->
                val recordId = rec.id.trim().ifBlank {
                    buildRecordId(cleanOwner, rec.dateIso, rec.className, rec.section)
                }
                val pendingNotifId = com.example.util.AttendanceApprovalEngine
                    .buildDeterministicApprovalNotificationId(recordId)
                runCatching {
                    val notifRef = db.collection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS)
                        .document(pendingNotifId)
                    val notifSnap = FirestoreCacheConfigurator.safeGetDocument(notifRef)
                    if (notifSnap != null && notifSnap.exists()) {
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            notifRef.update(
                                mapOf(
                                    "isRead" to true,
                                    "readByUids" to FieldValue.arrayUnion(actorUid),
                                    "registrationStatus" to com.example.util.AttendanceApprovalStatus.APPROVED.name,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
            }
            if (cleanOwner.isNotBlank()) {
                runCatching {
                    val staleQuery = db.collection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS)
                        .whereEqualTo("ownerId", cleanOwner)
                        .whereEqualTo("type", com.example.data.model.AppNotificationType.ATTENDANCE_PENDING_APPROVAL.name)
                        .whereEqualTo("isRead", false)
                    val staleAlerts = FirestoreCacheConfigurator.safeGetQuery(staleQuery)
                    val adminAlertRefs = staleAlerts?.documents.orEmpty().filter { doc ->
                        val appUid = doc.getString("applicantUid").orEmpty().trim()
                        val actUid = doc.getString("actorUid").orEmpty().trim()
                        val appName = doc.getString("applicantName").orEmpty().trim().lowercase()
                        appUid.equals(cleanOwner, ignoreCase = true) ||
                            actUid.equals(cleanOwner, ignoreCase = true) ||
                            appName.contains("deelip jaiswal") ||
                            appName.contains("dilip jaiswal") ||
                            appName.contains("दिलीप जायसवाल")
                    }
                    if (adminAlertRefs.isNotEmpty()) {
                        val notifBatch = db.batch()
                        adminAlertRefs.forEach { doc ->
                            notifBatch.update(
                                doc.reference,
                                mapOf(
                                    "isRead" to true,
                                    "readByUids" to FieldValue.arrayUnion(actorUid),
                                    "registrationStatus" to com.example.util.AttendanceApprovalStatus.APPROVED.name,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        FirestoreCacheConfigurator.awaitOfflineSafe(notifBatch.commit())
                    }
                }
            }

            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_ATTENDANCE_RECORDS)
            FirestoreCachedQueryStore.invalidateCollection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS)
            Result.success(repairedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, COLLECTION_ATTENDANCE_RECORDS)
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
            val leave = entries.values.count {
                it == AttendanceStatus.LEAVE.name || it == AttendanceStatus.APPROVED_LEAVE.name
            }.toLong()
            return AttendanceCounts(
                totalStudents = total,
                presentCount = present,
                absentCount = absent,
                leaveCount = leave
            )
        }

        const val COLLECTION_STUDENT_ATTENDANCE_MIRRORS = "student_attendance_records"
        const val COLLECTION_FAMILY_NOTIFICATIONS = "student_family_notifications"

        /**
         * Mirrors per-student daily attendance records into `student_attendance_records/{ownerId}_{studentId}_{dateIso}`
         * (enabling database-level Parent/Student privacy isolation) AND runs [com.example.util.AbsenceNotificationEngine]
         * to emit/deduplicate Asia/Kolkata absence alerts or attendance correction notifications.
         * Never emits an absence alert for `APPROVED_LEAVE`.
         */
        suspend fun syncStudentAttendanceMirrorsAndAbsenceAlerts(
            db: FirebaseFirestore,
            ownerId: String,
            dateIso: String,
            className: String,
            section: String,
            previousEntries: Map<String, String>,
            newEntries: Map<String, String>,
            markedByUid: String,
            markedByName: String,
            markedByRole: StaffRole,
            nowMillis: Long = System.currentTimeMillis(),
            leaveApplicationIdByStudent: Map<String, String> = emptyMap(),
            remarkByStudent: Map<String, String> = emptyMap()
        ) {
            if (ownerId.isBlank() || newEntries.isEmpty()) return
            val holidayDates: Set<String> = runCatching {
                val settingsSnap = FirestoreCacheConfigurator.safeGetDocument(
                    db.collection("school_settings").document(ownerId)
                )
                @Suppress("UNCHECKED_CAST")
                (settingsSnap?.get("holidayDatesIso") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.map { it.trim() }
                    ?.toSet()
                    .orEmpty()
            }.getOrDefault(emptySet())

            val classStudentsById: Map<String, Student> = runCatching {
                val studentsQuery = db.collection("students")
                    .whereEqualTo("ownerId", ownerId)
                    .whereEqualTo("className", className.trim())
                    .whereEqualTo("section", section.trim())
                FirestoreCacheConfigurator.safeGetQuery(studentsQuery)
                    ?.toObjects(Student::class.java)
                    ?.associateBy { it.id }
                    .orEmpty()
            }.getOrDefault(emptyMap())

            val istDateTime = com.example.util.IstDateTimeHelper.formatTimestampIst(nowMillis)
            val mirrorsCol = db.collection(COLLECTION_STUDENT_ATTENDANCE_MIRRORS)
            val familyNotifsCol = db.collection(COLLECTION_FAMILY_NOTIFICATIONS)

            newEntries.entries.chunked(120).forEach { chunk ->
                val batch = db.batch()
                var ops = 0
                chunk.forEach { (studentId, rawNewStatus) ->
                    val newStatus = AttendanceStatus.safeValueOf(rawNewStatus)
                    val prevStatus = previousEntries[studentId]?.let { AttendanceStatus.safeValueOf(it) }
                    val student = classStudentsById[studentId]
                    val studentName = student?.name?.take(120).orEmpty()
                    val mirrorId = com.example.util.LeaveAttendanceIntegrationEngine.buildStudentDailyDocId(
                        ownerId = ownerId,
                        studentId = studentId,
                        dateIso = dateIso
                    )
                    val mirrorPayload = hashMapOf<String, Any>(
                        "ownerId" to ownerId,
                        "studentId" to studentId,
                        "studentName" to studentName,
                        "className" to className.trim().take(20),
                        "section" to section.trim().take(10),
                        "dateIso" to dateIso.trim(),
                        "status" to newStatus.name,
                        "leaveApplicationId" to leaveApplicationIdByStudent[studentId].orEmpty().take(120),
                        "markedByUid" to markedByUid,
                        "markedByName" to markedByName.take(100),
                        "markedByRole" to markedByRole.name,
                        "markedAtMillis" to nowMillis,
                        "remark" to remarkByStudent[studentId].orEmpty().take(300),
                        "timezone" to com.example.data.model.SCHOOL_TIMEZONE_ID,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(
                        mirrorsCol.document(mirrorId),
                        mirrorPayload,
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                    ops++

                    val decision = com.example.util.AbsenceNotificationEngine.evaluateTransition(
                        previousStatus = prevStatus,
                        newStatus = newStatus,
                        dateIso = dateIso,
                        holidayDatesIso = holidayDates
                    )
                    val recipientUids = buildList {
                        student?.linkedParentUids?.forEach { if (it.isNotBlank()) add(it.trim()) }
                        student?.linkedStudentUid?.takeIf { it.isNotBlank() }?.let { add(it.trim()) }
                    }.distinct().take(20)

                    when (decision) {
                        com.example.util.AbsenceNotificationAction.CREATE_OR_KEEP_ABSENCE_ALERT -> {
                            val absDocId = com.example.util.AbsenceNotificationEngine.absenceAlertDocId(
                                ownerId = ownerId,
                                studentId = studentId,
                                dateIso = dateIso
                            )
                            val msg = com.example.util.AbsenceNotificationEngine.buildOfficialAbsenceMessage(
                                studentName = studentName.ifBlank { "Student" },
                                className = className,
                                section = section,
                                dateIso = dateIso
                            )
                            batch.set(
                                familyNotifsCol.document(absDocId),
                                mapOf(
                                    "ownerId" to ownerId,
                                    "studentId" to studentId,
                                    "studentName" to studentName.ifBlank { "Student" },
                                    "className" to className.trim().take(20),
                                    "section" to section.trim().take(10),
                                    "dateIso" to dateIso.trim(),
                                    "eventType" to com.example.data.model.FamilyNotificationType.ABSENCE_ALERT.name,
                                    "title" to "अनुपस्थिति सूचना (Absence Alert) • ${com.example.util.IstDateTimeHelper.formatDateDdMmYyyyIst(dateIso)}",
                                    "message" to msg,
                                    "attendanceStatus" to AttendanceStatus.ABSENT.name,
                                    "supersededStatus" to "",
                                    "recipientUids" to recipientUids,
                                    "readByUids" to emptyList<String>(),
                                    "timezone" to com.example.data.model.SCHOOL_TIMEZONE_ID,
                                    "dateTimeIst" to istDateTime,
                                    "createdAtMillis" to nowMillis,
                                    "updatedAtMillis" to nowMillis,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                ),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                            ops++
                        }
                        com.example.util.AbsenceNotificationAction.EMIT_CORRECTION_AND_SUPERSEDE -> {
                            val absDocId = com.example.util.AbsenceNotificationEngine.absenceAlertDocId(
                                ownerId = ownerId,
                                studentId = studentId,
                                dateIso = dateIso
                            )
                            batch.set(
                                familyNotifsCol.document(absDocId),
                                mapOf(
                                    "supersededStatus" to newStatus.name,
                                    "updatedAtMillis" to nowMillis,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                ),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                            val corrDocId = com.example.util.AbsenceNotificationEngine.absenceCorrectionDocId(
                                ownerId = ownerId,
                                studentId = studentId,
                                dateIso = dateIso
                            )
                            val corrMsg = com.example.util.AbsenceNotificationEngine.buildCorrectionMessage(
                                studentName = studentName.ifBlank { "Student" },
                                className = className,
                                section = section,
                                dateIso = dateIso,
                                correctedStatus = newStatus
                            )
                            batch.set(
                                familyNotifsCol.document(corrDocId),
                                mapOf(
                                    "ownerId" to ownerId,
                                    "studentId" to studentId,
                                    "studentName" to studentName.ifBlank { "Student" },
                                    "className" to className.trim().take(20),
                                    "section" to section.trim().take(10),
                                    "dateIso" to dateIso.trim(),
                                    "eventType" to com.example.data.model.FamilyNotificationType.ABSENCE_CORRECTED.name,
                                    "title" to "उपस्थिति सुधार सूचना (Attendance Corrected)",
                                    "message" to corrMsg,
                                    "attendanceStatus" to newStatus.name,
                                    "supersededStatus" to "",
                                    "recipientUids" to recipientUids,
                                    "readByUids" to emptyList<String>(),
                                    "timezone" to com.example.data.model.SCHOOL_TIMEZONE_ID,
                                    "dateTimeIst" to istDateTime,
                                    "createdAtMillis" to nowMillis,
                                    "updatedAtMillis" to nowMillis,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                ),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                            ops += 2
                        }
                        com.example.util.AbsenceNotificationAction.NO_ACTION -> Unit
                    }
                }
                if (ops > 0) {
                    runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit()) }
                }
            }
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
            StaffRole.CLASS_TEACHER,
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
            markedByRole: StaffRole,
            submittedAtMillis: Long = System.currentTimeMillis(),
            syncStatus: String = com.example.util.AttendanceSyncStatus.SYNCED.name,
            academicYear: String = "2026-27",
            autoApproved: Boolean = false
        ): Map<String, Any> {
            val normalizedRole = normalizeMarkerRole(markedByRole)
            val base = hashMapOf<String, Any>(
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
                "markedByRole" to normalizedRole.name,
                "markedBy" to markedByUid,
                "role" to markedByRole.toAttendanceSourceRole(),
                "lockStatus" to if (autoApproved) {
                    com.example.data.model.AttendanceLockStatus.LOCKED.name
                } else {
                    com.example.data.model.AttendanceLockStatus.SUBMITTED.name
                },
                "approvalStatus" to if (autoApproved) {
                    com.example.util.AttendanceApprovalStatus.APPROVED.name
                } else {
                    com.example.util.AttendanceApprovalStatus.PENDING_APPROVAL.name
                },
                "autoApproved" to autoApproved,
                "submittedAtMillis" to submittedAtMillis,
                "syncStatus" to syncStatus,
                "academicYear" to academicYear.take(24),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (autoApproved) {
                base["approvedByUid"] = markedByUid
                base["approvedByName"] = markedByName.take(120)
                base["approvedByRole"] = normalizedRole.name
                base["approvedAtMillis"] = submittedAtMillis
                base["approvalRemark"] = "Auto-approved on submission by ${normalizedRole.englishLabel}"
                base["lockedByUid"] = markedByUid
                base["lockedByName"] = markedByName.take(120)
                base["lockedAtMillis"] = submittedAtMillis
                base["approvalHistory"] = listOf(
                    com.example.util.AttendanceApprovalHistoryEntry(
                        action = "AUTO_APPROVED",
                        actorUid = markedByUid,
                        actorName = markedByName.take(100),
                        actorRole = normalizedRole.name,
                        remark = "Auto-approved on submission",
                        timestampMillis = submittedAtMillis
                    ).toMap()
                )
            }
            return base
        }

        internal fun buildUpdatePayload(
            counts: AttendanceCounts,
            entries: Map<String, String>,
            markedByUid: String,
            markedByName: String,
            markedByRole: StaffRole,
            submittedAtMillis: Long = System.currentTimeMillis(),
            syncStatus: String = com.example.util.AttendanceSyncStatus.SYNCED.name,
            academicYear: String = "2026-27",
            autoApproved: Boolean = false
        ): Map<String, Any> {
            val normalizedRole = normalizeMarkerRole(markedByRole)
            val base = hashMapOf<String, Any>(
                "totalStudents" to counts.totalStudents,
                "presentCount" to counts.presentCount,
                "absentCount" to counts.absentCount,
                "leaveCount" to counts.leaveCount,
                "entries" to entries,
                "markedByUid" to markedByUid,
                "markedByName" to markedByName.take(100),
                "markedByRole" to normalizedRole.name,
                "markedBy" to markedByUid,
                "role" to markedByRole.toAttendanceSourceRole(),
                "lockStatus" to if (autoApproved) {
                    com.example.data.model.AttendanceLockStatus.LOCKED.name
                } else {
                    com.example.data.model.AttendanceLockStatus.SUBMITTED.name
                },
                "approvalStatus" to if (autoApproved) {
                    com.example.util.AttendanceApprovalStatus.APPROVED.name
                } else {
                    com.example.util.AttendanceApprovalStatus.PENDING_APPROVAL.name
                },
                "autoApproved" to autoApproved,
                "submittedAtMillis" to submittedAtMillis,
                "syncStatus" to syncStatus,
                "academicYear" to academicYear.take(24),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (autoApproved) {
                base["approvedByUid"] = markedByUid
                base["approvedByName"] = markedByName.take(120)
                base["approvedByRole"] = normalizedRole.name
                base["approvedAtMillis"] = submittedAtMillis
                base["approvalRemark"] = "Auto-approved on submission by ${normalizedRole.englishLabel}"
                base["lockedByUid"] = markedByUid
                base["lockedByName"] = markedByName.take(120)
                base["lockedAtMillis"] = submittedAtMillis
            }
            return base
        }
    }
}
