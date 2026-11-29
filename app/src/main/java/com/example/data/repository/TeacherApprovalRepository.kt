package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.auth.FirebaseAuthRoleService
import com.example.auth.RoleAssignmentSpec
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AccountStatus
import com.example.data.model.AppNotification
import com.example.data.model.AppNotificationType
import com.example.data.model.ApprovalCredentialsDispatch
import com.example.data.model.AuditLog
import com.example.data.model.AuditLogAction
import com.example.data.model.DEFAULT_SCHOOL_ID
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolDirectory
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.TeacherApprovalAssignment
import com.example.data.model.TeacherClassIdMapper
import com.example.data.model.TeacherRegistration
import com.example.util.PasswordSecurityHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

/**
 * Central repository powering:
 * 1) Shared School Directory (`school_directory/primary_school`) so every teacher & staff member
 *    connects to the SAME central production database without creating isolated empty workspaces.
 * 2) Secure Teacher Self-Registration (`teacher_registrations/{authUid}`) enforcing
 *    default `role = TEACHER` and `accountStatus = PENDING_APPROVAL`.
 * 3) Principal & Admin Approval Management (Approve + pre-assign classes/sections/subjects/role,
 *    Reject with reason, Activate/Deactivate, Delete registration, Reconsider).
 * 4) Persistent Database-Backed Notifications (`app_notifications`) for Principal/Admin & Teachers.
 * 5) Immutable Audit Trail (`audit_logs`) for every registration, approval, rejection, role/status change.
 */
class TeacherApprovalRepository(context: Context) {

