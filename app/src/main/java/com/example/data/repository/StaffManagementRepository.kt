package com.example.data.repository

import android.content.Context
import com.example.R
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
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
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
            staffCol.whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snapshot ->
                    val raw = snapshot.toObjects(
                        StaffRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val unique = StaffRecordDeduplicator.deduplicate(raw)
                    val dupCount = (raw.size - unique.size).coerceAtLeast(0)
                    unique to dupCount
                }
                .catch { emit(emptyList<StaffRecord>() to 0) }
        )
    }

    fun observeStaffRecords(ownerId: String): Flow<List<StaffRecord>> =
        observeStaffRecordsWithDuplicateCount(ownerId).map { it.first }

    /**
     * Fetches the live `/staff_records` documents for [ownerId] directly from Firestore.
     * Used before imports and deduplication so we never rely on an unloaded Compose state list.
     */
    suspend fun fetchLiveStaffRecords(ownerId: String): List<StaffRecord> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return emptyList()
        val snapshot = staffCol.whereEqualTo("ownerId", cleanOwner).get().await()
        return snapshot.toObjects(
            StaffRecord::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        )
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
            val snap = staffCol
                .whereEqualTo("email", normalizedEmail)
                .limit(1)
                .get()
                .await()
            snap.toObjects(
                StaffRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull()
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
            val snap = settingsRef.get().await()
            if (!snap.exists()) return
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
                settingsRef.update(
                    mapOf(
                        "authorizedEmails" to cappedEmails,
                        "roleByEmail" to cappedMap,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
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
            val matchedProfiles = db.collection("staff_profiles")
                .whereEqualTo("ownerId", ownerId)
                .whereEqualTo("email", email)
                .get().await()

            val targetUids = matchedProfiles.documents.map { it.id }.filter { it.isNotBlank() && it != ownerId }

            // 1. Update school_settings roleByEmail & roleByUid immediately
            val settingsRef = db.collection("school_settings").document(ownerId)
            val settingsSnap = settingsRef.get().await()
            if (settingsSnap.exists()) {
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
                settingsRef.update(
                    mapOf(
                        "roleByEmail" to roleByEmail,
                        "roleByUid" to roleByUid,
                        "authorizedEmails" to authorizedEmails.toList().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 2. Update matched staff_profiles/{uid}, /users/{uid}, and teacher_registrations/{uid}
            targetUids.forEach { targetUid ->
                runCatching {
                    db.collection("staff_profiles").document(targetUid).update(
                        mapOf(
                            "role" to newRole.name,
                            "designation" to record.designation.trim().ifBlank { newRole.hindiLabel }.take(80),
                            "accountStatus" to newAccountStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                runCatching {
                    val userRef = db.collection(com.example.auth.FirebaseAuthRoleService.COLLECTION_USERS).document(targetUid)
                    val userSnap = userRef.get().await()
                    if (userSnap.exists()) {
                        val isCt = userSnap.getBoolean("isClassTeacher") == true
                        val canMarkClass = isServiceActive && (newRole.isAdminOrPrincipal || (newRole == StaffRole.TEACHER && isCt))
                        userRef.update(
                            mapOf(
                                "role" to newRole.name,
                                "accountStatus" to newAccountStatus,
                                "canMarkClassAttendance" to canMarkClass,
                                "canMarkBusAttendance" to (isServiceActive && (newRole.isAdminOrPrincipal || newRole.isTransportCrew)),
                                "updatedByUid" to actorUid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                runCatching {
                    val regRef = db.collection(TeacherApprovalRepository.COLLECTION_TEACHER_REGISTRATIONS).document(targetUid)
                    if (regRef.get().await().exists()) {
                        regRef.update(
                            mapOf(
                                "role" to newRole.name,
                                "accountStatus" to newAccountStatus,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            // 3. Update matching registered_users by email
            val regUsers = db.collection("registered_users")
                .whereEqualTo("ownerId", ownerId)
                .whereEqualTo("email", email)
                .get().await()
            regUsers.documents.forEach { doc ->
                doc.reference.update(
                    mapOf(
                        "role" to newRole.name,
                        "designation" to record.designation.trim().ifBlank { newRole.hindiLabel }.take(80),
                        "active" to isServiceActive,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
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
                    batch.commit().await()
                    deleted += chunk.size
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.DELETE, "$COLLECTION_STAFF_RECORDS/dedup_batch")
                    throw e
                }
            }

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
            val existingSnap = if (!isEdit) runCatching { docRef.get().await() }.getOrNull() else null
            if (isEdit || (existingSnap != null && existingSnap.exists())) {
                // Preserve existing createdAt and ownerId per firestore.rules
                mutablePayload.remove("ownerId")
                docRef.update(mutablePayload).await()
            } else {
                mutablePayload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(mutablePayload).await()
            }
            // Keep school_settings authorizedEmails / roleByEmail synced for seamless imported teacher sign-in
            syncStaffEmailsToSchoolSettings(cleanOwner, listOf(record.copy(employeeCode = normalizedCode)))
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
            staffCol.document(staffId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$COLLECTION_STAFF_RECORDS/$staffId")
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
                batch.commit().await()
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

        BulkStaffRecordImportResult(
            importedCount = importedCount,
            skippedDuplicatesCount = skippedDuplicates,
            failedRows = failedRows
        )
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
            "photoBase64" to record.photoBase64.trim().take(340000),
            "updatedByUid" to uid,
            "updatedByName" to actorName.trim().ifBlank { "Principal" }.take(120),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    companion object {
        const val COLLECTION_STAFF_RECORDS = "staff_records"
        private const val BATCH_CHUNK_SIZE = 400
    }
}
