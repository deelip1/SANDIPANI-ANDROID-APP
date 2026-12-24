package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator.BatchWriteOp
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.FirestorePageResult
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AccountStatus
import com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL
import com.example.data.model.StaffCategory
import com.example.data.model.StaffEmploymentType
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.util.Locale

data class BulkStaffRecordImportResult(
    val importedCount: Int,
    val skippedDuplicatesCount: Int,
    val failedRows: List<String> = emptyList()
)

data class StaffDeduplicationResult(
    val totalBefore: Int,
    val uniqueRemaining: Int,
    val removedDuplicatesCount: Int
)

/**
 * Pure deterministic deduplication & canonical key utilities for `/staff_records`.
 * Prevents the same teacher/staff member from appearing multiple times in Firestore, Room, or UI.
 */
object StaffRecordDeduplicator {

    /**
     * Normalized uniqueness key for a teacher/staff member:
     * 1. Uppercase alphanumeric Employee Code (primary business key, e.g., `TR53149861`).
     * 2. Normalized email address if employee code is missing.
     * 3. Fallback to document ID / normalized name+mobile.
     */
    fun uniqueKey(record: StaffRecord): String {
        val code = normalizeEmployeeCode(record.employeeCode)
        if (code.length >= 2) return "CODE:$code"
        val email = record.email.trim().lowercase(Locale.ROOT)
        if (email.contains("@")) return "EMAIL:$email"
        val mobile = record.mobileNumber.filter { it.isDigit() }.takeLast(10)
        val name = record.fullName.trim().lowercase(Locale.ROOT)
        if (name.isNotBlank() && mobile.length == 10) return "NM:$name:$mobile"
        return "ID:${record.id.ifBlank { name }}"
    }

    fun normalizeEmployeeCode(raw: String): String =
        raw.trim()
            .uppercase(Locale.ROOT)
            .replace(Regex("[^A-Z0-9_\\-]"), "")
            .take(40)

    /**
     * Generates a deterministic, Firestore-rules-compliant document ID (`[a-zA-Z0-9_-]{1,128}`)
     * for a teacher/staff member scoped to `(ownerId, employeeCode)` so repeated or concurrent
     * imports write to the exact same canonical document instead of spawning duplicates.
     */
    fun canonicalDocId(ownerId: String, employeeCode: String): String {
        val cleanOwner = ownerId.trim()
        val ownerHash = shortSha256Hex(cleanOwner).take(12)
        val cleanCode = normalizeEmployeeCode(employeeCode)
            .replace("-", "_")
            .take(48)
            .ifBlank { shortSha256Hex("${cleanOwner}_${System.nanoTime()}").take(12) }
        return "stf_${ownerHash}_${cleanCode}".take(120)
    }

    /**
     * Deduplicates a list of [StaffRecord]s, keeping the single highest-quality canonical
     * record per unique teacher (preferring canonical doc ID, class-teacher/subject edits,
     * richer metadata, and latest update timestamp).
     */
    fun deduplicate(records: List<StaffRecord>): List<StaffRecord> {
        if (records.size <= 1) return records
        val grouped = records.groupBy { uniqueKey(it) }
        return grouped.values.map { group ->
            pickCanonicalRecord(group)
        }.sortedWith(
            compareBy<StaffRecord> { it.staffCategoryEnum.ordinal }
                .thenBy { it.fullName.lowercase(Locale.ROOT) }
        )
    }

    /**
     * Returns all duplicate Firestore document IDs that should be removed while keeping
     * the single best canonical document per unique teacher.
     */
    fun findDuplicateDocIds(records: List<StaffRecord>): List<String> {
        if (records.size <= 1) return emptyList()
        val duplicates = mutableListOf<String>()
        records.groupBy { uniqueKey(it) }.values.forEach { group ->
            if (group.size > 1) {
                val winner = pickCanonicalRecord(group)
                group.forEach { candidate ->
                    if (candidate.id.isNotBlank() && candidate.id != winner.id) {
                        duplicates.add(candidate.id)
                    }
                }
            }
        }
        return duplicates.distinct()
    }

    private fun pickCanonicalRecord(group: List<StaffRecord>): StaffRecord {
        if (group.size == 1) return group.first()
        return group.maxWith(
            compareBy<StaffRecord> { rec ->
                // Prefer deterministic canonical ID if present
                val expected = if (rec.ownerId.isNotBlank() && rec.employeeCode.isNotBlank()) {
                    canonicalDocId(rec.ownerId, rec.employeeCode)
                } else ""
                if (expected.isNotBlank() && rec.id == expected) 1 else 0
            }
                .thenBy { rec -> completenessScore(rec) }
                .thenBy { rec -> rec.updatedAt?.toDate()?.time ?: 0L }
                .thenBy { rec -> -(rec.createdAt?.toDate()?.time ?: Long.MAX_VALUE) }
                .thenBy { rec -> rec.id }
        )
    }

    private fun completenessScore(rec: StaffRecord): Int {
        var score = 0
        if (rec.isClassTeacher) score += 4
        if (rec.assignedClass.isNotBlank()) score += 3
        if (rec.assignedSection.isNotBlank()) score += 2
        if (rec.assignedSubjects.isNotEmpty()) score += 2
        if (rec.busRouteNo.isNotBlank()) score += 2
        if (rec.email.isNotBlank()) score += 2
        if (rec.mobileNumber.isNotBlank()) score += 2
        if (rec.qualification.isNotBlank()) score += 1
        if (rec.department.isNotBlank()) score += 1
        if (rec.teacherPortalCode.isNotBlank()) score += 1
        if (rec.remarks.isNotBlank()) score += 1
        return score
    }