    private val auth: FirebaseAuth = Firebase.auth
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )

    private val directoryCol get() = db.collection(COLLECTION_SCHOOL_DIRECTORY)
    private val registrationsCol get() = db.collection(COLLECTION_TEACHER_REGISTRATIONS)
    private val notificationsCol get() = db.collection(COLLECTION_APP_NOTIFICATIONS)
    private val auditLogsCol get() = db.collection(COLLECTION_AUDIT_LOGS)
    private val settingsCol get() = db.collection("school_settings")
    private val staffProfilesCol get() = db.collection("staff_profiles")
    private val classTeacherCol get() = db.collection("class_teacher_assignments")
    private val registeredUsersCol get() = db.collection(UserRegistrationRepository.COLLECTION)
    private val authRoleService = FirebaseAuthRoleService(db, auth)

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("लॉगिन आवश्यक है। (Sign-in required.)")

    // =========================================================================
    // 1. CENTRAL SCHOOL DIRECTORY (SINGLE SHARED DATABASE POINTER)
    // =========================================================================

    suspend fun getCentralSchoolDirectory(): SchoolDirectory? {
        return try {
            val snap = directoryCol.document(PRIMARY_SCHOOL_DOC_ID).get().await()
            if (snap.exists()) {
                snap.toObject(SchoolDirectory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun ensureCentralSchoolDirectory(
        ownerId: String,
        schoolName: String = SCHOOL_FULL_NAME_HI,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN,
        academicSession: String = "2026-27",
        schoolId: String = DEFAULT_SCHOOL_ID
    ): Result<SchoolDirectory> = runCatching {
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "School ownerId required" }
        val existing = getCentralSchoolDirectory()
        if (existing != null && existing.ownerId.isNotBlank()) {
            // Preserve existing central ownerId — NEVER overwrite with a different user!
            if (existing.ownerId == cleanOwner) {
                val updatePayload = mapOf(
                    "schoolId" to existing.schoolId.ifBlank { schoolId },
                    "ownerId" to existing.ownerId,
                    "schoolName" to schoolName.trim().ifBlank { SCHOOL_FULL_NAME_HI }.take(180),
                    "schoolNameEn" to schoolNameEn.trim().ifBlank { SCHOOL_FULL_NAME_EN }.take(180),
                    "academicSession" to academicSession.trim().ifBlank { "2026-27" }.take(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                directoryCol.document(PRIMARY_SCHOOL_DOC_ID).set(updatePayload).await()
            }
            return@runCatching existing
        }
        val payload = mapOf(
            "schoolId" to schoolId.trim().ifBlank { DEFAULT_SCHOOL_ID }.take(80),
            "ownerId" to cleanOwner,
            "schoolName" to schoolName.trim().ifBlank { SCHOOL_FULL_NAME_HI }.take(180),
            "schoolNameEn" to schoolNameEn.trim().ifBlank { SCHOOL_FULL_NAME_EN }.take(180),
            "academicSession" to academicSession.trim().ifBlank { "2026-27" }.take(30),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            directoryCol.document(PRIMARY_SCHOOL_DOC_ID).set(payload).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_SCHOOL_DIRECTORY/$PRIMARY_SCHOOL_DOC_ID")
        }
        SchoolDirectory(
            id = PRIMARY_SCHOOL_DOC_ID,
            schoolId = schoolId,
            ownerId = cleanOwner,
            schoolName = schoolName,
            schoolNameEn = schoolNameEn,
            academicSession = academicSession
        )
    }

    // =========================================================================
    // 2. TEACHER SELF-REGISTRATION (LOCKED ROLE = TEACHER, STATUS = PENDING_APPROVAL)
    // =========================================================================

    fun observeOwnRegistration(authUid: String): Flow<TeacherRegistration?> = flow {
        val uid = requireUserId()
        require(uid == authUid) { "Session mismatch" }
        emitAll(
            registrationsCol.document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            TeacherRegistration::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { emit(null) }
        )
    }

    suspend fun getOwnRegistration(authUid: String): TeacherRegistration? {
        return try {
            val snap = registrationsCol.document(authUid).get().await()
            if (snap.exists()) {
                snap.toObject(
                    TeacherRegistration::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun observeAllRegistrations(centralOwnerId: String): Flow<List<TeacherRegistration>> = flow {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            registrationsCol
                .whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TeacherRegistration::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.registeredAtMillis }
                }
                .catch { emit(emptyList()) }
        )
    }

    /**
     * Explicit Firestore compound query for the Principal's TeacherApprovalModule:
     * queries `teacher_registrations` where `ownerId == centralOwnerId` AND
     * `accountStatus == 'PENDING_APPROVAL'` in real time.
     * Errors propagate cleanly to the ViewModel for `UiState.Error` handling.
     */
    fun observePendingApprovalRegistrations(centralOwnerId: String): Flow<List<TeacherRegistration>> = flow {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            registrationsCol
                .whereEqualTo("ownerId", cleanOwner)
                .whereEqualTo("accountStatus", AccountStatus.PENDING_APPROVAL.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TeacherRegistration::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.registeredAtMillis }
                }
        )
    }

    /**
     * Submits a new teacher registration directly into the central school database.
     * Security invariants (also enforced server-side in `firestore.rules`):
     * - `role` is unconditionally forced to `"TEACHER"`.
     * - `accountStatus` is unconditionally forced to `"PENDING_APPROVAL"`.
     * - `password` is hashed with salted PBKDF2-SHA256 (never stored in plaintext).
     * - Immediately creates a persistent Principal/Admin notification in `app_notifications`.
     * - Appends an immutable entry in `audit_logs`.
     */
    suspend fun submitTeacherSelfRegistration(
        centralOwnerId: String,
        schoolId: String = DEFAULT_SCHOOL_ID,
        fullName: String,
        email: String,
        mobileNumber: String,
        password: String,
        designation: String,
        employeeId: String = "",
        requestedSubject: String = "",
        requestedClass: String = "",
        requestedSection: String = "",
        requestedClasses: List<String> = emptyList(),
        requestedSections: List<String> = emptyList(),
        requestedSubjects: List<String> = emptyList(),
        requestedAcademicSession: String = "2026-27",
        requestedIsClassTeacher: Boolean = false,
        requestedClassTeacherClass: String = "",
        requestedClassTeacherSection: String = "",
        requestedRole: StaffRole = StaffRole.TEACHER
    ): Result<TeacherRegistration> = runCatching {
        val uid = requireUserId()
        val safeRequestedRole = StaffRole.clampSelfRegisterableRole(requestedRole)
        val cleanOwner = centralOwnerId.trim()
        require(cleanOwner.isNotBlank()) {
            "केंद्रीय विद्यालय डेटाबेस नहीं मिला। कृपया प्राचार्य से संपर्क करें। (Central school not found.)"
        }
        val cleanName = fullName.trim()
        require(cleanName.length >= 2) { "कृपया पूरा नाम दर्ज करें। (Please enter full name.)" }

        val authEmail = auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val cleanEmail = email.trim().lowercase(Locale.ROOT).ifBlank { authEmail }
        require(cleanEmail.contains("@") && cleanEmail.length >= 5) {
            "कृपया मान्य ईमेल पता दर्ज करें। (Please enter a valid email address.)"
        }
        if (authEmail.isNotBlank() && cleanEmail != authEmail) {
            throw IllegalArgumentException(
                "सुरक्षा नियम: पंजीयन ईमेल आपके लॉगिन ईमेल ($authEmail) से मेल खाना चाहिए।"
            )
        }

        val cleanMobile = mobileNumber.trim().replace(Regex("[^0-9+]"), "")
        require(cleanMobile.length in 10..15) {
            "कृपया मान्य 10 अंकों का मोबाइल नंबर दर्ज करें। (Please enter a valid mobile number.)"
        }

        val passwordCheck = PasswordSecurityHelper.validatePasswordStrength(password)
        if (!passwordCheck.isValid) {
            throw IllegalArgumentException(passwordCheck.message)
        }

        if (requestedIsClassTeacher) {
            require(requestedClassTeacherClass.isNotBlank() && requestedClassTeacherSection.isNotBlank()) {
                "यदि आप कक्षा शिक्षक हैं, तो कृपया अपनी सटीक कक्षा और सेक्शन चुनें। (Please select exact Class & Section for Class Teacher role.)"
            }
        }

        val cleanDesignation = designation.trim().ifBlank { "Teacher" }
        val cleanReqClasses = requestedClasses.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            .ifEmpty { listOfNotNull(requestedClass.trim().takeIf { it.isNotBlank() }) }
        val cleanReqSections = requestedSections.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            .ifEmpty { listOfNotNull(requestedSection.trim().takeIf { it.isNotBlank() }) }
        val cleanReqSubjects = requestedSubjects.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            .ifEmpty {
                requestedSubject.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
            }
        val summaryClass = requestedClass.trim().ifBlank { cleanReqClasses.firstOrNull().orEmpty() }
        val summarySection = requestedSection.trim().ifBlank { cleanReqSections.firstOrNull().orEmpty() }
        val summarySubject = requestedSubject.trim().ifBlank { cleanReqSubjects.joinToString(", ") }
        val cleanSession = requestedAcademicSession.trim().ifBlank { "2026-27" }.take(30)
        val ctClass = if (requestedIsClassTeacher) requestedClassTeacherClass.trim().take(20) else ""
        val ctSection = if (requestedIsClassTeacher) requestedClassTeacherSection.trim().take(10) else ""

        val hashed = PasswordSecurityHelper.hashPassword(password)
        val nowMillis = System.currentTimeMillis()

        val payload = hashMapOf<String, Any>(
            "authUid" to uid,
            "ownerId" to cleanOwner,
            "schoolId" to schoolId.trim().ifBlank { DEFAULT_SCHOOL_ID }.take(80),
            "fullName" to cleanName.take(120),
            "email" to cleanEmail.take(150),
            "mobileNumber" to cleanMobile.take(20),
            "passwordSalt" to hashed.saltHex,
            "passwordHash" to hashed.hashHex,
            "designation" to cleanDesignation.take(80),
            "employeeId" to employeeId.trim().take(40),
            "requestedSubject" to summarySubject.take(120),
            "requestedClass" to summaryClass.take(20),
            "requestedSection" to summarySection.take(10),
            "requestedClasses" to cleanReqClasses.take(30),
            "requestedSections" to cleanReqSections.take(20),
            "requestedSubjects" to cleanReqSubjects.take(30),
            "requestedAcademicSession" to cleanSession,
            "requestedIsClassTeacher" to requestedIsClassTeacher,
            "requestedClassTeacherClass" to ctClass,
            "requestedClassTeacherSection" to ctSection,
            "requestedRole" to safeRequestedRole.name,
            "role" to safeRequestedRole.name, // Clamped strictly to non-privileged roles; Principal/Admin approves final role
            "accountStatus" to AccountStatus.PENDING_APPROVAL.name, // LOCKED: always PENDING_APPROVAL until Principal/Admin approves
            "assignedClasses" to emptyList<String>(),
            "assignedSections" to emptyList<String>(),
            "class_ids" to emptyList<String>(),
            "section_ids" to emptyList<String>(),
            "assignedSubjects" to emptyList<String>(),
            "isClassTeacher" to false,
            "classTeacherClass" to "",
            "classTeacherSection" to "",
            "responsibilities" to "",
            "canMarkAttendance" to false,
            "canAccessStudents" to false,
            "rejectionReason" to "",
            "approvedByUid" to "",
            "approvedByName" to "",
            "approvedAtMillis" to 0L,
            "registeredAtMillis" to nowMillis,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        // Check if a prior registration document already exists (e.g., deleted/revoked/rejected/inactive user
        // re-registering). If so, call update() preserving createdAt so Firestore security rules allow re-submission!
        val existingDoc = runCatching { registrationsCol.document(uid).get().await() }.getOrNull()
        try {
            if (existingDoc != null && existingDoc.exists()) {
                val updatePayload = HashMap(payload).apply { remove("createdAt") }
                registrationsCol.document(uid).update(updatePayload).await()
            } else {
                registrationsCol.document(uid).set(payload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_TEACHER_REGISTRATIONS/$uid")
            throw e
        }

        // Immediately create persistent Principal & Admin notification (1:1 parity with firestore.rules)
        val notifId = "reg_${uid}_${nowMillis}"
        val subjectNote = summarySubject.ifBlank { "Not specified" }
        val ctNote = if (requestedIsClassTeacher) " | Class Teacher Request: $ctClass-$ctSection" else " | Role: ${safeRequestedRole.englishLabel}"
        val classesNote = if (cleanReqClasses.isNotEmpty()) " | Classes: ${cleanReqClasses.joinToString(",")}" else ""
        val notifPayload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "targetAudience" to "ADMIN_PRINCIPAL",
            "targetUid" to "",
            "type" to AppNotificationType.NEW_TEACHER_REGISTRATION.name,
            "title" to "New Teacher Registration Pending Approval",
            "message" to "नया शिक्षक पंजीयन अनुमोदन हेतु लंबित है: $cleanName ($cleanDesignation) | विषय: $subjectNote$classesNote$ctNote | मोबाइल: $cleanMobile",
            "applicantUid" to uid,
            "applicantName" to cleanName.take(120),
            "applicantEmail" to cleanEmail.take(150),
            "applicantMobile" to cleanMobile.take(20),
            "applicantDesignation" to cleanDesignation.take(80),
            "applicantSubject" to summarySubject.take(80),
            "registrationStatus" to AccountStatus.PENDING_APPROVAL.name,
            "actorUid" to uid,
            "actorName" to cleanName.take(120),
            "readByUids" to emptyList<String>(),
            "isRead" to false,
            "createdAtMillis" to nowMillis,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching { notificationsCol.document(notifId).set(notifPayload).await() }

        // Append immutable audit log
        appendAuditLog(
            ownerId = cleanOwner,
            action = AuditLogAction.TEACHER_REGISTERED,
            actorUid = uid,
            actorName = cleanName,
            actorRole = StaffRole.TEACHER,
            targetUid = uid,
            targetName = cleanName,
            targetEmail = cleanEmail,
            details = "Self-registered as Teacher ($cleanDesignation, classes=${cleanReqClasses.joinToString(",")}, classTeacher=$requestedIsClassTeacher $ctClass-$ctSection), status=PENDING_APPROVAL"
        )

        TeacherRegistration(
            id = uid,
            authUid = uid,
            ownerId = cleanOwner,
            schoolId = schoolId,
            fullName = cleanName,
            email = cleanEmail,
            mobileNumber = cleanMobile,
            passwordSalt = hashed.saltHex,
            passwordHash = hashed.hashHex,
            designation = cleanDesignation,
            employeeId = employeeId.trim(),
            requestedSubject = summarySubject,
            requestedClass = summaryClass,
            requestedSection = summarySection,
            requestedClasses = cleanReqClasses,
            requestedSections = cleanReqSections,
            requestedSubjects = cleanReqSubjects,
            requestedAcademicSession = cleanSession,
            requestedIsClassTeacher = requestedIsClassTeacher,
            requestedClassTeacherClass = ctClass,
            requestedClassTeacherSection = ctSection,
            requestedRole = safeRequestedRole.name,
            role = safeRequestedRole.name,
            accountStatus = AccountStatus.PENDING_APPROVAL.name,
            registeredAtMillis = nowMillis
        )
    }

    // =========================================================================
    // 3. PRINCIPAL / ADMIN APPROVAL, REJECTION, ACTIVATION & ASSIGNMENT ACTIONS
    // =========================================================================

    suspend fun approveTeacherRegistration(
        registration: TeacherRegistration,
        assignment: TeacherApprovalAssignment,
        approverName: String,
        approverRole: StaffRole
    ): Result<ApprovalCredentialsDispatch> = runCatching {
        val approverUid = requireUserId()
        require(approverRole.isAdminOrPrincipal) {
            "केवल प्राचार्य या एडमिन ही शिक्षक पंजीयन स्वीकृत कर सकते हैं।"
        }
        val targetUid = registration.resolvedUid
        val ownerId = registration.ownerId.trim()
        require(targetUid.isNotBlank() && ownerId.isNotBlank()) { "अमान्य पंजीयन रिकॉर्ड।" }

        val cleanClasses = assignment.resolvedClasses.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val cleanSections = assignment.resolvedSections.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val cleanClassIds = assignment.resolvedClassIds.ifEmpty { TeacherClassIdMapper.toClassIds(cleanClasses) }
        val cleanSectionIds = assignment.resolvedSectionIds.ifEmpty { TeacherClassIdMapper.toSectionIds(cleanSections) }
        val cleanSubjects = assignment.assignedSubjects.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val primaryClass = assignment.classTeacherClass.trim().ifBlank { cleanClasses.firstOrNull().orEmpty() }
        val primarySection = assignment.classTeacherSection.trim().ifBlank { cleanSections.firstOrNull().orEmpty() }
        val cleanRole = assignment.role
        val nowMillis = System.currentTimeMillis()
        val cleanApproverName = approverName.trim().ifBlank { approverRole.englishLabel }.take(100)

        // Issue a fresh, cryptographically random temporary login password on first approval
        // or when Principal explicitly requests credential reset. Plaintext stays strictly in memory.
        val shouldIssueNewPassword = (registration.statusEnum != AccountStatus.APPROVED) ||
            assignment.resetAndEmailCredentials ||
            registration.passwordSalt.isBlank() ||
            registration.passwordHash.isBlank()
        val issuedTempPassword = if (shouldIssueNewPassword) {
            PasswordSecurityHelper.generateSecurePassword(10)
        } else {
            ""
        }
        val effectiveSalt: String
        val effectiveHash: String
        if (shouldIssueNewPassword) {
            val hashed = PasswordSecurityHelper.hashPassword(issuedTempPassword)
            effectiveSalt = hashed.saltHex
            effectiveHash = hashed.hashHex
        } else {
            effectiveSalt = registration.passwordSalt
            effectiveHash = registration.passwordHash
        }

        // 1) Update teacher_registrations/{targetUid} -> APPROVED + class_ids / section_ids mappings
        val regUpdate = mutableMapOf<String, Any>(
            "role" to cleanRole.name,
            "accountStatus" to AccountStatus.APPROVED.name,
            "assignedClasses" to cleanClasses,
            "assignedSections" to cleanSections,
            "class_ids" to cleanClassIds,
            "section_ids" to cleanSectionIds,
            "assignedSubjects" to cleanSubjects,
            "isClassTeacher" to assignment.isClassTeacher,
            "classTeacherClass" to primaryClass.take(20),
            "classTeacherSection" to primarySection.take(10),
            "responsibilities" to assignment.responsibilities.trim().take(250),
            "canMarkAttendance" to assignment.canMarkAttendance,
            "canAccessStudents" to assignment.canAccessStudents,
            "rejectionReason" to "",
            "approvedByUid" to approverUid,
            "approvedByName" to cleanApproverName,
            "approvedAtMillis" to nowMillis,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (shouldIssueNewPassword) {
            regUpdate["passwordSalt"] = effectiveSalt
            regUpdate["passwordHash"] = effectiveHash
        }
        try {
            registrationsCol.document(targetUid).update(regUpdate).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_TEACHER_REGISTRATIONS/$targetUid")
        }

        // 2) Grant access to the SAME central school_settings/{ownerId}
        val settingsRef = settingsCol.document(ownerId)
        val settingsSnap = settingsRef.get().await()
        if (settingsSnap.exists()) {
            @Suppress("UNCHECKED_CAST")
            val existingUids = (settingsSnap.get("authorizedUids") as? List<String>).orEmpty()
            @Suppress("UNCHECKED_CAST")
            val existingEmails = (settingsSnap.get("authorizedEmails") as? List<String>).orEmpty()
            @Suppress("UNCHECKED_CAST")
            val existingRoleByUid = (settingsSnap.get("roleByUid") as? Map<String, String>).orEmpty().toMutableMap()
            @Suppress("UNCHECKED_CAST")
            val existingRoleByEmail = (settingsSnap.get("roleByEmail") as? Map<String, String>).orEmpty().toMutableMap()

            val updatedUids = (existingUids + ownerId + targetUid).filter { it.isNotBlank() }.distinct().take(300)
            val cleanEmail = registration.email.trim().lowercase(Locale.ROOT)
            val updatedEmails = if (cleanEmail.isNotBlank()) {
                (existingEmails.map { it.lowercase(Locale.ROOT) } + cleanEmail).distinct().take(300)
            } else {
                existingEmails
            }
            existingRoleByUid[targetUid] = cleanRole.name
            if (cleanEmail.isNotBlank()) {
                existingRoleByEmail[cleanEmail] = cleanRole.name
            }

            settingsRef.update(
                mapOf(
                    "authorizedUids" to updatedUids,
                    "authorizedEmails" to updatedEmails,
                    "roleByUid" to existingRoleByUid,
                    "roleByEmail" to existingRoleByEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // 3) Create or update central staff_profiles/{targetUid} bound to central ownerId
        val staffRef = staffProfilesCol.document(targetUid)
        val existingStaffSnap = staffRef.get().await()
        val fallbackUniqueId = StaffProfile.generateUniqueId(cleanRole, targetUid)
        val existingUniqueRaw = existingStaffSnap.getString("staffUniqueId")?.trim().orEmpty()
        val normalizedExistingId = PasswordSecurityHelper.normalizeUserId(existingUniqueRaw)
        val uniqueId = if (PasswordSecurityHelper.isValidUserId(normalizedExistingId)) {
            normalizedExistingId
        } else {
            fallbackUniqueId
        }
        if (existingStaffSnap.exists()) {
            staffRef.update(
                mapOf(
                    "ownerId" to ownerId,
                    "staffUniqueId" to uniqueId,
                    "displayName" to registration.fullName.trim().take(100),
                    "role" to cleanRole.name,
                    "designation" to registration.designation.trim().take(80),
                    "assignedClass" to primaryClass.take(20),
                    "assignedSection" to primarySection.take(10),
                    "classTeacherClass" to if (assignment.isClassTeacher) primaryClass.take(20) else "",
                    "classTeacherSection" to if (assignment.isClassTeacher) primarySection.take(10) else "",
                    "mobileNumber" to registration.mobileNumber.trim().take(20),
                    "accountStatus" to AccountStatus.APPROVED.name,
                    "employeeId" to registration.employeeId.trim().take(40),
                    "assignedClasses" to cleanClasses,
                    "assignedSections" to cleanSections,
                    "class_ids" to cleanClassIds,
                    "section_ids" to cleanSectionIds,
                    "assignedSubjects" to cleanSubjects,
                    "responsibilities" to assignment.responsibilities.trim().take(250),
                    "canMarkAttendance" to assignment.canMarkAttendance,
                    "canAccessStudents" to assignment.canAccessStudents,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val staffPayload = hashMapOf<String, Any>(
                "userId" to targetUid,
                "ownerId" to ownerId,
                "staffUniqueId" to uniqueId,
                "displayName" to registration.fullName.trim().take(100),
                "email" to registration.email.trim().lowercase(Locale.ROOT).take(150),
                "role" to cleanRole.name,
                "designation" to registration.designation.trim().take(80),
                "assignedClass" to primaryClass.take(20),
                "assignedSection" to primarySection.take(10),
                "classTeacherClass" to if (assignment.isClassTeacher) primaryClass.take(20) else "",
                "classTeacherSection" to if (assignment.isClassTeacher) primarySection.take(10) else "",
                "dateOfBirth" to "",
                "mobileNumber" to registration.mobileNumber.trim().take(20),
                "photoBase64" to "",
                "accountStatus" to AccountStatus.APPROVED.name,
                "employeeId" to registration.employeeId.trim().take(40),
                "assignedClasses" to cleanClasses,
                "assignedSections" to cleanSections,
                "class_ids" to cleanClassIds,
                "section_ids" to cleanSectionIds,
                "assignedSubjects" to cleanSubjects,
                "responsibilities" to assignment.responsibilities.trim().take(250),
                "canMarkAttendance" to assignment.canMarkAttendance,
                "canAccessStudents" to assignment.canAccessStudents,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            staffRef.set(staffPayload).await()
        }

        // 3.2) Sync authoritative /users/{targetUid} role & assignment doc for backend Firestore Security Rules
        runCatching {
            authRoleService.assignUserRoleAndAssignments(
                ownerId = ownerId,
                targetUid = targetUid,
                targetEmail = registration.email,
                targetDisplayName = registration.fullName,
                spec = RoleAssignmentSpec(
                    role = cleanRole,
                    accountStatus = AccountStatus.APPROVED,
                    isClassTeacher = assignment.isClassTeacher,
                    classTeacherClass = if (assignment.isClassTeacher) primaryClass else "",
                    classTeacherSection = if (assignment.isClassTeacher) primarySection else "",
                    assignedClasses = cleanClasses,
                    assignedSections = cleanSections,
                    canMarkClassAttendance = assignment.canMarkAttendance || assignment.isClassTeacher || cleanRole.isAdminOrPrincipal,
                    canMarkBusAttendance = cleanRole.isAdminOrPrincipal || cleanRole.isTransportCrew
                )
            )
        }

        // 3.5) Provision/sync login credentials in `registered_users/{uniqueId}` so the teacher
        // can log in immediately using the emailed User ID + temporary password (stored hashed only).
        val cleanEmailLower = registration.email.trim().lowercase(Locale.ROOT).take(150)
        val regUserRef = registeredUsersCol.document(uniqueId)
        val existingRegUserSnap = runCatching { regUserRef.get().await() }.getOrNull()
        if (existingRegUserSnap?.exists() == true) {
            val regUserUpdate = mutableMapOf<String, Any>(
                "fullName" to registration.fullName.trim().take(120),
                "email" to cleanEmailLower,
                "mobileNumber" to registration.mobileNumber.trim().take(20),
                "role" to cleanRole.name,
                "designation" to registration.designation.trim().take(80),
                "assignedClass" to primaryClass.take(20),
                "assignedSection" to primarySection.take(10),
                "linkedAuthUid" to targetUid,
                "active" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (shouldIssueNewPassword) {
                regUserUpdate["passwordSalt"] = effectiveSalt
                regUserUpdate["passwordHash"] = effectiveHash
            }
            runCatching { regUserRef.update(regUserUpdate).await() }
        } else {
            val regUserPayload = hashMapOf<String, Any>(
                "userId" to uniqueId,
                "ownerId" to ownerId,
                "fullName" to registration.fullName.trim().take(120),
                "email" to cleanEmailLower,
                "mobileNumber" to registration.mobileNumber.trim().take(20),
                "role" to cleanRole.name,
                "designation" to registration.designation.trim().take(80),
                "assignedClass" to primaryClass.take(20),
                "assignedSection" to primarySection.take(10),
                "busRouteNo" to "",
                "passwordSalt" to effectiveSalt,
                "passwordHash" to effectiveHash,
                "linkedAuthUid" to targetUid,
                "active" to true,
                "createdByUid" to approverUid,
                "createdByName" to cleanApproverName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching { regUserRef.set(regUserPayload).await() }
        }

        // 4) If Class Teacher responsibility was selected, sync into class_teacher_assignments
        if (assignment.isClassTeacher && primaryClass.isNotBlank()) {
            val sec = primarySection.ifBlank { "A" }
            val assignDocId = "${ownerId}_${primaryClass}_${sec}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            val existingAssign = runCatching { classTeacherCol.document(assignDocId).get().await() }.getOrNull()
            val assignPayload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "authorizedUids" to listOf(ownerId, targetUid).distinct(),
                "className" to primaryClass.take(20),
                "section" to sec.take(10),
                "teacherUserId" to uniqueId,
                "teacherAuthUid" to targetUid,
                "teacherName" to registration.fullName.trim().take(120),
                "teacherEmail" to cleanEmailLower,
                "teacherMobile" to registration.mobileNumber.trim().take(20),
                "active" to true,
                "assignedByUid" to approverUid,
                "assignedByName" to cleanApproverName,
                "createdAt" to (existingAssign?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching { classTeacherCol.document(assignDocId).set(assignPayload).await() }
        }

        // 5) Notify the approved teacher in `app_notifications` (NEVER store plaintext password in DB!)
        val classesLabel = if (cleanClasses.isEmpty()) "School Assigned" else cleanClasses.joinToString(", ")
        val notifPayload = hashMapOf<String, Any>(
            "ownerId" to ownerId,
            "targetAudience" to "USER",
            "targetUid" to targetUid,
            "type" to AppNotificationType.TEACHER_APPROVED.name,
            "title" to "Account Approved / आपका खाता स्वीकृत हो गया है",
            "message" to "बधाई हो ${registration.fullName}! आपका खाता $cleanApproverName द्वारा स्वीकृत कर दिया गया है। User ID: $uniqueId | भूमिका: ${cleanRole.englishLabel} | कक्षाएं: $classesLabel। लॉगिन विवरण आपके ईमेल पर भेजा जा रहा है।",
            "applicantUid" to targetUid,
            "applicantName" to registration.fullName.trim().take(120),
            "applicantEmail" to registration.email.trim().take(150),
            "applicantMobile" to registration.mobileNumber.trim().take(20),
            "applicantDesignation" to registration.designation.trim().take(80),
            "applicantSubject" to cleanSubjects.joinToString(", ").take(80),
            "registrationStatus" to AccountStatus.APPROVED.name,
            "actorUid" to approverUid,
            "actorName" to cleanApproverName,
            "readByUids" to emptyList<String>(),
            "isRead" to false,
            "createdAtMillis" to nowMillis,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching { notificationsCol.document("apr_${targetUid}_${nowMillis}").set(notifPayload).await() }

        // 6) Mark pending admin registration notification(s) updated with APPROVED status
        syncAdminNotificationsStatus(ownerId, targetUid, AccountStatus.APPROVED.name)

        // 7) Write immutable audit log (NEVER log plaintext password!)
        appendAuditLog(
            ownerId = ownerId,
            action = AuditLogAction.TEACHER_APPROVED,
            actorUid = approverUid,
            actorName = cleanApproverName,
            actorRole = approverRole,
            targetUid = targetUid,
            targetName = registration.fullName,
            targetEmail = registration.email,
            details = "Approved as ${cleanRole.name} (userId=$uniqueId); class_ids=${cleanClassIds.joinToString(",")}; section_ids=${cleanSectionIds.joinToString(",")}; credentialsIssued=$shouldIssueNewPassword"
        )

        ApprovalCredentialsDispatch(
            recipientName = registration.fullName.trim(),
            recipientEmail = cleanEmailLower,
            recipientMobile = registration.mobileNumber.trim(),
            userId = uniqueId,
            temporaryPassword = issuedTempPassword,
            roleLabel = cleanRole.englishLabel,
            assignedClasses = cleanClasses,
            assignedSections = cleanSections,
            classIds = cleanClassIds,
            sectionIds = cleanSectionIds,
            isNewlyIssuedCredentials = shouldIssueNewPassword
        )
    }

    suspend fun rejectTeacherRegistration(
        registration: TeacherRegistration,
        reason: String,
        reviewerName: String,
        reviewerRole: StaffRole
    ): Result<Unit> = runCatching {
        val reviewerUid = requireUserId()
        require(reviewerRole.isAdminOrPrincipal) {
            "केवल प्राचार्य या एडमिन ही पंजीयन अस्वीकृत कर सकते हैं।"
        }
        val targetUid = registration.resolvedUid
        val ownerId = registration.ownerId.trim()
        val cleanReason = reason.trim().ifBlank { "Principal/Admin verification not approved." }.take(300)
        val cleanReviewer = reviewerName.trim().ifBlank { reviewerRole.englishLabel }.take(100)
        val nowMillis = System.currentTimeMillis()

        registrationsCol.document(targetUid).update(
            mapOf(
                "accountStatus" to AccountStatus.REJECTED.name,
                "rejectionReason" to cleanReason,
                "canMarkAttendance" to false,
                "canAccessStudents" to false,
                "approvedByUid" to reviewerUid,
                "approvedByName" to cleanReviewer,
                "approvedAtMillis" to nowMillis,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        // Revoke access from central school_settings & staff_profiles if previously granted
        revokeSchoolAccess(ownerId, targetUid, registration.email, AccountStatus.REJECTED)

        // Notify applicant (1:1 parity with firestore.rules)
        val notifPayload = hashMapOf<String, Any>(
            "ownerId" to ownerId,
            "targetAudience" to "USER",
            "targetUid" to targetUid,
            "type" to AppNotificationType.TEACHER_REJECTED.name,
            "title" to "Registration Rejected / पंजीयन अस्वीकृत",
            "message" to "आपका शिक्षक पंजीयन अस्वीकृत कर दिया गया है। कारण: $cleanReason। अधिक जानकारी हेतु विद्यालय प्राचार्य से संपर्क करें।",
            "applicantUid" to targetUid,
            "applicantName" to registration.fullName.trim().take(120),
            "applicantEmail" to registration.email.trim().take(150),
            "applicantMobile" to registration.mobileNumber.trim().take(20),
            "applicantDesignation" to registration.designation.trim().take(80),
            "applicantSubject" to registration.requestedSubject.trim().take(80),
            "registrationStatus" to AccountStatus.REJECTED.name,
            "actorUid" to reviewerUid,
            "actorName" to cleanReviewer,
            "readByUids" to emptyList<String>(),
            "isRead" to false,
            "createdAtMillis" to nowMillis,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching { notificationsCol.document("rej_${targetUid}_${nowMillis}").set(notifPayload).await() }

        syncAdminNotificationsStatus(ownerId, targetUid, AccountStatus.REJECTED.name)

        appendAuditLog(
            ownerId = ownerId,
            action = AuditLogAction.TEACHER_REJECTED,
            actorUid = reviewerUid,
            actorName = cleanReviewer,
            actorRole = reviewerRole,
            targetUid = targetUid,
            targetName = registration.fullName,
            targetEmail = registration.email,
            details = "Rejected registration. Reason: $cleanReason"
        )
    }

    suspend fun setTeacherActiveState(
        registration: TeacherRegistration,
        active: Boolean,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val actorUid = requireUserId()
        require(actorRole.isAdminOrPrincipal) { "केवल प्राचार्य या एडमिन खाता सक्रिय/निष्क्रिय कर सकते हैं।" }
        val targetUid = registration.resolvedUid
        val ownerId = registration.ownerId.trim()
        val newStatus = if (active) AccountStatus.APPROVED else AccountStatus.INACTIVE

        if (active) {
            // Re-approve with existing assignments
            approveTeacherRegistration(
                registration = registration,
                assignment = TeacherApprovalAssignment(
                    role = registration.staffRole,
                    assignedClasses = registration.assignedClasses,
                    assignedSections = registration.assignedSections,
                    classIds = registration.resolvedClassIds,
                    sectionIds = registration.resolvedSectionIds,
                    assignedSubjects = registration.assignedSubjects,
                    isClassTeacher = registration.isClassTeacher,
                    classTeacherClass = registration.classTeacherClass,
                    classTeacherSection = registration.classTeacherSection,
                    responsibilities = registration.responsibilities,
                    canMarkAttendance = registration.canMarkAttendance,
                    canAccessStudents = registration.canAccessStudents
                ),
                approverName = actorName,
                approverRole = actorRole
            ).getOrThrow()
            appendAuditLog(
                ownerId = ownerId,
                action = AuditLogAction.TEACHER_REACTIVATED,
                actorUid = actorUid,
                actorName = actorName,
                actorRole = actorRole,
                targetUid = targetUid,
                targetName = registration.fullName,
                targetEmail = registration.email,
                details = "Account reactivated"
            )
        } else {
            registrationsCol.document(targetUid).update(
                mapOf(
                    "accountStatus" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            revokeSchoolAccess(ownerId, targetUid, registration.email, AccountStatus.INACTIVE)
            appendAuditLog(
                ownerId = ownerId,
                action = AuditLogAction.TEACHER_DEACTIVATED,
                actorUid = actorUid,
                actorName = actorName,
                actorRole = actorRole,
                targetUid = targetUid,
                targetName = registration.fullName,
                targetEmail = registration.email,
                details = "Account deactivated by Principal/Admin"
            )
        }
    }

    suspend fun deleteTeacherRegistration(
        registration: TeacherRegistration,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val actorUid = requireUserId()
        require(actorRole.isAdminOrPrincipal) { "केवल प्राचार्य या एडमिन पंजीयन हटा सकते हैं।" }
        val targetUid = registration.resolvedUid
        val ownerId = registration.ownerId.trim()

        revokeSchoolAccess(ownerId, targetUid, registration.email, AccountStatus.INACTIVE)
        registrationsCol.document(targetUid).delete().await()

        appendAuditLog(
            ownerId = ownerId,
            action = AuditLogAction.TEACHER_DELETED,
            actorUid = actorUid,
            actorName = actorName,
            actorRole = actorRole,
            targetUid = targetUid,
            targetName = registration.fullName,
            targetEmail = registration.email,
            details = "Registration record deleted"
        )
    }

    suspend fun changeOwnTeacherPassword(
        currentPassword: String,
        newPassword: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val regSnap = registrationsCol.document(uid).get().await()
        require(regSnap.exists()) { "पंजीयन रिकॉर्ड नहीं मिला। (Registration record not found.)" }
        val reg = regSnap.toObject(TeacherRegistration::class.java)
            ?: throw IllegalStateException("पंजीयन रिकॉर्ड पढ़ने में त्रुटि।")

        val validCurrent = PasswordSecurityHelper.verifyPassword(
            plainPassword = currentPassword,
            saltHex = reg.passwordSalt,
            expectedHashHex = reg.passwordHash
        )
        require(validCurrent) { "वर्तमान पासवर्ड गलत है। (Current password is incorrect.)" }

        val pwCheck = PasswordSecurityHelper.validatePasswordStrength(newPassword)
        if (!pwCheck.isValid) throw IllegalArgumentException(pwCheck.message)

        val hashed = PasswordSecurityHelper.hashPassword(newPassword)
        registrationsCol.document(uid).update(
            mapOf(
                "passwordSalt" to hashed.saltHex,
                "passwordHash" to hashed.hashHex,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        // Keep linked registered_users credential hash in sync so User ID login uses the new password
        runCatching {
            val linkedDocs = registeredUsersCol
                .whereEqualTo("linkedAuthUid", uid)
                .get()
                .await()
            for (doc in linkedDocs.documents) {
                doc.reference.update(
                    mapOf(
                        "linkedAuthUid" to uid,
                        "passwordSalt" to hashed.saltHex,
                        "passwordHash" to hashed.hashHex,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

        appendAuditLog(
            ownerId = reg.ownerId,
            action = AuditLogAction.PASSWORD_CHANGED,
            actorUid = uid,
            actorName = reg.fullName,
            actorRole = reg.staffRole,
            targetUid = uid,
            targetName = reg.fullName,
            targetEmail = reg.email,
            details = "Teacher changed own account password"
        )
    }

    suspend fun updateAdminNotificationEmails(
        ownerId: String,
        emails: List<String>,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val actorUid = requireUserId()
        require(actorRole.isAdminOrPrincipal) { "केवल प्राचार्य या एडमिन सूचना ईमेल सेटिंग बदल सकते हैं।" }
        val cleanEmails = emails
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.contains("@") && it.length >= 5 }
            .distinct()
            .take(20)
        settingsCol.document(ownerId).update(
            mapOf(
                "adminNotificationEmails" to cleanEmails,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        appendAuditLog(
            ownerId = ownerId,
            action = AuditLogAction.PERMISSIONS_UPDATED,
            actorUid = actorUid,
            actorName = actorName,
            actorRole = actorRole,
            targetUid = ownerId,
            targetName = "Notification Emails",
            targetEmail = cleanEmails.joinToString(", "),
            details = "Updated admin notification recipient emails (${cleanEmails.size} addresses)"
        )
    }

    // =========================================================================
    // 4. PERSISTENT DATABASE-BACKED NOTIFICATIONS & AUDIT LOGS
    // =========================================================================

    fun observeAdminNotifications(centralOwnerId: String): Flow<List<AppNotification>> = flow {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            notificationsCol
                .whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AppNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter {
                        it.targetAudience == "ADMIN_PRINCIPAL" ||
                            it.targetAudience == "ADMINS" ||
                            it.targetAudience == "APPROVED_STAFF"
                    }.sortedByDescending { it.createdAtMillis }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeStaffBroadcastNotifications(centralOwnerId: String): Flow<List<AppNotification>> = flow {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            notificationsCol
                .whereEqualTo("ownerId", cleanOwner)
                .whereEqualTo("targetAudience", "APPROVED_STAFF")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AppNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAtMillis }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeUserNotifications(authUid: String): Flow<List<AppNotification>> = flow {
        val cleanUid = authUid.trim()
        if (cleanUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            notificationsCol
                .whereEqualTo("targetUid", cleanUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AppNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAtMillis }
                }
                .catch { emit(emptyList()) }
        )
    }

    suspend fun markNotificationRead(notification: AppNotification, readerUid: String): Result<Unit> =
        runCatching {
            val cleanId = notification.id.trim()
            val cleanUid = readerUid.trim()
            if (cleanId.isBlank() || cleanUid.isBlank()) return@runCatching
            if (cleanUid in notification.readByUids && (notification.targetAudience != "USER" || notification.readFlag)) {
                return@runCatching
            }
            val updated = (notification.readByUids + cleanUid).distinct().take(100)
            val updates = mutableMapOf<String, Any>(
                "readByUids" to updated,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (notification.targetAudience == "USER") {
                updates["isRead"] = true
            }
            notificationsCol.document(cleanId).update(updates).await()
        }

    suspend fun deleteNotification(notificationId: String): Result<Unit> = runCatching {
        if (notificationId.isBlank()) return@runCatching
        notificationsCol.document(notificationId).delete().await()
    }

    fun observeAuditLogs(centralOwnerId: String): Flow<List<AuditLog>> = flow {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            auditLogsCol
                .whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AuditLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.timestampMillis }.take(150)
                }
                .catch { emit(emptyList()) }
        )
    }

    // =========================================================================
    // INTERNAL HELPERS
    // =========================================================================

    private suspend fun revokeSchoolAccess(
        ownerId: String,
        targetUid: String,
        targetEmail: String,
        newStatus: AccountStatus
    ) {
        // Remove from school_settings authorizedUids & authorizedEmails (never remove ownerId itself!)
        if (targetUid != ownerId) {
            runCatching {
                val settingsRef = settingsCol.document(ownerId)
                val snap = settingsRef.get().await()
                if (snap.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val uids = (snap.get("authorizedUids") as? List<String>).orEmpty()
                        .filter { it != targetUid }
                    val cleanEmail = targetEmail.trim().lowercase(Locale.ROOT)
                    @Suppress("UNCHECKED_CAST")
                    val emails = (snap.get("authorizedEmails") as? List<String>).orEmpty()
                        .filter { !it.equals(cleanEmail, ignoreCase = true) }
                    @Suppress("UNCHECKED_CAST")
                    val roleByUid = (snap.get("roleByUid") as? Map<String, String>).orEmpty().toMutableMap()
                    roleByUid.remove(targetUid)
                    @Suppress("UNCHECKED_CAST")
                    val roleByEmail = (snap.get("roleByEmail") as? Map<String, String>).orEmpty().toMutableMap()
                    if (cleanEmail.isNotBlank()) roleByEmail.remove(cleanEmail)

                    settingsRef.update(
                        mapOf(
                            "authorizedUids" to (uids + ownerId).distinct(),
                            "authorizedEmails" to emails,
                            "roleByUid" to roleByUid,
                            "roleByEmail" to roleByEmail,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
        // Mark staff_profiles/{targetUid} with new status so even cached profiles know it's not APPROVED
        runCatching {
            val staffSnap = staffProfilesCol.document(targetUid).get().await()
            if (staffSnap.exists()) {
                staffProfilesCol.document(targetUid).update(
                    mapOf(
                        "accountStatus" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
        // Sync revoked status to /users/{targetUid} so backend security rules immediately deny attendance writes
        runCatching {
            authRoleService.updateUserAccountStatus(ownerId, targetUid, newStatus)
        }
        // Deactivate any linked registered_users credential record (match by linkedAuthUid OR email)
        runCatching {
            val linkedRegUsers = registeredUsersCol
                .whereEqualTo("linkedAuthUid", targetUid)
                .get()
                .await()
            val cleanEmail = targetEmail.trim().lowercase(Locale.ROOT)
            val emailRegUsers = if (cleanEmail.isNotBlank()) {
                runCatching {
                    registeredUsersCol
                        .whereEqualTo("ownerId", ownerId)
                        .whereEqualTo("email", cleanEmail)
                        .get()
                        .await()
                        .documents
                }.getOrDefault(emptyList())
            } else emptyList()
            val allMatchedDocs = (linkedRegUsers.documents + emailRegUsers).distinctBy { it.id }
            for (doc in allMatchedDocs) {
                doc.reference.update(
                    mapOf(
                        "active" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    private suspend fun syncAdminNotificationsStatus(
        ownerId: String,
        registrationUid: String,
        newStatus: String
    ) {
        runCatching {
            val snap = notificationsCol
                .whereEqualTo("ownerId", ownerId)
                .whereEqualTo("applicantUid", registrationUid)
                .get()
                .await()
            for (doc in snap.documents) {
                val audience = doc.getString("targetAudience")
                if (audience == "ADMIN_PRINCIPAL" || audience == "ADMINS") {
                    doc.reference.update(
                        mapOf(
                            "registrationStatus" to newStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
    }

    private suspend fun appendAuditLog(
        ownerId: String,
        action: AuditLogAction,
        actorUid: String,
        actorName: String,
        actorRole: StaffRole,
        targetUid: String,
        targetName: String,
        targetEmail: String,
        details: String
    ) {
        val nowMillis = System.currentTimeMillis()
        val payload = hashMapOf<String, Any>(
            "ownerId" to ownerId.trim(),
            "action" to action.name,
            "actorUid" to actorUid.trim(),
            "actorName" to actorName.trim().take(100),
            "actorRole" to actorRole.name,
            "targetUid" to targetUid.trim(),
            "targetName" to targetName.trim().take(120),
            "targetEmail" to targetEmail.trim().lowercase(Locale.ROOT).take(150),
            "details" to details.trim().take(400),
            "timestampMillis" to nowMillis,
            "createdAt" to FieldValue.serverTimestamp()
        )
        runCatching { auditLogsCol.add(payload).await() }
    }

    companion object {
        const val COLLECTION_SCHOOL_DIRECTORY = "school_directory"
        const val PRIMARY_SCHOOL_DOC_ID = "primary_school"
        const val COLLECTION_TEACHER_REGISTRATIONS = "teacher_registrations"
        const val COLLECTION_APP_NOTIFICATIONS = "app_notifications"
        const val COLLECTION_AUDIT_LOGS = "audit_logs"
    }
}
