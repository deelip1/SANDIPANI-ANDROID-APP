package com.example.data.repository

import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AccountStatus
import com.example.data.model.RegisteredUser
import com.example.data.model.StaffRole
import com.example.util.PasswordSecurityHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * Firestore repository for Admin-registered Teachers and School Users keyed by human-readable
 * Unique User IDs (e.g. TCH-1001, DRV-1001, CND-1001) with salted PBKDF2-SHA256 password hashes
 * and email-based auto-linking (eliminating manual Firebase Auth UID entry).
 */
class UserRegistrationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("प्रमाणीकरण आवश्यक है।")
        }
        return uid
    }

    private fun currentUserName(): String {
        val user = auth.currentUser
        return (user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")
            ?: "Admin").take(100)
    }

    fun observeRegisteredUsers(userId: String, ownerId: String): Flow<List<RegisteredUser>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = ownerId.ifBlank { uid }
        val path = COLLECTION
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "registered_users:$targetOwner",
                collectionGroup = path,
                queryProvider = {
                    db.collection(path).whereEqualTo("ownerId", targetOwner)
                },
                mapper = { snapshot ->
                    snapshot.toObjects(
                        RegisteredUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ it.role }, { it.userId.lowercase() }))
                },
                onError = { error ->
                    handleFirestoreError(error, OperationType.LIST, path)
                }
            )
        )
    }

    /**
     * Looks up a registered user by their verified email address on login.
     * Allowed by Firestore rules strictly for the user matching request.auth.token.email.
     */
    suspend fun findRegisteredUserByVerifiedEmail(emailRaw: String): RegisteredUser? {
        val normalizedEmail = emailRaw.trim().lowercase()
        if (normalizedEmail.isBlank()) return null
        return try {
            val snap = FirestoreCacheConfigurator.safeGetQuery(
                db.collection(COLLECTION)
                    .whereEqualTo("email", normalizedEmail)
                    .limit(1)
            )
            snap?.toObjects(
                RegisteredUser::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.firstOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COLLECTION)
            null
        }
    }

    /**
     * Links the signed-in user's internal Auth UID to their email-matched RegisteredUser record
     * so future sign-ins resolve instantaneously.
     */
    suspend fun linkAuthUidIfNeeded(registeredUser: RegisteredUser, authUid: String) {
        if (registeredUser.userId.isBlank() || authUid.isBlank()) return
        if (registeredUser.linkedAuthUid == authUid) return
        runCatching {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(COLLECTION)
                    .document(registeredUser.userId)
                    .update(
                        mapOf(
                            "linkedAuthUid" to authUid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
            )
        }
    }

    /**
     * Registers a new Teacher / Staff / Crew / Student / Parent with a unique readable User ID,
     * login email, and salted PBKDF2-SHA256 password hash stored in Firestore.
     * Also syncs the user's email + role into school_settings.authorizedEmails / roleByEmail
     * so the user gets immediate zero-UID access when signing in with their email.
     */
    suspend fun registerUser(
        ownerId: String,
        uniqueUserIdRaw: String,
        fullNameRaw: String,
        emailRaw: String,
        mobileRaw: String,
        role: StaffRole,
        designationRaw: String,
        assignedClassRaw: String,
        assignedSectionRaw: String,
        busRouteNoRaw: String,
        plainPassword: String,
        existingRoleByEmail: Map<String, String>
    ): Result<RegisteredUser> {
        val normalizedId = PasswordSecurityHelper.normalizeUserId(uniqueUserIdRaw)
        val docPath = "$COLLECTION/$normalizedId"
        return try {
            val adminUid = requireUserId()
            require(ownerId.isNotBlank()) { "विद्यालय Workspace ID उपलब्ध नहीं है।" }
            require(PasswordSecurityHelper.isValidUserId(normalizedId)) {
                "अमान्य यूनिक यूज़र ID। 4 से 32 अक्षर (जैसे TCH-1001) दर्ज करें।"
            }
            val fullName = fullNameRaw.trim().take(120)
            require(fullName.isNotBlank()) { "पूरा नाम दर्ज करना आवश्यक है।" }

            val normalizedEmail = emailRaw.trim().lowercase().take(150)
            if (normalizedEmail.isNotBlank()) {
                require(normalizedEmail.contains("@") && normalizedEmail.contains(".")) {
                    "मान्य ईमेल पता दर्ज करें (उदा. teacher@gmail.com)।"
                }
            }

            val pwCheck = PasswordSecurityHelper.validatePasswordStrength(plainPassword)
            require(pwCheck.isValid) { pwCheck.message }

            val docRef = db.collection(COLLECTION).document(normalizedId)
            val existingSnap = FirestoreCacheConfigurator.safeGetDocument(docRef)
            require(existingSnap?.exists() != true) {
                "यूनिक आईडी '$normalizedId' पहले से पंजीकृत है। कृपया दूसरा यूनिक आईडी चुनें।"
            }

            val hashResult = PasswordSecurityHelper.hashPassword(plainPassword)
            val designation = designationRaw.trim().ifBlank { role.hindiLabel }.take(80)
            val mobile = mobileRaw.trim().take(20)
            val assignedClass = assignedClassRaw.trim().take(20)
            val assignedSection = assignedSectionRaw.trim().uppercase().take(10)
            val busRouteNo = busRouteNoRaw.trim().take(40)

            val payload = mapOf(
                "userId" to normalizedId,
                "ownerId" to ownerId,
                "fullName" to fullName,
                "email" to normalizedEmail,
                "mobileNumber" to mobile,
                "role" to role.name,
                "designation" to designation,
                "assignedClass" to assignedClass,
                "assignedSection" to assignedSection,
                "busRouteNo" to busRouteNo,
                "passwordSalt" to hashResult.saltHex,
                "passwordHash" to hashResult.hashHex,
                "linkedAuthUid" to "",
                "active" to true,
                "createdByUid" to adminUid,
                "createdByName" to currentUserName(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION)

            if (normalizedEmail.isNotBlank()) {
                syncEmailAuthorizationInSettings(
                    ownerId = ownerId,
                    email = normalizedEmail,
                    role = role,
                    existingRoleByEmail = existingRoleByEmail
                )
            }

            Result.success(
                RegisteredUser(
                    id = normalizedId,
                    userId = normalizedId,
                    ownerId = ownerId,
                    fullName = fullName,
                    email = normalizedEmail,
                    mobileNumber = mobile,
                    role = role.name,
                    designation = designation,
                    assignedClass = assignedClass,
                    assignedSection = assignedSection,
                    busRouteNo = busRouteNo,
                    passwordSalt = hashResult.saltHex,
                    passwordHash = hashResult.hashHex,
                    linkedAuthUid = "",
                    active = true,
                    createdByUid = adminUid,
                    createdByName = currentUserName()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Bulk registers Teachers and Staff from Excel/CSV import without creating duplicates.
     * Hashes each initial password with salted PBKDF2-SHA256 and syncs all newly imported
     * emails into school_settings.authorizedEmails / roleByEmail in a single update.
     */
    suspend fun bulkRegisterUsers(
        ownerId: String,
        candidates: List<com.example.util.ImportedStaffCandidate>,
        existingRoleByEmail: Map<String, String>
    ): Result<com.example.util.BulkStaffImportOutcome> {
        return try {
            val adminUid = requireUserId()
            require(ownerId.isNotBlank()) { "विद्यालय Workspace ID उपलब्ध नहीं है।" }
            val creatorName = currentUserName()

            val imported = mutableListOf<com.example.util.ImportedStaffCandidate>()
            val failed = mutableListOf<String>()
            var skippedDuplicates = 0
            val updatedRoleMap = existingRoleByEmail.toMutableMap()

            val pendingCreates = mutableListOf<Triple<FirestoreCacheConfigurator.BatchWriteOp.Set, com.example.util.ImportedStaffCandidate, String>>()

            for (candidate in candidates) {
                val normalizedId = PasswordSecurityHelper.normalizeUserId(candidate.userId)
                if (!PasswordSecurityHelper.isValidUserId(normalizedId)) {
                    failed.add("${candidate.fullName}: अमान्य यूज़र ID ($normalizedId)")
                    continue
                }
                val normalizedEmail = candidate.email.trim().lowercase().take(150)
                val docRef = db.collection(COLLECTION).document(normalizedId)
                val existingSnap = FirestoreCacheConfigurator.safeGetDocument(docRef)
                if (existingSnap != null && existingSnap.exists()) {
                    skippedDuplicates++
                    val existingActive = existingSnap.getBoolean("active") ?: true
                    val existingEmail = existingSnap.getString("email").orEmpty().trim().lowercase()
                    val emailToSync = existingEmail.ifBlank { normalizedEmail }
                    if (existingActive && emailToSync.isNotBlank() && emailToSync.contains("@")) {
                        val currentAssigned = updatedRoleMap[emailToSync]
                        val isProtectedAdmin = emailToSync.equals("jaiswaldilip8@gmail.com", ignoreCase = true) ||
                            currentAssigned in setOf(
                                StaffRole.PRINCIPAL.name,
                                StaffRole.SUPER_ADMIN.name,
                                StaffRole.ADMIN.name
                            )
                        if (!isProtectedAdmin) {
                            updatedRoleMap[emailToSync] = candidate.role.name
                        }
                    }
                    continue
                }

                val pwToHash = if (PasswordSecurityHelper.validatePasswordStrength(candidate.initialPassword).isValid) {
                    candidate.initialPassword
                } else {
                    "Sandipani@2026"
                }
                val hashResult = PasswordSecurityHelper.hashPassword(pwToHash)
                val payload = mapOf(
                    "userId" to normalizedId,
                    "ownerId" to ownerId,
                    "fullName" to candidate.fullName.trim().take(120),
                    "email" to normalizedEmail,
                    "mobileNumber" to candidate.mobileNumber.trim().take(20),
                    "role" to candidate.role.name,
                    "designation" to candidate.designation.trim().ifBlank { candidate.role.hindiLabel }.take(80),
                    "assignedClass" to candidate.assignedClass.trim().take(20),
                    "assignedSection" to candidate.assignedSection.trim().uppercase().take(10),
                    "busRouteNo" to candidate.busRouteNo.trim().take(40),
                    "passwordSalt" to hashResult.saltHex,
                    "passwordHash" to hashResult.hashHex,
                    "linkedAuthUid" to "",
                    "active" to true,
                    "createdByUid" to adminUid,
                    "createdByName" to creatorName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                pendingCreates.add(
                    Triple(
                        FirestoreCacheConfigurator.BatchWriteOp.Set(docRef, payload),
                        candidate.copy(userId = normalizedId, initialPassword = pwToHash),
                        normalizedEmail
                    )
                )
            }

            if (pendingCreates.isNotEmpty()) {
                try {
                    FirestoreCacheConfigurator.commitBatchedWrites(
                        db = db,
                        ops = pendingCreates.map { it.first }
                    )
                    pendingCreates.forEach { (_, createdCandidate, normalizedEmail) ->
                        imported.add(createdCandidate)
                        if (normalizedEmail.isNotBlank() && normalizedEmail.contains("@")) {
                            val currentAssigned = updatedRoleMap[normalizedEmail]
                            val isProtectedAdmin = normalizedEmail.equals("jaiswaldilip8@gmail.com", ignoreCase = true) ||
                                currentAssigned in setOf(
                                    StaffRole.PRINCIPAL.name,
                                    StaffRole.SUPER_ADMIN.name,
                                    StaffRole.ADMIN.name
                                )
                            if (!isProtectedAdmin) {
                                updatedRoleMap[normalizedEmail] = createdCandidate.role.name
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.CREATE, COLLECTION)
                    pendingCreates.forEach { (_, createdCandidate, _) ->
                        failed.add("${createdCandidate.fullName} (${createdCandidate.userId}): ${e.localizedMessage ?: "Write error"}")
                    }
                }
            }

            if (updatedRoleMap != existingRoleByEmail) {
                updateSettingsEmailDirectory(ownerId, updatedRoleMap)
            }
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION)

            Result.success(
                com.example.util.BulkStaffImportOutcome(
                    importedCandidates = imported,
                    skippedDuplicatesCount = skippedDuplicates,
                    failedRows = failed
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, COLLECTION)
            Result.failure(e)
        }
    }

    suspend fun updateRegisteredUserDetails(
        existing: RegisteredUser,
        fullNameRaw: String,
        emailRaw: String,
        mobileRaw: String,
        role: StaffRole,
        designationRaw: String,
        assignedClassRaw: String,
        assignedSectionRaw: String,
        busRouteNoRaw: String,
        active: Boolean,
        existingRoleByEmail: Map<String, String>
    ): Result<Unit> {
        val docPath = "$COLLECTION/${existing.userId}"
        return try {
            requireUserId()
            val fullName = fullNameRaw.trim().take(120)
            require(fullName.isNotBlank()) { "पूरा नाम आवश्यक है।" }
            val normalizedEmail = emailRaw.trim().lowercase().take(150)
            if (normalizedEmail.isNotBlank()) {
                require(normalizedEmail.contains("@") && normalizedEmail.contains(".")) {
                    "मान्य ईमेल पता दर्ज करें।"
                }
            }

            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(COLLECTION).document(existing.userId).update(
                    mapOf(
                        "fullName" to fullName,
                        "email" to normalizedEmail,
                        "mobileNumber" to mobileRaw.trim().take(20),
                        "role" to role.name,
                        "designation" to designationRaw.trim().ifBlank { role.hindiLabel }.take(80),
                        "assignedClass" to assignedClassRaw.trim().take(20),
                        "assignedSection" to assignedSectionRaw.trim().uppercase().take(10),
                        "busRouteNo" to busRouteNoRaw.trim().take(40),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            // Keep school_settings authorizedEmails / roleByEmail synchronized
            val updatedRoleMap = existingRoleByEmail.toMutableMap()
            val oldEmail = existing.email.trim().lowercase()
            if (oldEmail.isNotBlank() && (oldEmail != normalizedEmail || !active)) {
                updatedRoleMap.remove(oldEmail)
            }
            if (normalizedEmail.isNotBlank() && active) {
                updatedRoleMap[normalizedEmail] = role.name
            }
            updateSettingsEmailDirectory(
                ownerId = existing.ownerId,
                roleByEmail = updatedRoleMap
            )

            // Real-time role & access propagation to linked Firebase Auth user documents
            runCatching {
                var targetUid = existing.linkedAuthUid.trim()
                if (targetUid.isBlank() && normalizedEmail.isNotBlank()) {
                    val matchedProfile = FirestoreCacheConfigurator.safeGetQuery(
                        db.collection("staff_profiles")
                            .whereEqualTo("ownerId", existing.ownerId)
                            .whereEqualTo("email", normalizedEmail)
                            .limit(1)
                    )?.documents?.firstOrNull()
                    targetUid = matchedProfile?.id.orEmpty()
                }
                if (targetUid.isNotBlank() && targetUid != existing.ownerId) {
                    val settingsRef = db.collection("school_settings").document(existing.ownerId)
                    val settingsSnap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
                    if (settingsSnap != null && settingsSnap.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val liveRoleByUid = (settingsSnap.get("roleByUid") as? Map<String, String>).orEmpty().toMutableMap()
                        if (active) {
                            liveRoleByUid[targetUid] = role.name
                            FirestoreCacheConfigurator.awaitOfflineSafe(
                                settingsRef.update(
                                    mapOf(
                                        "authorizedUids" to FieldValue.arrayUnion(targetUid),
                                        "roleByUid" to liveRoleByUid,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            )
                        } else {
                            liveRoleByUid.remove(targetUid)
                            FirestoreCacheConfigurator.awaitOfflineSafe(
                                settingsRef.update(
                                    mapOf(
                                        "roleByUid" to liveRoleByUid,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            )
                        }
                    }

                    val newAccountStatus = if (active) AccountStatus.APPROVED.name else AccountStatus.INACTIVE.name
                    val staffRef = db.collection("staff_profiles").document(targetUid)
                    if (FirestoreCacheConfigurator.safeGetDocument(staffRef)?.exists() == true) {
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            staffRef.update(
                                mapOf(
                                    "role" to role.name,
                                    "designation" to designationRaw.trim().ifBlank { role.hindiLabel }.take(80),
                                    "accountStatus" to newAccountStatus,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                    val userRef = db.collection(com.example.auth.FirebaseAuthRoleService.COLLECTION_USERS).document(targetUid)
                    val userSnap = FirestoreCacheConfigurator.safeGetDocument(userRef)
                    if (userSnap != null && userSnap.exists()) {
                        val isCt = userSnap.getBoolean("isClassTeacher") == true || role == StaffRole.CLASS_TEACHER
                        val canMarkClass = if (!active) false else (role.isAdminOrPrincipal || role == StaffRole.CLASS_TEACHER || (role == StaffRole.TEACHER && isCt))
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            userRef.update(
                                mapOf(
                                    "role" to role.name,
                                    "accountStatus" to newAccountStatus,
                                    "canMarkClassAttendance" to canMarkClass,
                                    "canMarkBusAttendance" to (active && (role.isAdminOrPrincipal || role.isTransportCrew)),
                                    "updatedByUid" to requireUserId(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                    val regRef = db.collection(TeacherApprovalRepository.COLLECTION_TEACHER_REGISTRATIONS).document(targetUid)
                    if (FirestoreCacheConfigurator.safeGetDocument(regRef)?.exists() == true) {
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            regRef.update(
                                mapOf(
                                    "role" to role.name,
                                    "accountStatus" to newAccountStatus,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
                if (normalizedEmail.isNotBlank()) {
                    val matchedStaffRecs = FirestoreCacheConfigurator.safeGetQuery(
                        db.collection(StaffManagementRepository.COLLECTION_STAFF_RECORDS)
                            .whereEqualTo("ownerId", existing.ownerId)
                            .whereEqualTo("email", normalizedEmail)
                    )
                    val staffRecOps = matchedStaffRecs?.documents.orEmpty().map { doc ->
                        FirestoreCacheConfigurator.BatchWriteOp.Update(
                            ref = doc.reference,
                            fields = mapOf(
                                "role" to role.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (staffRecOps.isNotEmpty()) {
                        FirestoreCacheConfigurator.commitBatchedWrites(db, staffRecOps)
                    }
                }
            }

            FirestoreCachedQueryStore.invalidateCollection(COLLECTION)
            FirestoreCachedQueryStore.invalidateCollection(StaffManagementRepository.COLLECTION_STAFF_RECORDS)
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetUserPassword(
        registeredUser: RegisteredUser,
        newPlainPassword: String
    ): Result<Unit> {
        val docPath = "$COLLECTION/${registeredUser.userId}"
        return try {
            requireUserId()
            val pwCheck = PasswordSecurityHelper.validatePasswordStrength(newPlainPassword)
            require(pwCheck.isValid) { pwCheck.message }

            val hashResult = PasswordSecurityHelper.hashPassword(newPlainPassword)
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(COLLECTION).document(registeredUser.userId).update(
                    mapOf(
                        "passwordSalt" to hashResult.saltHex,
                        "passwordHash" to hashResult.hashHex,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRegisteredUser(
        registeredUser: RegisteredUser,
        existingRoleByEmail: Map<String, String>
    ): Result<Unit> {
        val docPath = "$COLLECTION/${registeredUser.userId}"
        return try {
            requireUserId()
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(COLLECTION).document(registeredUser.userId).delete()
            )

            val ownerId = registeredUser.ownerId.trim()
            val oldEmail = registeredUser.email.trim().lowercase()
            val linkedUids = mutableSetOf<String>()
            if (registeredUser.linkedAuthUid.isNotBlank() && registeredUser.linkedAuthUid != ownerId) {
                linkedUids.add(registeredUser.linkedAuthUid.trim())
            }

            // Locate & remove any matching teacher_registrations (by linkedAuthUid AND by email)
            // so when the deleted user registers again, a fresh PENDING_APPROVAL record appears cleanly
            // in the Principal/Admin approval panel instead of colliding with stale data.
            if (ownerId.isNotBlank()) {
                val cleanupOps = mutableListOf<FirestoreCacheConfigurator.BatchWriteOp>()
                if (oldEmail.isNotBlank()) {
                    runCatching {
                        val regSnaps = FirestoreCacheConfigurator.safeGetQuery(
                            db.collection(TeacherApprovalRepository.COLLECTION_TEACHER_REGISTRATIONS)
                                .whereEqualTo("ownerId", ownerId)
                                .whereEqualTo("email", oldEmail)
                        )
                        for (doc in regSnaps?.documents.orEmpty()) {
                            if (doc.id != ownerId) {
                                linkedUids.add(doc.id)
                                cleanupOps.add(FirestoreCacheConfigurator.BatchWriteOp.Delete(doc.reference))
                            }
                        }
                    }
                }
                for (uidToDelete in linkedUids) {
                    cleanupOps.add(
                        FirestoreCacheConfigurator.BatchWriteOp.Delete(
                            db.collection(TeacherApprovalRepository.COLLECTION_TEACHER_REGISTRATIONS)
                                .document(uidToDelete)
                        )
                    )
                }

                // Clean school_settings: remove deleted user from authorizedUids, authorizedEmails, roleByUid, roleByEmail
                runCatching {
                    val settingsRef = db.collection("school_settings").document(ownerId)
                    val snap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
                    if (snap != null && snap.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val existingUids = (snap.get("authorizedUids") as? List<String>).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val existingEmails = (snap.get("authorizedEmails") as? List<String>).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val roleByUid = (snap.get("roleByUid") as? Map<String, String>).orEmpty().toMutableMap()
                        @Suppress("UNCHECKED_CAST")
                        val roleByEmail = (snap.get("roleByEmail") as? Map<String, String>).orEmpty().toMutableMap()

                        linkedUids.forEach { roleByUid.remove(it) }
                        if (oldEmail.isNotBlank()) roleByEmail.remove(oldEmail)
                        val updatedUids = (existingUids.filter { it !in linkedUids } + ownerId).distinct()
                        val updatedEmails = existingEmails.filter { !it.equals(oldEmail, ignoreCase = true) }

                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            settingsRef.update(
                                mapOf(
                                    "authorizedUids" to updatedUids,
                                    "authorizedEmails" to updatedEmails,
                                    "roleByUid" to roleByUid,
                                    "roleByEmail" to roleByEmail,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }.onFailure {
                    if (oldEmail.isNotBlank()) {
                        val updatedMap = existingRoleByEmail.toMutableMap().apply { remove(oldEmail) }
                        runCatching { updateSettingsEmailDirectory(ownerId, updatedMap) }
                    }
                }

                // Mark staff_profiles/{uid} & users/{uid} INACTIVE so deleted user cannot bypass registration gate
                for (targetUid in linkedUids) {
                    runCatching {
                        val spRef = db.collection("staff_profiles").document(targetUid)
                        val spSnap = FirestoreCacheConfigurator.safeGetDocument(spRef)
                        if (spSnap != null && spSnap.exists()) {
                            cleanupOps.add(
                                FirestoreCacheConfigurator.BatchWriteOp.Update(
                                    ref = spRef,
                                    fields = mapOf(
                                        "accountStatus" to com.example.data.model.AccountStatus.INACTIVE.name,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            )
                        }
                    }
                    runCatching {
                        val uRef = db.collection("users").document(targetUid)
                        val uSnap = FirestoreCacheConfigurator.safeGetDocument(uRef)
                        if (uSnap != null && uSnap.exists()) {
                            cleanupOps.add(
                                FirestoreCacheConfigurator.BatchWriteOp.Update(
                                    ref = uRef,
                                    fields = mapOf(
                                        "accountStatus" to com.example.data.model.AccountStatus.INACTIVE.name,
                                        "canMarkClassAttendance" to false,
                                        "canMarkBusAttendance" to false,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            )
                        }
                    }
                }

                // Targeted app_notifications cleanup by applicantUid + bounded admin scan for email matches
                runCatching {
                    val notifsCol = db.collection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS)
                    val matchedRefs = linkedMapOf<String, com.google.firebase.firestore.DocumentReference>()
                    linkedUids.filter { it.isNotBlank() }.distinct().chunked(10).forEach { uidChunk ->
                        val byUidSnap = FirestoreCacheConfigurator.safeGetQuery(
                            notifsCol
                                .whereEqualTo("ownerId", ownerId)
                                .whereIn("applicantUid", uidChunk)
                        )
                        byUidSnap?.documents.orEmpty().forEach { doc ->
                            matchedRefs[doc.id] = doc.reference
                        }
                    }
                    if (oldEmail.isNotBlank()) {
                        val recentAdminNotifs = FirestoreCacheConfigurator.safeGetQuery(
                            notifsCol
                                .whereEqualTo("ownerId", ownerId)
                                .whereIn("targetAudience", listOf("ADMIN_PRINCIPAL", "ADMINS"))
                                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                                .limit(100)
                        )
                        recentAdminNotifs?.documents.orEmpty().forEach { doc ->
                            val matches = com.example.util.ApprovalNotificationReconciler.matchesApplicant(
                                applicantUid = doc.getString("applicantUid"),
                                targetUid = doc.getString("targetUid"),
                                applicantEmail = doc.getString("applicantEmail"),
                                matchUids = linkedUids,
                                matchEmailLower = oldEmail
                            )
                            if (matches) {
                                matchedRefs[doc.id] = doc.reference
                            }
                        }
                    }
                    matchedRefs.values.forEach { ref ->
                        cleanupOps.add(FirestoreCacheConfigurator.BatchWriteOp.Delete(ref))
                    }
                }

                if (cleanupOps.isNotEmpty()) {
                    runCatching { FirestoreCacheConfigurator.commitBatchedWrites(db, cleanupOps) }
                }
            } else if (oldEmail.isNotBlank()) {
                val updatedMap = existingRoleByEmail.toMutableMap().apply { remove(oldEmail) }
                updateSettingsEmailDirectory(registeredUser.ownerId, updatedMap)
            }
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION)
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection(TeacherApprovalRepository.COLLECTION_TEACHER_REGISTRATIONS)
            FirestoreCachedQueryStore.invalidateCollection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Verifies a user's Unique User ID (e.g. TCH-1001) OR Email + Password against the salted
     * PBKDF2-SHA256 hash stored in Firestore `registered_users`.
     */
    suspend fun verifyUserCredentials(
        ownerId: String,
        identifierRaw: String,
        plainPassword: String
    ): Result<RegisteredUser> {
        return try {
            val uid = requireUserId()
            val identifier = identifierRaw.trim()
            require(identifier.isNotBlank()) { "कृपया अपना यूनिक यूज़र ID या ईमेल दर्ज करें।" }
            require(plainPassword.isNotEmpty()) { "कृपया पासवर्ड दर्ज करें।" }

            val candidate: RegisteredUser? = if (identifier.contains("@")) {
                val targetEmail = identifier.lowercase()
                val snap = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection(COLLECTION)
                        .whereEqualTo("email", targetEmail)
                        .limit(1)
                )
                snap?.toObjects(
                    RegisteredUser::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.firstOrNull()
            } else {
                val normalizedId = PasswordSecurityHelper.normalizeUserId(identifier)
                val directSnap = FirestoreCacheConfigurator.safeGetDocument(
                    db.collection(COLLECTION).document(normalizedId)
                )
                val directUser = directSnap?.takeIf { it.exists() }?.toObject(
                    RegisteredUser::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                directUser ?: run {
                    // Fallback: query within authorized owner workspace if direct get was skipped
                    if (ownerId.isNotBlank()) {
                        FirestoreCacheConfigurator.safeGetQuery(
                            db.collection(COLLECTION)
                                .whereEqualTo("ownerId", ownerId)
                                .whereEqualTo("userId", normalizedId)
                                .limit(1)
                        )?.toObjects(
                            RegisteredUser::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.firstOrNull()
                    } else null
                }
            }

            if (candidate == null) {
                return Result.failure(
                    IllegalArgumentException("यूज़र ID या ईमेल '$identifier' इस खाते में उपलब्ध नहीं है। सुनिश्चित करें कि आपने सही Google ईमेल से साइन-इन किया है।")
                )
            }
            if (!candidate.active) {
                return Result.failure(
                    IllegalStateException("यह खाता (${candidate.userId}) एडमिन द्वारा निष्क्रिय (Inactive) किया गया है।")
                )
            }
            val passwordValid = PasswordSecurityHelper.verifyPassword(
                plainPassword = plainPassword,
                saltHex = candidate.passwordSalt,
                expectedHashHex = candidate.passwordHash
            )
            if (!passwordValid) {
                return Result.failure(
                    IllegalArgumentException("गलत पासवर्ड। कृपया सही पासवर्ड दर्ज करें या एडमिन से रीसेट कराएँ।")
                )
            }

            // Auto-link Auth UID if the signed-in Google email matches this registered account
            val signedInEmail = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
            if (signedInEmail.isNotBlank() && signedInEmail == candidate.email.lowercase() && candidate.linkedAuthUid.isBlank()) {
                linkAuthUidIfNeeded(candidate, uid)
            }

            Result.success(candidate)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, COLLECTION)
            Result.failure(e)
        }
    }

    private suspend fun syncEmailAuthorizationInSettings(
        ownerId: String,
        email: String,
        role: StaffRole,
        existingRoleByEmail: Map<String, String>
    ) {
        val updatedRoleMap = existingRoleByEmail.toMutableMap().apply {
            put(email.lowercase(), role.name)
        }
        updateSettingsEmailDirectory(ownerId, updatedRoleMap)
    }

    private suspend fun updateSettingsEmailDirectory(
        ownerId: String,
        roleByEmail: Map<String, String>
    ) {
        runCatching {
            val cleanedMap = roleByEmail
                .entries
                .filter { it.key.isNotBlank() }
                .take(300)
                .associate { it.key.trim().lowercase() to it.value }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("school_settings").document(ownerId).update(
                    mapOf(
                        "authorizedEmails" to cleanedMap.keys.toList(),
                        "roleByEmail" to cleanedMap,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
        }
    }

    companion object {
        const val COLLECTION = "registered_users"
    }
}