    private fun shortSha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Firestore repository for the `/staff_records/{staffId}` Staff & Teacher Master Directory.
 * Enforces exact 34-field Code-to-Rules parity with `isValidStaffRecord(data)` in `firestore.rules`,
 * named database initialization (`R.string.firestore_database_id`), deterministic canonical IDs,
 * automatic duplicate prevention & cleanup, and fail-fast authentication checks.
 */
class StaffManagementRepository(
    context: Context,
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    )
) {
    private val staffCol get() = db.collection(COLLECTION_STAFF_RECORDS)
    private val staffMediaCol get() = db.collection(COLLECTION_STAFF_MEDIA)

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("उपयोगकर्ता साइन-इन नहीं है। कृपया पहले लॉगिन करें।")

    /**
     * Observes raw `/staff_records` snapshot and emits both the deduplicated unique list
     * and the count of duplicate documents present in Firestore (for Principal auto-cleanup).
     */
    fun observeStaffRecordsWithDuplicateCount(ownerId: String): Flow<Pair<List<StaffRecord>, Int>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList<StaffRecord>() to 0)
            return@flow
        }
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "staff_records:$cleanOwner",
                collectionGroup = COLLECTION_STAFF_RECORDS,
                queryProvider = {
                    staffCol
                        .whereEqualTo("ownerId", cleanOwner)
                        .orderBy("fullName", Query.Direction.ASCENDING)
                },
                mapper = { snapshot ->
                    val raw = snapshot.toObjects(
                        StaffRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val unique = StaffRecordDeduplicator.deduplicate(raw)
                    val dupCount = (raw.size - unique.size).coerceAtLeast(0)
                    listOf(unique to dupCount)
                },
                onError = { error ->
                    handleFirestoreError(error, OperationType.LIST, COLLECTION_STAFF_RECORDS)
                }
            ).map { pairs -> pairs.firstOrNull() ?: (emptyList<StaffRecord>() to 0) }
        )
    }

    fun observeStaffRecords(ownerId: String): Flow<List<StaffRecord>> =
        observeStaffRecordsWithDuplicateCount(ownerId).map { it.first }

    suspend fun loadStaffRecordsPage(
        ownerId: String,
        pageSize: Int = 40,
        startAfterCursor: DocumentSnapshot? = null
    ): Result<FirestorePageResult<StaffRecord>> = runCatching {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return@runCatching FirestorePageResult(emptyList())
        FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "staff_records_$cleanOwner",
            collectionGroup = COLLECTION_STAFF_RECORDS,
            pageSize = pageSize,
            cursor = startAfterCursor,
            queryProvider = {
                staffCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("fullName", Query.Direction.ASCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    doc.toObject(
                        StaffRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            },
            onError = { error ->
                handleFirestoreError(error, OperationType.LIST, COLLECTION_STAFF_RECORDS)
            }
        )
    }

    /**
     * Fetches the full-resolution staff photo from split `/staff_media/{staffId}` on demand,
     * falling back to inline `photoBase64` on `/staff_records/{staffId}` for legacy records.
     */
    suspend fun getStaffFullMedia(staffRecordId: String): Result<String> = runCatching {
        val cleanId = staffRecordId.trim()
        if (cleanId.isBlank()) return@runCatching ""
        val mediaSnap = FirestoreCacheConfigurator.safeGetDocument(staffMediaCol.document(cleanId))
        val mediaPhoto = mediaSnap?.getString("photoBase64").orEmpty().trim()
        if (mediaPhoto.isNotBlank()) return@runCatching mediaPhoto

        val staffSnap = FirestoreCacheConfigurator.safeGetDocument(staffCol.document(cleanId))
        staffSnap?.getString("photoBase64").orEmpty().trim()
    }

    /**
     * Fetches the live `/staff_records` documents for [ownerId] directly from Firestore.
     * Used before imports and deduplication so we never rely on an unloaded Compose state list.
     */
    suspend fun fetchLiveStaffRecords(ownerId: String): List<StaffRecord> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return emptyList()
        val snapshot = FirestoreCacheConfigurator.safeGetQuery(
            staffCol
                .whereEqualTo("ownerId", cleanOwner)
                .orderBy("fullName", Query.Direction.ASCENDING)
        )
        return snapshot?.toObjects(
            StaffRecord::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ).orEmpty()
    }

    /**
     * Looks up an imported staff record by normalized verified email address.
     * Used during sign-in so imported teachers are recognized immediately and never
     * routed to a fresh self-registration form.
     */
    suspend fun findStaffRecordByVerifiedEmail(emailRaw: String): StaffRecord? {
        val normalizedEmail = emailRaw.trim().lowercase(Locale.ROOT)
        if (normalizedEmail.isBlank() || !normalizedEmail.contains("@")) return null
        return try {
            val snap = FirestoreCacheConfigurator.safeGetQuery(
                staffCol
                    .whereEqualTo("email", normalizedEmail)
                    .limit(1)
            )
            snap?.toObjects(
                StaffRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.firstOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION_STAFF_RECORDS)
            null
        }
    }

    /**
     * Synchronizes active imported staff emails into `school_settings.authorizedEmails` &
     * `roleByEmail` without downgrading existing Principal/Admin accounts.
     */
    suspend fun syncStaffEmailsToSchoolSettings(
        ownerId: String,
        staffRecords: List<StaffRecord>
    ) {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank() || staffRecords.isEmpty()) return
        runCatching {
            val settingsRef = db.collection("school_settings").document(cleanOwner)
            val snap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
            if (snap == null || !snap.exists()) return
            @Suppress("UNCHECKED_CAST")
            val existingEmails = (snap.get("authorizedEmails") as? List<String>).orEmpty()
                .map { it.trim().lowercase(Locale.ROOT) }
                .filter { it.isNotBlank() }
                .toMutableSet()
            @Suppress("UNCHECKED_CAST")
            val existingRoleMap = (snap.get("roleByEmail") as? Map<String, String>).orEmpty()
                .entries
                .filter { it.key.isNotBlank() }
                .associate { it.key.trim().lowercase(Locale.ROOT) to it.value }
                .toMutableMap()

            val protectedRoles = setOf(
                StaffRole.PRINCIPAL.name,
                StaffRole.SUPER_ADMIN.name,
                StaffRole.ADMIN.name,
                StaffRole.VICE_PRINCIPAL.name
            )
            var changed = false
            staffRecords.forEach { rec ->
                val email = rec.email.trim().lowercase(Locale.ROOT)
                if (email.isBlank() || !email.contains("@")) return@forEach
                val isServiceActive = rec.statusEnum == StaffServiceStatus.ACTIVE ||
                    rec.statusEnum == StaffServiceStatus.ON_LEAVE
                val currentRole = existingRoleMap[email]
                val isProtected = email.equals("jaiswaldilip8@gmail.com", ignoreCase = true) ||
                    currentRole in protectedRoles
                if (isServiceActive) {
                    if (existingEmails.add(email)) changed = true
                    if (!isProtected && currentRole != rec.staffRoleEnum.name) {
                        existingRoleMap[email] = rec.staffRoleEnum.name
                        changed = true
                    }
                } else if (!isProtected) {
                    if (existingEmails.remove(email)) changed = true
                    if (existingRoleMap.remove(email) != null) changed = true
                }
            }
            if (changed) {
                val cappedMap = existingRoleMap.entries.take(300).associate { it.key to it.value }
                val cappedEmails = (existingEmails + cappedMap.keys).distinct().take(300)
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    settingsRef.update(
                        mapOf(
                            "authorizedEmails" to cappedEmails,
                            "roleByEmail" to cappedMap,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }
    }

    /**
     * Propagates an Admin/Principal role edit on a [StaffRecord] immediately across
     * `school_settings` (`roleByEmail` & `roleByUid`), `staff_profiles/{uid}`, `/users/{uid}`,
     * `teacher_registrations/{uid}`, and `registered_users` so the user's live session reflects
     * the new role & access immediately without restart or re-login.
     */
    private suspend fun syncSingleStaffRoleAcrossWorkspace(
        ownerId: String,
        record: StaffRecord,
        actorUid: String
    ) {
        val email = record.email.trim().lowercase(Locale.ROOT)
        if (email.isBlank() || !email.contains("@")) return
        if (email.equals(BOOTSTRAP_PRINCIPAL_EMAIL, ignoreCase = true)) return

        val newRole = record.staffRoleEnum
        val isServiceActive = record.statusEnum == StaffServiceStatus.ACTIVE ||
            record.statusEnum == StaffServiceStatus.ON_LEAVE
        val newAccountStatus = if (isServiceActive) AccountStatus.APPROVED.name else AccountStatus.INACTIVE.name

        runCatching {
            val matchedProfiles = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("staff_profiles")
                    .whereEqualTo("ownerId", ownerId)
                    .whereEqualTo("email", email)
            )

            val targetUids = matchedProfiles?.documents.orEmpty().map { it.id }.filter { it.isNotBlank() && it != ownerId }

            // 1. Update school_settings roleByEmail & roleByUid immediately
            val settingsRef = db.collection("school_settings").document(ownerId)
            val settingsSnap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
            if (settingsSnap != null && settingsSnap.exists()) {
                @Suppress("UNCHECKED_CAST")
                val roleByEmail = (settingsSnap.get("roleByEmail") as? Map<String, String>).orEmpty().toMutableMap()
                @Suppress("UNCHECKED_CAST")
                val roleByUid = (settingsSnap.get("roleByUid") as? Map<String, String>).orEmpty().toMutableMap()
                @Suppress("UNCHECKED_CAST")
                val authorizedEmails = (settingsSnap.get("authorizedEmails") as? List<String>).orEmpty()
                    .map { it.trim().lowercase(Locale.ROOT) }.toMutableSet()

                if (isServiceActive) {
                    roleByEmail[email] = newRole.name
                    authorizedEmails.add(email)
                    targetUids.forEach { uid -> roleByUid[uid] = newRole.name }
                } else {
                    roleByEmail.remove(email)
                    authorizedEmails.remove(email)
                    targetUids.forEach { uid -> roleByUid.remove(uid) }
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    settingsRef.update(
                        mapOf(
                            "roleByEmail" to roleByEmail,
                            "roleByUid" to roleByUid,
                            "authorizedEmails" to authorizedEmails.toList().take(300),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            // 2. Batch updates across matched staff_profiles/{uid}, /users/{uid}, teacher_registrations/{uid}, and registered_users
            val batchOps = mutableListOf<BatchWriteOp>()
            targetUids.forEach { targetUid ->
                batchOps += BatchWriteOp.Update(
                    db.collection("staff_profiles").document(targetUid),
                    mapOf(
                        "role" to newRole.name,
                        "designation" to record.designation.trim().ifBlank { newRole.hindiLabel }.take(80),
                        "accountStatus" to newAccountStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val userRef = db.collection(com.example.auth.FirebaseAuthRoleService.COLLECTION_USERS).document(targetUid)
                val userSnap = FirestoreCacheConfigurator.safeGetDocument(userRef)
                if (userSnap != null && userSnap.exists()) {
                    val isCt = userSnap.getBoolean("isClassTeacher") == true || newRole == StaffRole.CLASS_TEACHER
                    val canMarkClass = isServiceActive && (newRole.isAdminOrPrincipal || newRole == StaffRole.CLASS_TEACHER || (newRole == StaffRole.TEACHER && isCt))
                    batchOps += BatchWriteOp.Update(
                        userRef,
                        mapOf(
                            "role" to newRole.name,
                            "accountStatus" to newAccountStatus,
                            "canMarkClassAttendance" to canMarkClass,
                            "canMarkBusAttendance" to (isServiceActive && (newRole.isAdminOrPrincipal || newRole.isTransportCrew)),
                            "updatedByUid" to actorUid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                val regRef = db.collection(TeacherApprovalRepository.COLLECTION_TEACHER_REGISTRATIONS).document(targetUid)
                if (FirestoreCacheConfigurator.safeGetDocument(regRef)?.exists() == true) {
                    batchOps += BatchWriteOp.Update(
                        regRef,
                        mapOf(
                            "role" to newRole.name,
                            "accountStatus" to newAccountStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // 3. Update matching registered_users by email in the same batch
            val regUsers = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("registered_users")
                    .whereEqualTo("ownerId", ownerId)
                    .whereEqualTo("email", email)
            )
            regUsers?.documents?.forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "role" to newRole.name,
                        "designation" to record.designation.trim().ifBlank { newRole.hindiLabel }.take(80),
                        "active" to isServiceActive,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (batchOps.isNotEmpty()) {
                FirestoreCacheConfigurator.commitBatchedWrites(db, batchOps)
            }
        }
    }

    /**
     * Scans `/staff_records` for [ownerId] in Firestore and deletes any duplicate documents
     * (keeping the single richest canonical entry per unique Employee Code / Email).
     * Requires Principal/Admin permission per `firestore.rules`.
     */
    suspend fun deduplicateStaffRecordsInFirestore(ownerId: String): Result<StaffDeduplicationResult> =
        runCatching {
            requireUserId()
            val cleanOwner = ownerId.trim()
            require(cleanOwner.isNotBlank()) { "विद्यालय डेटाबेस अभी तैयार नहीं है।" }

            val raw = fetchLiveStaffRecords(cleanOwner)
            val duplicateDocIds = StaffRecordDeduplicator.findDuplicateDocIds(raw)
            if (duplicateDocIds.isEmpty()) {
                return@runCatching StaffDeduplicationResult(
                    totalBefore = raw.size,
                    uniqueRemaining = raw.size,
                    removedDuplicatesCount = 0
                )
            }

            var deleted = 0
            for (chunk in duplicateDocIds.chunked(BATCH_CHUNK_SIZE)) {
                try {
                    val batch = db.batch()
                    chunk.forEach { dupId ->
                        batch.delete(staffCol.document(dupId))
                    }
                    FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
                    deleted += chunk.size
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.DELETE, "$COLLECTION_STAFF_RECORDS/dedup_batch")
                    throw e
                }
            }

            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STAFF_RECORDS)
            StaffDeduplicationResult(
                totalBefore = raw.size,
                uniqueRemaining = (raw.size - deleted).coerceAtLeast(0),
                removedDuplicatesCount = deleted
            )
        }

    suspend fun saveStaffRecord(
        ownerId: String,
        record: StaffRecord,
        actorName: String
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "विद्यालय डेटाबेस अभी तैयार नहीं है।" }
        require(record.fullName.trim().isNotBlank()) { "शिक्षक / स्टाफ का नाम अनिवार्य है।" }
        val normalizedCode = StaffRecordDeduplicator.normalizeEmployeeCode(record.employeeCode)
        require(normalizedCode.length >= 2) { "कम से कम 2 अक्षर का एम्प्लॉयी कोड दर्ज करें।" }
        require(record.designation.trim().isNotBlank()) { "पदनाम (Designation) अनिवार्य है।" }

        val isEdit = record.id.isNotBlank() && !record.id.startsWith("offline_tch_")

        // Guard against duplicate Employee Code / Email in live Firestore before creating or editing
        val liveRecords = runCatching { fetchLiveStaffRecords(cleanOwner) }.getOrDefault(emptyList())
        val normalizedEmail = record.email.trim().lowercase(Locale.ROOT)
        val conflictingCode = liveRecords.firstOrNull { existing ->
            existing.id != record.id &&
                StaffRecordDeduplicator.normalizeEmployeeCode(existing.employeeCode) == normalizedCode
        }
        require(conflictingCode == null) {
            "एम्प्लॉयी कोड '$normalizedCode' पहले से '${conflictingCode?.fullName}' के नाम से पंजीकृत है। डुप्लिकेट एंट्री अनुमत नहीं है।"
        }
        if (normalizedEmail.isNotBlank()) {
            val conflictingEmail = liveRecords.firstOrNull { existing ->
                existing.id != record.id &&
                    existing.email.trim().lowercase(Locale.ROOT) == normalizedEmail
            }
            require(conflictingEmail == null) {
                "ईमेल '$normalizedEmail' पहले से '${conflictingEmail?.fullName}' के रिकॉर्ड में दर्ज है।"
            }
        }

        val docId = if (isEdit) {
            record.id
        } else {
            StaffRecordDeduplicator.canonicalDocId(cleanOwner, normalizedCode)
        }
        val docRef = staffCol.document(docId)
        val mutablePayload = buildMutablePayload(
            ownerId = cleanOwner,
            record = record.copy(employeeCode = normalizedCode),
            uid = uid,
            actorName = actorName
        )

        try {
            val existingSnap = if (!isEdit) FirestoreCacheConfigurator.safeGetDocument(docRef) else null
            val isUpdatingExisting = isEdit || (existingSnap != null && existingSnap.exists())
            val batchOps = mutableListOf<BatchWriteOp>()
            val cleanPhoto = record.photoBase64.trim().take(340000)
            val cleanThumb = record.photoThumbnailBase64.trim().take(65000)
            if (isUpdatingExisting) {
                // Preserve existing createdAt and ownerId per firestore.rules
                mutablePayload.remove("ownerId")
                batchOps += BatchWriteOp.Update(docRef, mutablePayload)
            } else {
                mutablePayload["createdAt"] = FieldValue.serverTimestamp()
                batchOps += BatchWriteOp.Set(docRef, mutablePayload)
            }
            if (cleanThumb.isNotBlank() && cleanPhoto.isNotBlank()) {
                val mediaRef = staffMediaCol.document(docId)
                val existingMedia = FirestoreCacheConfigurator.safeGetDocument(mediaRef)
                if (existingMedia != null && existingMedia.exists()) {
                    batchOps += BatchWriteOp.Update(
                        mediaRef,
                        mapOf(
                            "email" to record.email.trim().lowercase(Locale.ROOT).take(150),
                            "photoBase64" to cleanPhoto,
                            "updatedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batchOps += BatchWriteOp.Set(
                        mediaRef,
                        mapOf(
                            "ownerId" to cleanOwner,
                            "staffId" to docId,
                            "email" to record.email.trim().lowercase(Locale.ROOT).take(150),
                            "photoBase64" to cleanPhoto,
                            "updatedByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            FirestoreCacheConfigurator.commitBatchedWrites(db, batchOps)
            // Keep school_settings authorizedEmails / roleByEmail synced for seamless imported teacher sign-in
            syncStaffEmailsToSchoolSettings(cleanOwner, listOf(record.copy(employeeCode = normalizedCode)))
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STAFF_RECORDS)
            docId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isEdit) OperationType.UPDATE else OperationType.CREATE,
                "$COLLECTION_STAFF_RECORDS/$docId"
            )
            throw e
        }
    }

    suspend fun deleteStaffRecord(staffId: String): Result<Unit> = runCatching {
        requireUserId()
        require(staffId.isNotBlank()) { "अमान्य स्टाफ रिकॉर्ड आईडी।" }
        try {
            val batchOps = mutableListOf<BatchWriteOp>(
                BatchWriteOp.Delete(staffCol.document(staffId))
            )
            val mediaRef = staffMediaCol.document(staffId)
            if (FirestoreCacheConfigurator.safeGetDocument(mediaRef)?.exists() == true) {
                batchOps += BatchWriteOp.Delete(mediaRef)
            }
            FirestoreCacheConfigurator.commitBatchedWrites(db, batchOps)
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STAFF_RECORDS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$COLLECTION_STAFF_RECORDS/$staffId")
            throw e
        }
    }

    /**
     * Allows Super Admin / Admin to update or clear any staff/teacher profile photo from the
     * Staff Directory and immediately mirror thumbnail/full media across `staff_records`,
     * `staff_media/{staffId}`, and matching `staff_profiles` docs.
     */
    suspend fun updateStaffPhoto(
        ownerId: String,
        staffRecordId: String,
        staffEmail: String,
        photoBase64: String,
        thumbnailBase64: String,
        actorName: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        val cleanId = staffRecordId.trim()
        require(cleanOwner.isNotBlank() && cleanId.isNotBlank()) { "अमान्य स्टाफ रिकॉर्ड।" }
        val cleanPhoto = photoBase64.trim().take(340000)
        val cleanThumb = thumbnailBase64.trim().take(65000)
        val splitToMedia = cleanThumb.isNotBlank() && cleanPhoto.isNotBlank()

        try {
            val batchOps = mutableListOf<BatchWriteOp>()
            val staffRef = staffCol.document(cleanId)
            if (FirestoreCacheConfigurator.safeGetDocument(staffRef)?.exists() == true) {
                batchOps += BatchWriteOp.Update(
                    staffRef,
                    mapOf(
                        "photoBase64" to if (splitToMedia) "" else cleanPhoto,
                        "photoThumbnailBase64" to cleanThumb,
                        "updatedByUid" to uid,
                        "updatedByName" to actorName.trim().take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val mediaRef = staffMediaCol.document(cleanId)
            val existingMedia = FirestoreCacheConfigurator.safeGetDocument(mediaRef)
            val cleanEmail = staffEmail.trim().lowercase(Locale.ROOT)
            if (splitToMedia) {
                if (existingMedia != null && existingMedia.exists()) {
                    batchOps += BatchWriteOp.Update(
                        mediaRef,
                        mapOf(
                            "email" to cleanEmail.take(150),
                            "photoBase64" to cleanPhoto,
                            "updatedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batchOps += BatchWriteOp.Set(
                        mediaRef,
                        mapOf(
                            "ownerId" to cleanOwner,
                            "staffId" to cleanId,
                            "email" to cleanEmail.take(150),
                            "photoBase64" to cleanPhoto,
                            "updatedByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else if (cleanPhoto.isBlank() && existingMedia?.exists() == true) {
                batchOps += BatchWriteOp.Delete(mediaRef)
            }
            if (cleanEmail.isNotBlank()) {
                runCatching {
                    val profiles = FirestoreCacheConfigurator.safeGetQuery(
                        db.collection("staff_profiles")
                            .whereEqualTo("ownerId", cleanOwner)
                            .whereEqualTo("email", cleanEmail)
                            .limit(5)
                    )
                    profiles?.documents?.forEach { doc ->
                        batchOps += BatchWriteOp.Update(
                            doc.reference,
                            mapOf(
                                "photoBase64" to if (cleanThumb.isNotBlank()) cleanThumb else cleanPhoto,
                                "photoThumbnailBase64" to cleanThumb,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            if (batchOps.isNotEmpty()) {
                FirestoreCacheConfigurator.commitBatchedWrites(db, batchOps)
            }
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STAFF_RECORDS)
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_STAFF_RECORDS/$cleanId")
            throw e
        }
    }

    suspend fun bulkImportStaffRecords(
        ownerId: String,
        candidates: List<StaffRecord>,
        existingRecords: List<StaffRecord>,
        actorName: String
    ): Result<BulkStaffRecordImportResult> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "विद्यालय डेटाबेस अभी तैयार नहीं है।" }
        require(candidates.isNotEmpty()) { "इम्पोर्ट करने के लिए कोई स्टाफ रिकॉर्ड चयनित नहीं है।" }

        // Always fetch live Firestore records so an unloaded UI list can NEVER cause duplicates!
        val liveRecords = runCatching { fetchLiveStaffRecords(cleanOwner) }.getOrDefault(emptyList())
        val combinedExisting = liveRecords + existingRecords

        val seenCodes = combinedExisting
            .map { StaffRecordDeduplicator.normalizeEmployeeCode(it.employeeCode) }
            .filter { it.isNotBlank() }
            .toMutableSet()
        val seenEmails = combinedExisting
            .map { it.email.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .toMutableSet()
        val seenMobiles = combinedExisting
            .map { it.mobileNumber.filter { c -> c.isDigit() }.takeLast(10) }
            .filter { it.length == 10 }
            .toMutableSet()
        val existingDocIds = combinedExisting.map { it.id }.filter { it.isNotBlank() }.toMutableSet()

        val toWrite = mutableListOf<Pair<String, StaffRecord>>()
        var skippedDuplicates = 0
        val failedRows = mutableListOf<String>()

        candidates.forEachIndexed { idx, rec ->
            val codeKey = StaffRecordDeduplicator.normalizeEmployeeCode(rec.employeeCode)
            val emailKey = rec.email.trim().lowercase(Locale.ROOT)
            val mobKey = rec.mobileNumber.filter { it.isDigit() }.takeLast(10)
            val nameClean = rec.fullName.trim()

            if (nameClean.isBlank() || codeKey.length < 2) {
                failedRows.add("पंक्ति ${idx + 1}: नाम या एम्प्लॉयी कोड अमान्य है।")
                return@forEachIndexed
            }
            val canonicalId = StaffRecordDeduplicator.canonicalDocId(cleanOwner, codeKey)
            val dupCode = codeKey in seenCodes || canonicalId in existingDocIds
            val dupEmail = emailKey.isNotBlank() && emailKey in seenEmails
            val dupMob = mobKey.length == 10 && mobKey in seenMobiles
            if (dupCode || dupEmail || dupMob) {
                skippedDuplicates++
                return@forEachIndexed
            }

            seenCodes.add(codeKey)
            existingDocIds.add(canonicalId)
            if (emailKey.isNotBlank()) seenEmails.add(emailKey)
            if (mobKey.length == 10) seenMobiles.add(mobKey)
            toWrite.add(canonicalId to rec.copy(employeeCode = codeKey))
        }

        if (toWrite.isEmpty()) {
            return@runCatching BulkStaffRecordImportResult(
                importedCount = 0,
                skippedDuplicatesCount = skippedDuplicates,
                failedRows = failedRows
            )
        }

        var importedCount = 0
        val chunks = toWrite.chunked(BATCH_CHUNK_SIZE)
        for (chunk in chunks) {
            try {
                val batch = db.batch()
                chunk.forEach { (docId, rec) ->
                    val docRef = staffCol.document(docId)
                    val payload = buildMutablePayload(
                        ownerId = cleanOwner,
                        record = rec,
                        uid = uid,
                        actorName = actorName
                    )
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    batch.set(docRef, payload)
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
                importedCount += chunk.size
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_STAFF_RECORDS/bulk_batch")
                throw e
            }
        }

        // Sync all newly imported + existing active staff emails into school_settings
        syncStaffEmailsToSchoolSettings(
            ownerId = cleanOwner,
            staffRecords = (liveRecords + toWrite.map { it.second })
        )
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STAFF_RECORDS)

        BulkStaffRecordImportResult(
            importedCount = importedCount,
            skippedDuplicatesCount = skippedDuplicates,
            failedRows = failedRows
        )
    }

    /**
     * Upserts Transport Staff (Driver / Conductor) into `/staff_records` safely.
     * Matches existing records by employeeCode, 10-digit mobile number, or exact fullName + role
     * to update assigned route/licence/address without creating duplicates.
     * Returns Pair(createdCount, updatedCount).
     */
    suspend fun bulkUpsertTransportStaffRecords(
        ownerId: String,
        candidates: List<StaffRecord>,
        existingRecords: List<StaffRecord>,
        actorName: String
    ): Result<Pair<Int, Int>> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "विद्यालय डेटाबेस अभी तैयार नहीं है।" }
        if (candidates.isEmpty()) return@runCatching (0 to 0)

        val liveRecords = runCatching { fetchLiveStaffRecords(cleanOwner) }.getOrDefault(emptyList())
        val combined = (liveRecords + existingRecords).distinctBy { it.id.ifBlank { it.employeeCode } }

        val byCode = combined
            .filter { it.id.isNotBlank() && it.employeeCode.isNotBlank() }
            .associateBy { StaffRecordDeduplicator.normalizeEmployeeCode(it.employeeCode) }
            .toMutableMap()
        val byMobile = combined
            .filter { it.id.isNotBlank() && it.mobileNumber.filter { c -> c.isDigit() }.length >= 10 }
            .associateBy { it.mobileNumber.filter { c -> c.isDigit() }.takeLast(10) }
            .toMutableMap()
        val byNameRole = combined
            .filter { it.id.isNotBlank() && it.fullName.isNotBlank() }
            .associateBy { "${it.fullName.trim().lowercase(Locale.ROOT)}|${it.role.trim().uppercase(Locale.ROOT)}" }
            .toMutableMap()

        var createdCount = 0
        var updatedCount = 0
        val createdOrUpdated = mutableListOf<StaffRecord>()
        val batchOps = mutableListOf<BatchWriteOp>()

        candidates.forEach { rec ->
            val nameClean = rec.fullName.trim()
            if (nameClean.isBlank()) return@forEach

            val codeKey = StaffRecordDeduplicator.normalizeEmployeeCode(rec.employeeCode)
            val mobKey = rec.mobileNumber.filter { it.isDigit() }.takeLast(10)
            val nameRoleKey = "${nameClean.lowercase(Locale.ROOT)}|${rec.role.trim().uppercase(Locale.ROOT)}"

            val existing = (if (codeKey.length >= 2) byCode[codeKey] else null)
                ?: (if (mobKey.length == 10) byMobile[mobKey] else null)
                ?: byNameRole[nameRoleKey]

            if (existing != null && existing.id.isNotBlank()) {
                val merged = existing.copy(
                    fullName = nameClean,
                    mobileNumber = rec.mobileNumber.ifBlank { existing.mobileNumber },
                    address = rec.address.ifBlank { existing.address },
                    busRouteNo = rec.busRouteNo.ifBlank { existing.busRouteNo },
                    qualification = rec.qualification.ifBlank { existing.qualification },
                    designation = rec.designation.ifBlank { existing.designation },
                    department = rec.department.ifBlank { existing.department.ifBlank { "Transport & Bus Fleet" } },
                    staffCategory = StaffCategory.TRANSPORT.name,
                    role = rec.role.ifBlank { existing.role },
                    status = rec.status.ifBlank { existing.status },
                    remarks = rec.remarks.ifBlank { existing.remarks }
                )
                val payload = buildMutablePayload(cleanOwner, merged, uid, actorName)
                payload.remove("ownerId")
                batchOps += BatchWriteOp.Update(staffCol.document(existing.id), payload)
                updatedCount++
                createdOrUpdated.add(merged)
                byCode[StaffRecordDeduplicator.normalizeEmployeeCode(merged.employeeCode)] = merged
                if (mobKey.length == 10) byMobile[mobKey] = merged
                byNameRole[nameRoleKey] = merged
            } else {
                val safeCode = if (codeKey.length >= 2) codeKey else {
                    val prefix = if (rec.role == StaffRole.CONDUCTOR.name) "CND" else "DRV"
                    "$prefix-${(1000 + combined.size + createdCount + 1)}"
                }
                val docId = StaffRecordDeduplicator.canonicalDocId(cleanOwner, safeCode)
                val toCreate = rec.copy(
                    id = docId,
                    ownerId = cleanOwner,
                    employeeCode = safeCode,
                    staffCategory = StaffCategory.TRANSPORT.name,
                    department = rec.department.ifBlank { "Transport & Bus Fleet" }
                )
                val payload = buildMutablePayload(cleanOwner, toCreate, uid, actorName)
                val existingSnap = FirestoreCacheConfigurator.safeGetDocument(staffCol.document(docId))
                if (existingSnap != null && existingSnap.exists()) {
                    payload.remove("ownerId")
                    batchOps += BatchWriteOp.Update(staffCol.document(docId), payload)
                    updatedCount++
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    batchOps += BatchWriteOp.Set(staffCol.document(docId), payload)
                    createdCount++
                }
                createdOrUpdated.add(toCreate)
                byCode[safeCode] = toCreate
                if (mobKey.length == 10) byMobile[mobKey] = toCreate
                byNameRole[nameRoleKey] = toCreate
            }
        }

        if (batchOps.isNotEmpty()) {
            FirestoreCacheConfigurator.commitBatchedWrites(db, batchOps)
        }
        if (createdOrUpdated.isNotEmpty()) {
            syncStaffEmailsToSchoolSettings(cleanOwner, liveRecords + createdOrUpdated)
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STAFF_RECORDS)
        }
        createdCount to updatedCount
    }

    private fun buildMutablePayload(
        ownerId: String,
        record: StaffRecord,
        uid: String,
        actorName: String
    ): HashMap<String, Any> {
        val cleanRole = StaffRole.safeValueOf(record.role)
        val cleanCategory = StaffCategory.safeValueOf(record.staffCategory)
        val cleanGender = StudentGender.safeValueOf(record.gender)
        val cleanSocial = StudentCategory.safeValueOf(record.socialCategory)
        val cleanEmpType = StaffEmploymentType.safeValueOf(record.employmentType)
        val cleanStatus = StaffServiceStatus.safeValueOf(record.status)
        val cleanSubjects = record.assignedSubjects
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(20)
        val cleanAadhaar4 = record.aadhaarLast4.filter { it.isDigit() }.takeLast(4)
        val cleanDesignation = record.designation.trim().ifBlank { cleanRole.hindiLabel }.take(100)

        return hashMapOf(
            "ownerId" to ownerId.take(128),
            "employeeCode" to StaffRecordDeduplicator.normalizeEmployeeCode(record.employeeCode),
            "fullName" to record.fullName.trim().take(140),
            "fatherOrSpouseName" to record.fatherOrSpouseName.trim().take(140),
            "gender" to cleanGender.name,
            "dateOfBirth" to record.dateOfBirth.trim().take(24),
            "bloodGroup" to record.bloodGroup.trim().take(10),
            "socialCategory" to cleanSocial.name,
            "staffCategory" to cleanCategory.name,
            "role" to cleanRole.name,
            "designation" to cleanDesignation,
            "department" to record.department.trim().take(80),
            "qualification" to record.qualification.trim().take(140),
            "experienceYears" to record.experienceYears.coerceIn(0, 60),
            "employmentType" to cleanEmpType.name,
            "joiningDate" to record.joiningDate.trim().take(24),
            "status" to cleanStatus.name,
            "isClassTeacher" to record.isClassTeacher,
            "assignedClass" to record.assignedClass.trim().take(24),
            "assignedSection" to record.assignedSection.trim().uppercase(Locale.ROOT).take(12),
            "assignedSubjects" to cleanSubjects,
            "busRouteNo" to record.busRouteNo.trim().uppercase(Locale.ROOT).take(40),
            "mobileNumber" to record.mobileNumber.trim().take(24),
            "alternateMobile" to record.alternateMobile.trim().take(24),
            "email" to record.email.trim().lowercase(Locale.ROOT).take(160),
            "address" to record.address.trim().take(300),
            "teacherPortalCode" to record.teacherPortalCode.trim().take(40),
            "aadhaarLast4" to cleanAadhaar4,
            "samagraId" to record.samagraId.trim().take(20),
            "remarks" to record.remarks.trim().take(400),
            "photoBase64" to if (record.photoThumbnailBase64.isNotBlank()) "" else record.photoBase64.trim().take(340000),
            "photoThumbnailBase64" to record.photoThumbnailBase64.trim().take(65000),
            "updatedByUid" to uid,
            "updatedByName" to actorName.trim().ifBlank { "Principal" }.take(120),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    /**
     * Safe Super Admin Duplicate Staff/Teacher Merge:
     * 1. Re-links ALL existing Teacher-Subject Mappings, Class Teacher Assignments,
     *    Master Timetable periods, Rubric evaluations, and Term Exam schedules from every
     *    duplicate ID/UID/email to the chosen Primary (canonical) ID.
     * 2. Archives/deactivates each duplicate record (`status = RESIGNED`, `active = false`,
     *    annotated with `Merged into Primary ID`) so ZERO historical data is lost and no
     *    duplicate appears in Teacher-Subject Mapping or Timetable dropdowns.
     */
    suspend fun mergeDuplicateStaffProfiles(
        ownerId: String,
        primary: com.example.util.DuplicateStaffCandidate,
        duplicates: List<com.example.util.DuplicateStaffCandidate>,
        actorName: String
    ): Result<com.example.util.DuplicateStaffMergeReport> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "स्कूल आईडी उपलब्ध नहीं है।" }
        val cleanDups = duplicates.filter { it.candidateKey != primary.candidateKey }
        require(cleanDups.isNotEmpty()) { "मर्ज करने के लिए कम से कम एक डुप्लिकेट रिकॉर्ड चुनें।" }

        val primaryCode = primary.employeeCode.ifBlank { primary.primaryId }.trim()
        val primaryAuthUid = primary.authUid.trim()
        val primaryEmail = primary.email.trim().lowercase(Locale.ROOT)
        val primaryName = primary.fullName.trim()

        val dupCodes = cleanDups.mapNotNull { c ->
            c.employeeCode.trim().uppercase(Locale.ROOT).takeIf { it.isNotBlank() && !it.equals(primaryCode, ignoreCase = true) }
        }.toSet()
        val dupIds = cleanDups.mapNotNull { c ->
            c.primaryId.trim().uppercase(Locale.ROOT).takeIf { it.isNotBlank() && !it.equals(primaryCode, ignoreCase = true) }
        }.toSet()
        val dupUids = cleanDups.mapNotNull { c ->
            c.authUid.trim().takeIf { it.isNotBlank() && it != primaryAuthUid }
        }.toSet()
        val dupEmails = cleanDups.mapNotNull { c ->
            c.email.trim().lowercase(Locale.ROOT).takeIf { it.contains("@") && it != primaryEmail }
        }.toSet()

        fun matchesDup(userId: String?, authUid: String?, email: String? = null): Boolean {
            val u = userId?.trim()?.uppercase(Locale.ROOT).orEmpty()
            val a = authUid?.trim().orEmpty()
            val e = email?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return (u.isNotBlank() && (u in dupCodes || u in dupIds)) ||
                (a.isNotBlank() && a in dupUids) ||
                (e.contains("@") && e in dupEmails)
        }

        val pendingOps = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()
        var relinkedMappings = 0
        var relinkedCt = 0
        var relinkedTimetable = 0
        var relinkedAttendance = 0
        var relinkedRubrics = 0
        var relinkedExams = 0
        var archivedCount = 0

        // 1. Re-link teacher_subject_mappings
        runCatching {
            val snap = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("teacher_subject_mappings").whereEqualTo("ownerId", cleanOwner)
            )
            snap?.documents?.forEach { doc ->
                if (matchesDup(doc.getString("teacherUserId"), doc.getString("teacherAuthUid"), doc.getString("teacherEmail"))) {
                    val upd = hashMapOf<String, Any>(
                        "teacherUserId" to primaryCode,
                        "teacherName" to primaryName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (primaryAuthUid.isNotBlank()) upd["teacherAuthUid"] = primaryAuthUid
                    if (primaryEmail.isNotBlank()) upd["teacherEmail"] = primaryEmail
                    pendingOps += doc.reference to upd
                    relinkedMappings++
                }
            }
        }

        // 2. Re-link class_teacher_assignments
        runCatching {
            val snap = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("class_teacher_assignments").whereEqualTo("ownerId", cleanOwner)
            )
            snap?.documents?.forEach { doc ->
                if (matchesDup(doc.getString("teacherUserId"), doc.getString("teacherAuthUid"), doc.getString("teacherEmail"))) {
                    val upd = hashMapOf<String, Any>(
                        "teacherUserId" to primaryCode,
                        "teacherName" to primaryName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (primaryAuthUid.isNotBlank()) upd["teacherAuthUid"] = primaryAuthUid
                    if (primaryEmail.isNotBlank()) upd["teacherEmail"] = primaryEmail
                    pendingOps += doc.reference to upd
                    relinkedCt++
                }
            }
        }

        // 3. Re-link timetable_entries
        runCatching {
            val snap = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("timetable_entries").whereEqualTo("ownerId", cleanOwner)
            )
            snap?.documents?.forEach { doc ->
                if (matchesDup(doc.getString("teacherUserId"), doc.getString("teacherAuthUid"))) {
                    val upd = hashMapOf<String, Any>(
                        "teacherUserId" to primaryCode,
                        "teacherName" to primaryName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (primaryAuthUid.isNotBlank()) upd["teacherAuthUid"] = primaryAuthUid
                    pendingOps += doc.reference to upd
                    relinkedTimetable++
                }
            }
        }

        // 4. Re-link student_rubric_evaluations (where teacherUid matches duplicate authUid)
        if (primaryAuthUid.isNotBlank() && dupUids.isNotEmpty()) {
            runCatching {
                val snap = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection("student_rubric_evaluations").whereEqualTo("ownerId", cleanOwner)
                )
                snap?.documents?.forEach { doc ->
                    val tUid = doc.getString("teacherUid").orEmpty()
                    if (tUid in dupUids) {
                        pendingOps += doc.reference to mapOf(
                            "teacherUid" to primaryAuthUid,
                            "teacherName" to primaryName,
                            "updatedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        relinkedRubrics++
                    }
                }
            }
        }

        // 5. Re-link term_exam_schedules invigilator assignments
        runCatching {
            val snap = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("term_exam_schedules").whereEqualTo("ownerId", cleanOwner)
            )
            snap?.documents?.forEach { doc ->
                val invUid = doc.getString("invigilatorUid").orEmpty()
                if (matchesDup(invUid, invUid)) {
                    pendingOps += doc.reference to mapOf(
                        "invigilatorUid" to primaryAuthUid.ifBlank { primaryCode },
                        "invigilatorName" to primaryName,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    relinkedExams++
                }
            }
        }

        // 6. Re-link attendance_records (if duplicate had a distinct authUid)
        if (primaryAuthUid.isNotBlank() && dupUids.isNotEmpty()) {
            runCatching {
                val snap = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection("attendance_records").whereEqualTo("ownerId", cleanOwner)
                )
                snap?.documents?.forEach { doc ->
                    val mUid = doc.getString("markedByUid").orEmpty()
                    if (mUid in dupUids) {
                        pendingOps += doc.reference to mapOf(
                            "markedByUid" to primaryAuthUid,
                            "markedBy" to primaryAuthUid,
                            "markedByName" to primaryName,
                            "lastEditedByUid" to uid,
                            "lastEditedByName" to actorName.ifBlank { "Super Admin" },
                            "lastEditReason" to "Merged duplicate teacher ID into $primaryCode",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        relinkedAttendance++
                    }
                }
            }
        }

        // 7. Archive/deactivate every duplicate source document (preserving full historical audit)
        val mergeNote = "Merged into Primary ID: $primaryCode ($primaryName) by $actorName"
        cleanDups.forEach { dup ->
            if (dup.staffRecordId.isNotBlank() && dup.staffRecordId != primary.staffRecordId) {
                pendingOps += db.collection(COLLECTION_STAFF_RECORDS).document(dup.staffRecordId) to mapOf(
                    "status" to StaffServiceStatus.RESIGNED.name,
                    "remarks" to mergeNote.take(400),
                    "updatedByUid" to uid,
                    "updatedByName" to actorName.ifBlank { "Super Admin" }.take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                archivedCount++
            }
            if (dup.registeredUserId.isNotBlank() && dup.registeredUserId != primary.registeredUserId) {
                pendingOps += db.collection("registered_users").document(dup.registeredUserId) to mapOf(
                    "active" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                archivedCount++
            }
            if (dup.staffProfileId.isNotBlank() && dup.staffProfileId != primary.staffProfileId) {
                pendingOps += db.collection("staff_profiles").document(dup.staffProfileId) to mapOf(
                    "accountStatus" to AccountStatus.INACTIVE.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                archivedCount++
            }
        }

        // Commit all updates in fast atomic batches
        pendingOps.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (ref, data) -> batch.update(ref, data) }
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
        }

        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_STAFF_RECORDS)
        FirestoreCachedQueryStore.invalidateCollection("teacher_subject_mappings")
        FirestoreCachedQueryStore.invalidateCollection("class_teacher_assignments")
        FirestoreCachedQueryStore.invalidateCollection("timetable_entries")
        FirestoreCachedQueryStore.invalidateCollection("student_rubric_evaluations")
        FirestoreCachedQueryStore.invalidateCollection("term_exam_schedules")
        FirestoreCachedQueryStore.invalidateCollection("attendance_records")
        FirestoreCachedQueryStore.invalidateCollection("registered_users")
        FirestoreCachedQueryStore.invalidateCollection("staff_profiles")

        com.example.util.DuplicateStaffMergeReport(
            primaryId = primaryCode,
            primaryName = primaryName,
            mergedDuplicateIds = cleanDups.map { it.primaryId },
            relinkedMappings = relinkedMappings,
            relinkedClassTeachers = relinkedCt,
            relinkedTimetablePeriods = relinkedTimetable,
            relinkedAttendance = relinkedAttendance,
            relinkedRubrics = relinkedRubrics,
            relinkedExamSchedules = relinkedExams,
            archivedRecordsCount = archivedCount
        )
    }

    companion object {
        const val COLLECTION_STAFF_RECORDS = "staff_records"
        const val COLLECTION_STAFF_MEDIA = "staff_media"
        private const val BATCH_CHUNK_SIZE = 400
    }
}
