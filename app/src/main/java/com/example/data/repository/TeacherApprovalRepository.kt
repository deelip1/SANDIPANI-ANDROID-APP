package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.auth.FirebaseAuthRoleService
import com.example.auth.RoleAssignmentSpec
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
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
import com.example.util.ApprovalNotificationReconciler
import com.example.util.PasswordSecurityHelper
import com.example.util.RegistrationsSnapshotState
import com.example.util.TestLabRegistrationDetector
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

    private val appContext = context.applicationContext
    private val notifPrefs by lazy {
        appContext.getSharedPreferences("sandipani_notif_state_v1", Context.MODE_PRIVATE)
    }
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
    private val teacherGrantsCol get() = db.collection("teacher_permission_grants")
    private val registeredUsersCol get() = db.collection(UserRegistrationRepository.COLLECTION)
    private val authRoleService = FirebaseAuthRoleService(db, auth)

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("लॉगिन आवश्यक है। (Sign-in required.)")

    // =========================================================================
    // 1. CENTRAL SCHOOL DIRECTORY (SINGLE SHARED DATABASE POINTER)
    // =========================================================================

    suspend fun getCentralSchoolDirectory(): SchoolDirectory? {
        return try {
            val snap = FirestoreCacheConfigurator.safeGetDocument(directoryCol.document(PRIMARY_SCHOOL_DOC_ID))
            if (snap != null && snap.exists()) {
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
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    directoryCol.document(PRIMARY_SCHOOL_DOC_ID).set(updatePayload)
                )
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
            FirestoreCacheConfigurator.awaitOfflineSafe(
                directoryCol.document(PRIMARY_SCHOOL_DOC_ID).set(payload)
            )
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
            val snap = FirestoreCacheConfigurator.safeGetDocument(registrationsCol.document(authUid))
            if (snap != null && snap.exists()) {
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

    fun observeAllRegistrations(centralOwnerId: String): Flow<List<TeacherRegistration>> =
        observeAllRegistrationsState(centralOwnerId).map { it.registrations }

    fun observeAllRegistrationsState(centralOwnerId: String): Flow<RegistrationsSnapshotState> {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) return kotlinx.coroutines.flow.flowOf(RegistrationsSnapshotState())
        return FirestoreCachedQueryStore.observeCachedQuery(
            cacheKey = "teacher_registrations_$cleanOwner",
            collectionGroup = COLLECTION_TEACHER_REGISTRATIONS,
            queryProvider = { registrationsCol.whereEqualTo("ownerId", cleanOwner) },
            mapper = { snap ->
                val list = snap.toObjects(
                    TeacherRegistration::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.registeredAtMillis }
                RegistrationsSnapshotState(
                    registrations = list,
                    hasSnapshot = true,
                    isServerConfirmed = !snap.metadata.isFromCache && !FirestoreCacheConfigurator.isQuotaCooldownActive()
                )
            },
            emptyValue = RegistrationsSnapshotState()
        )
    }

    /**
     * Explicit Firestore compound query for the Principal's TeacherApprovalModule:
     * queries `teacher_registrations` where `ownerId == centralOwnerId` AND
     * `accountStatus == 'PENDING_APPROVAL'` using session cache.
     */
    fun observePendingApprovalRegistrations(centralOwnerId: String): Flow<List<TeacherRegistration>> {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "pending_registrations_$cleanOwner",
            collectionGroup = COLLECTION_TEACHER_REGISTRATIONS,
            queryProvider = {
                registrationsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .whereEqualTo("accountStatus", AccountStatus.PENDING_APPROVAL.name)
            },
            mapper = { snap ->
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
        if (TestLabRegistrationDetector.isAutomatedTestLabAccount(
                email = cleanEmail,
                fullName = cleanName,
                designation = designation
            )
        ) {
            throw IllegalArgumentException(TestLabRegistrationDetector.BLOCKED_REGISTRATION_MESSAGE)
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
        val existingDoc = FirestoreCacheConfigurator.safeGetDocument(registrationsCol.document(uid))
        try {
            if (existingDoc != null && existingDoc.exists()) {
                val updatePayload = HashMap(payload).apply { remove("createdAt") }
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    registrationsCol.document(uid).update(updatePayload)
                )
            } else {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    registrationsCol.document(uid).set(payload)
                )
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
        runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(notificationsCol.document(notifId).set(notifPayload)) }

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
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_TEACHER_REGISTRATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)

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
            FirestoreCacheConfigurator.awaitOfflineSafe(
                registrationsCol.document(targetUid).update(regUpdate)
            )
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_TEACHER_REGISTRATIONS/$targetUid")
        }

        // 2) Grant access to the SAME central school_settings/{ownerId}
        val settingsRef = settingsCol.document(ownerId)
        val settingsSnap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
        if (settingsSnap != null && settingsSnap.exists()) {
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

            FirestoreCacheConfigurator.awaitOfflineSafe(
                settingsRef.update(
                    mapOf(
                        "authorizedUids" to updatedUids,
                        "authorizedEmails" to updatedEmails,
                        "roleByUid" to existingRoleByUid,
                        "roleByEmail" to existingRoleByEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
        }

        // 3) Create or update central staff_profiles/{targetUid} bound to central ownerId
        val staffRef = staffProfilesCol.document(targetUid)
        val existingStaffSnap = FirestoreCacheConfigurator.safeGetDocument(staffRef)
        val fallbackUniqueId = StaffProfile.generateUniqueId(cleanRole, targetUid)
        val existingUniqueRaw = existingStaffSnap?.getString("staffUniqueId")?.trim().orEmpty()
        val normalizedExistingId = PasswordSecurityHelper.normalizeUserId(existingUniqueRaw)
        val uniqueId = if (PasswordSecurityHelper.isValidUserId(normalizedExistingId)) {
            normalizedExistingId
        } else {
            fallbackUniqueId
        }
        if (existingStaffSnap != null && existingStaffSnap.exists()) {
            FirestoreCacheConfigurator.awaitOfflineSafe(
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
                )
            )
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
            FirestoreCacheConfigurator.awaitOfflineSafe(staffRef.set(staffPayload))
        }

        // 3.2) Sync authoritative /users/{targetUid} role & assignment doc for backend Firestore Security Rules
        val effectiveCanMarkAttendance =
            assignment.canMarkAttendance || assignment.isClassTeacher || cleanRole.isAdminOrPrincipal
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
                    canMarkClassAttendance = effectiveCanMarkAttendance,
                    canMarkBusAttendance = cleanRole.isAdminOrPrincipal || cleanRole.isTransportCrew
                )
            )
        }

        // 3.3) Sync granular `teacher_permission_grants/{ownerId}_{targetUid}` so Principal-approved
        // attendance & student permissions take effect immediately in Firestore rules without mismatch.
        syncTeacherPermissionGrant(
            ownerId = ownerId,
            targetUid = targetUid,
            teacherUserId = uniqueId,
            teacherName = registration.fullName,
            teacherEmail = registration.email,
            isClassTeacher = assignment.isClassTeacher,
            classTeacherClass = if (assignment.isClassTeacher) primaryClass else "",
            classTeacherSection = if (assignment.isClassTeacher) primarySection else "",
            assignedClasses = cleanClasses,
            assignedSections = cleanSections,
            canMarkAttendance = effectiveCanMarkAttendance,
            canAccessStudents = assignment.canAccessStudents || cleanRole.isAdminOrPrincipal,
            actorUid = approverUid,
            actorName = cleanApproverName
        )

        // 3.5) Provision/sync login credentials in `registered_users/{uniqueId}` so the teacher
        // can log in immediately using the emailed User ID + temporary password (stored hashed only).
        val cleanEmailLower = registration.email.trim().lowercase(Locale.ROOT).take(150)
        val regUserRef = registeredUsersCol.document(uniqueId)
        val existingRegUserSnap = FirestoreCacheConfigurator.safeGetDocument(regUserRef)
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
            runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(regUserRef.update(regUserUpdate)) }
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
            runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(regUserRef.set(regUserPayload)) }
        }

        // 4) If Class Teacher responsibility was selected, sync into class_teacher_assignments
        if (assignment.isClassTeacher && primaryClass.isNotBlank()) {
            val sec = primarySection.ifBlank { "A" }
            val assignDocId = "${ownerId}_${primaryClass}_${sec}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            val existingAssign = FirestoreCacheConfigurator.safeGetDocument(classTeacherCol.document(assignDocId))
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
            runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(classTeacherCol.document(assignDocId).set(assignPayload)) }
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
        runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(notificationsCol.document("apr_${targetUid}_${nowMillis}").set(notifPayload)) }

        // 6) Mark pending admin registration notification(s) updated with APPROVED status
        syncAdminNotificationsStatus(
            ownerId = ownerId,
            registrationUid = targetUid,
            newStatus = AccountStatus.APPROVED.name,
            applicantEmail = registration.email,
            markReadByUid = approverUid
        )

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
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_TEACHER_REGISTRATIONS)
        FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
        FirestoreCachedQueryStore.invalidateCollection(UserRegistrationRepository.COLLECTION)
        FirestoreCachedQueryStore.invalidateCollection("teacher_permission_grants")
        FirestoreCachedQueryStore.invalidateCollection("class_teacher_assignments")
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)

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

        FirestoreCacheConfigurator.awaitOfflineSafe(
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
            )
        )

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
        runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(notificationsCol.document("rej_${targetUid}_${nowMillis}").set(notifPayload)) }

        syncAdminNotificationsStatus(
            ownerId = ownerId,
            registrationUid = targetUid,
            newStatus = AccountStatus.REJECTED.name,
            applicantEmail = registration.email,
            markReadByUid = reviewerUid
        )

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
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_TEACHER_REGISTRATIONS)
        FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
        FirestoreCachedQueryStore.invalidateCollection(UserRegistrationRepository.COLLECTION)
        FirestoreCachedQueryStore.invalidateCollection("teacher_permission_grants")
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)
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
            val defaultClasses = registration.assignedClasses.ifEmpty {
                registration.requestedClasses.ifEmpty {
                    listOfNotNull(registration.requestedClass.takeIf { it.isNotBlank() })
                }
            }
            val defaultSections = registration.assignedSections.ifEmpty {
                registration.requestedSections.ifEmpty {
                    listOfNotNull(registration.requestedSection.takeIf { it.isNotBlank() })
                }
            }
            val defaultSubjects = registration.assignedSubjects.ifEmpty {
                registration.requestedSubjects.ifEmpty {
                    listOfNotNull(registration.requestedSubject.takeIf { it.isNotBlank() })
                }
            }
            val targetRole = if (registration.statusEnum == AccountStatus.PENDING_APPROVAL) {
                registration.resolvedRequestedRole
            } else {
                registration.staffRole
            }
            val enableAttendance = if (registration.statusEnum == AccountStatus.PENDING_APPROVAL) {
                true
            } else {
                registration.canMarkAttendance || registration.isClassTeacher
            }
            val enableStudents = if (registration.statusEnum == AccountStatus.PENDING_APPROVAL) {
                true
            } else {
                registration.canAccessStudents || true
            }
            // Approve or re-activate with preserved/requested assignments and synced permission grants
            approveTeacherRegistration(
                registration = registration,
                assignment = TeacherApprovalAssignment(
                    role = targetRole,
                    assignedClasses = defaultClasses,
                    assignedSections = defaultSections,
                    classIds = TeacherClassIdMapper.toClassIds(defaultClasses),
                    sectionIds = TeacherClassIdMapper.toSectionIds(defaultSections),
                    assignedSubjects = defaultSubjects,
                    isClassTeacher = registration.isClassTeacher || registration.requestedIsClassTeacher,
                    classTeacherClass = registration.classTeacherClass.ifBlank { registration.requestedClassTeacherClass },
                    classTeacherSection = registration.classTeacherSection.ifBlank { registration.requestedClassTeacherSection },
                    responsibilities = registration.responsibilities,
                    canMarkAttendance = enableAttendance,
                    canAccessStudents = enableStudents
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
                details = "Account approved/reactivated via dynamic toggle"
            )
        } else {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                registrationsCol.document(targetUid).update(
                    mapOf(
                        "accountStatus" to newStatus.name,
                        "canMarkAttendance" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            revokeSchoolAccess(ownerId, targetUid, registration.email, AccountStatus.INACTIVE)
            syncAdminNotificationsStatus(
                ownerId = ownerId,
                registrationUid = targetUid,
                newStatus = AccountStatus.INACTIVE.name,
                applicantEmail = registration.email,
                markReadByUid = actorUid
            )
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
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_TEACHER_REGISTRATIONS)
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection(UserRegistrationRepository.COLLECTION)
            FirestoreCachedQueryStore.invalidateCollection("teacher_permission_grants")
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)
        }
    }

    /**
     * Dynamically grants or revokes attendance-marking permission for an approved teacher across
     * `teacher_registrations`, `staff_profiles`, `/users/{uid}`, and `teacher_permission_grants`.
     */
    suspend fun toggleTeacherAttendancePermission(
        registration: TeacherRegistration,
        canMarkAttendance: Boolean,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val actorUid = requireUserId()
        require(actorRole.isAdminOrPrincipal) {
            "केवल प्राचार्य या एडमिन उपस्थिति अनुमति बदल सकते हैं।"
        }
        val targetUid = registration.resolvedUid
        val ownerId = registration.ownerId.trim()
        val cleanActor = actorName.trim().ifBlank { actorRole.englishLabel }.take(100)
        val cleanClasses = registration.assignedClasses
            .ifEmpty { TeacherClassIdMapper.fromClassIds(registration.classIds) }
            .map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val cleanSections = registration.assignedSections
            .ifEmpty { TeacherClassIdMapper.fromSectionIds(registration.sectionIds) }
            .map { it.trim().uppercase(Locale.ROOT) }.filter { it.isNotBlank() }.distinct()

        FirestoreCacheConfigurator.awaitOfflineSafe(
            registrationsCol.document(targetUid).update(
                mapOf(
                    "canMarkAttendance" to canMarkAttendance,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        runCatching {
            val staffSnap = FirestoreCacheConfigurator.safeGetDocument(staffProfilesCol.document(targetUid))
            if (staffSnap != null && staffSnap.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    staffProfilesCol.document(targetUid).update(
                        mapOf(
                            "canMarkAttendance" to canMarkAttendance,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }

        runCatching {
            authRoleService.assignUserRoleAndAssignments(
                ownerId = ownerId,
                targetUid = targetUid,
                targetEmail = registration.email,
                targetDisplayName = registration.fullName,
                spec = RoleAssignmentSpec(
                    role = registration.staffRole,
                    accountStatus = registration.statusEnum,
                    isClassTeacher = registration.isClassTeacher,
                    classTeacherClass = registration.classTeacherClass,
                    classTeacherSection = registration.classTeacherSection,
                    assignedClasses = cleanClasses,
                    assignedSections = cleanSections,
                    canMarkClassAttendance = canMarkAttendance,
                    canMarkBusAttendance = registration.staffRole.isAdminOrPrincipal || registration.staffRole.isTransportCrew
                )
            )
        }

        syncTeacherPermissionGrant(
            ownerId = ownerId,
            targetUid = targetUid,
            teacherUserId = registration.employeeId,
            teacherName = registration.fullName,
            teacherEmail = registration.email,
            isClassTeacher = registration.isClassTeacher,
            classTeacherClass = registration.classTeacherClass,
            classTeacherSection = registration.classTeacherSection,
            assignedClasses = cleanClasses,
            assignedSections = cleanSections,
            canMarkAttendance = canMarkAttendance,
            canAccessStudents = registration.canAccessStudents,
            actorUid = actorUid,
            actorName = cleanActor
        )

        appendAuditLog(
            ownerId = ownerId,
            action = AuditLogAction.PERMISSIONS_UPDATED,
            actorUid = actorUid,
            actorName = cleanActor,
            actorRole = actorRole,
            targetUid = targetUid,
            targetName = registration.fullName,
            targetEmail = registration.email,
            details = "Attendance permission toggled to canMarkAttendance=$canMarkAttendance"
        )
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_TEACHER_REGISTRATIONS)
        FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
        FirestoreCachedQueryStore.invalidateCollection("teacher_permission_grants")
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)
    }

    private suspend fun syncTeacherPermissionGrant(
        ownerId: String,
        targetUid: String,
        teacherUserId: String,
        teacherName: String,
        teacherEmail: String,
        isClassTeacher: Boolean,
        classTeacherClass: String,
        classTeacherSection: String,
        assignedClasses: List<String>,
        assignedSections: List<String>,
        canMarkAttendance: Boolean,
        canAccessStudents: Boolean,
        actorUid: String,
        actorName: String
    ) {
        val cleanOwner = ownerId.trim()
        val cleanUid = targetUid.trim()
        if (cleanOwner.isBlank() || cleanUid.isBlank()) return
        val grantDocId = "${cleanOwner}_${cleanUid}"
        val grantRef = teacherGrantsCol.document(grantDocId)
        val existingGrant = FirestoreCacheConfigurator.safeGetDocument(grantRef)
        val nowMillis = System.currentTimeMillis()
        val cleanClasses = assignedClasses.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val cleanSections = assignedSections.map { it.trim().uppercase(Locale.ROOT) }.filter { it.isNotBlank() }.distinct()
        val classSpecificMap = linkedMapOf<String, Map<String, Any>>()
        if (isClassTeacher && classTeacherClass.isNotBlank()) {
            val ctKey = "${classTeacherClass.trim().uppercase(Locale.ROOT)}_${classTeacherSection.trim().ifBlank { "A" }.uppercase(Locale.ROOT)}"
            classSpecificMap[ctKey] = mapOf(
                "canViewStudents" to canAccessStudents,
                "canViewAttendance" to true,
                "canMarkAttendance" to canMarkAttendance,
                "canEditAttendanceBeforeLock" to canMarkAttendance
            )
        }
        // Only expand class x section when unambiguous (single class OR single section) to prevent cross-class leakage
        if (cleanClasses.size == 1) {
            val secs = cleanSections.ifEmpty { listOf("A") }
            for (sec in secs) {
                if (classSpecificMap.size >= 40) break
                val key = "${cleanClasses.first().uppercase(Locale.ROOT)}_$sec"
                classSpecificMap[key] = mapOf(
                    "canViewStudents" to canAccessStudents,
                    "canViewAttendance" to true,
                    "canMarkAttendance" to canMarkAttendance,
                    "canEditAttendanceBeforeLock" to canMarkAttendance
                )
            }
        } else if (cleanClasses.isNotEmpty() && cleanSections.size == 1) {
            val onlySec = cleanSections.first()
            for (cls in cleanClasses) {
                if (classSpecificMap.size >= 40) break
                val key = "${cls.uppercase(Locale.ROOT)}_$onlySec"
                classSpecificMap[key] = mapOf(
                    "canViewStudents" to canAccessStudents,
                    "canViewAttendance" to true,
                    "canMarkAttendance" to canMarkAttendance,
                    "canEditAttendanceBeforeLock" to canMarkAttendance
                )
            }
        }
        val grantPayload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "teacherUid" to cleanUid,
            "teacherUserId" to teacherUserId.trim().take(40),
            "teacherName" to teacherName.trim().take(120),
            "teacherEmail" to teacherEmail.trim().lowercase(Locale.ROOT).take(150),
            "isClassTeacher" to isClassTeacher,
            "classTeacherClass" to classTeacherClass.trim().take(20),
            "classTeacherSection" to classTeacherSection.trim().take(10),
            "globalViewStudents" to canAccessStudents,
            "globalViewAttendance" to true,
            "globalMarkAttendance" to (canMarkAttendance && classSpecificMap.isEmpty() && !isClassTeacher),
            "globalEditAttendanceBeforeLock" to canMarkAttendance,
            "classSpecificGrants" to classSpecificMap,
            "updatedByUid" to actorUid,
            "updatedByName" to actorName.trim().take(100),
            "updatedAtMillis" to nowMillis,
            "createdAt" to (existingGrant?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(grantRef.set(grantPayload)) }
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
        FirestoreCacheConfigurator.awaitOfflineSafe(registrationsCol.document(targetUid).delete())

        // Permanently delete all persistent app_notifications belonging to this deleted applicant
        // (matching by UID or email) so no orphaned "Pending Approval" alerts remain.
        deleteNotificationsForApplicant(
            ownerId = ownerId,
            applicantUids = listOf(targetUid),
            applicantEmail = registration.email
        )

        appendAuditLog(
            ownerId = ownerId,
            action = AuditLogAction.TEACHER_DELETED,
            actorUid = actorUid,
            actorName = actorName,
            actorRole = actorRole,
            targetUid = targetUid,
            targetName = registration.fullName,
            targetEmail = registration.email,
            details = "Registration record & notifications deleted"
        )
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_TEACHER_REGISTRATIONS)
        FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
        FirestoreCachedQueryStore.invalidateCollection(UserRegistrationRepository.COLLECTION)
        FirestoreCachedQueryStore.invalidateCollection("teacher_permission_grants")
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)
    }

    suspend fun changeOwnTeacherPassword(
        currentPassword: String,
        newPassword: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val regSnap = FirestoreCacheConfigurator.safeGetDocument(registrationsCol.document(uid))
        require(regSnap != null && regSnap.exists()) { "पंजीयन रिकॉर्ड नहीं मिला। (Registration record not found.)" }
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
        FirestoreCacheConfigurator.awaitOfflineSafe(
            registrationsCol.document(uid).update(
                mapOf(
                    "passwordSalt" to hashed.saltHex,
                    "passwordHash" to hashed.hashHex,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        // Keep linked registered_users credential hash in sync so User ID login uses the new password
        runCatching {
            val linkedDocs = FirestoreCacheConfigurator.safeGetQuery(
                registeredUsersCol.whereEqualTo("linkedAuthUid", uid)
            )
            val ops = linkedDocs?.documents.orEmpty().map { doc ->
                FirestoreCacheConfigurator.BatchWriteOp.Update(
                    ref = doc.reference,
                    fields = mapOf(
                        "linkedAuthUid" to uid,
                        "passwordSalt" to hashed.saltHex,
                        "passwordHash" to hashed.hashHex,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (ops.isNotEmpty()) {
                FirestoreCacheConfigurator.commitBatchedWrites(db, ops)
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
        FirestoreCacheConfigurator.awaitOfflineSafe(
            settingsCol.document(ownerId).update(
                mapOf(
                    "adminNotificationEmails" to cleanEmails,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )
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

    fun observeAdminNotifications(centralOwnerId: String): Flow<List<AppNotification>> {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "admin_notifications_$cleanOwner",
            collectionGroup = COLLECTION_APP_NOTIFICATIONS,
            queryProvider = {
                notificationsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .whereIn("targetAudience", listOf("ADMIN_PRINCIPAL", "ADMINS", "APPROVED_STAFF"))
                    .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                    .limit(50)
            },
            mapper = { snap ->
                snap.toObjects(
                    AppNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAtMillis }
            }
        )
    }

    suspend fun loadAdminNotificationsPage(
        centralOwnerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 40
    ): FirestoreCachedQueryStore.FirestorePageResult<AppNotification> {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) return FirestoreCachedQueryStore.FirestorePageResult(emptyList())
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "admin_notifications_$cleanOwner",
            collectionGroup = COLLECTION_APP_NOTIFICATIONS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                notificationsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .whereIn("targetAudience", listOf("ADMIN_PRINCIPAL", "ADMINS", "APPROVED_STAFF"))
                    .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.getOrNull()
                }
            }
        )
    }

    fun observeStaffBroadcastNotifications(centralOwnerId: String): Flow<List<AppNotification>> {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "staff_broadcast_notifications_$cleanOwner",
            collectionGroup = COLLECTION_APP_NOTIFICATIONS,
            queryProvider = {
                notificationsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .whereEqualTo("targetAudience", "APPROVED_STAFF")
                    .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                    .limit(50)
            },
            mapper = { snap ->
                snap.toObjects(
                    AppNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAtMillis }
            }
        )
    }

    fun observeUserNotifications(authUid: String): Flow<List<AppNotification>> {
        val cleanUid = authUid.trim()
        if (cleanUid.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "user_notifications_$cleanUid",
            collectionGroup = COLLECTION_APP_NOTIFICATIONS,
            queryProvider = {
                notificationsCol
                    .whereEqualTo("targetUid", cleanUid)
                    .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                    .limit(50)
            },
            mapper = { snap ->
                snap.toObjects(
                    AppNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAtMillis }
            }
        )
    }

    suspend fun loadUserNotificationsPage(
        authUid: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 40
    ): FirestoreCachedQueryStore.FirestorePageResult<AppNotification> {
        val cleanUid = authUid.trim()
        if (cleanUid.isBlank()) return FirestoreCachedQueryStore.FirestorePageResult(emptyList())
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "user_notifications_$cleanUid",
            collectionGroup = COLLECTION_APP_NOTIFICATIONS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                notificationsCol
                    .whereEqualTo("targetUid", cleanUid)
                    .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.getOrNull()
                }
            }
        )
    }

    fun loadLocallyReadNotificationIds(uid: String): Set<String> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return emptySet()
        return notifPrefs.getStringSet("read_$cleanUid", emptySet()).orEmpty().toSet()
    }

    fun persistLocallyReadNotificationIds(uid: String, ids: Set<String>) {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return
        notifPrefs.edit().putStringSet("read_$cleanUid", ids.take(500).toSet()).apply()
    }

    fun loadLocallyDismissedNotificationIds(uid: String): Set<String> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return emptySet()
        return notifPrefs.getStringSet("dismissed_$cleanUid", emptySet()).orEmpty().toSet()
    }

    fun persistLocallyDismissedNotificationIds(uid: String, ids: Set<String>) {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return
        notifPrefs.edit().putStringSet("dismissed_$cleanUid", ids.take(500).toSet()).apply()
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
            FirestoreCacheConfigurator.awaitOfflineSafe(
                notificationsCol.document(cleanId).update(updates)
            )
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
        }

    suspend fun dismissNotificationForUser(notification: AppNotification, uid: String): Result<Unit> =
        runCatching {
            val cleanId = notification.id.trim()
            val cleanUid = uid.trim()
            if (cleanId.isBlank() || cleanUid.isBlank()) return@runCatching
            val updatedRead = (notification.readByUids + cleanUid).distinct().take(100)
            val updatedDismissed = (notification.dismissedByUids + cleanUid).distinct().take(100)
            val updates = mutableMapOf<String, Any>(
                "readByUids" to updatedRead,
                "dismissedByUids" to updatedDismissed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (notification.targetAudience == "USER") {
                updates["isRead"] = true
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                notificationsCol.document(cleanId).update(updates)
            )
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
        }

    suspend fun deleteNotification(notificationId: String): Result<Unit> = runCatching {
        if (notificationId.isBlank()) return@runCatching
        FirestoreCacheConfigurator.awaitOfflineSafe(
            notificationsCol.document(notificationId).delete()
        )
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
    }

    suspend fun syncNotificationStatusById(
        notificationId: String,
        newStatus: AccountStatus,
        markReadByUid: String? = null
    ): Result<Unit> = runCatching {
        val cleanId = notificationId.trim()
        if (cleanId.isBlank()) return@runCatching
        val updates = mutableMapOf<String, Any>(
            "registrationStatus" to newStatus.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val reader = markReadByUid?.trim().orEmpty()
        if (reader.isNotBlank() && newStatus != AccountStatus.PENDING_APPROVAL) {
            updates["readByUids"] = FieldValue.arrayUnion(reader)
        }
        FirestoreCacheConfigurator.awaitOfflineSafe(
            notificationsCol.document(cleanId).update(updates)
        )
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
    }

    suspend fun deleteNotificationsForApplicant(
        ownerId: String,
        applicantUids: Collection<String>,
        applicantEmail: String
    ): Int {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return 0
        val uidSet = applicantUids.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        val emailLower = applicantEmail.trim().lowercase(Locale.ROOT)
        if (uidSet.isEmpty() && emailLower.isBlank()) return 0

        return runCatching {
            val candidateDocs = linkedMapOf<String, DocumentSnapshot>()
            if (uidSet.isNotEmpty()) {
                uidSet.chunked(10).forEach { uidChunk ->
                    FirestoreCacheConfigurator.safeGetQuery(
                        notificationsCol
                            .whereEqualTo("ownerId", cleanOwner)
                            .whereIn("applicantUid", uidChunk)
                    )?.documents?.forEach { doc -> candidateDocs[doc.id] = doc }
                }
                uidSet.forEach { targetUid ->
                    FirestoreCacheConfigurator.safeGetQuery(
                        notificationsCol
                            .whereEqualTo("targetUid", targetUid)
                            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                            .limit(50)
                    )?.documents?.forEach { doc ->
                        if (doc.getString("ownerId") == cleanOwner) {
                            candidateDocs[doc.id] = doc
                        }
                    }
                }
            }
            if (emailLower.isNotBlank()) {
                FirestoreCacheConfigurator.safeGetQuery(
                    notificationsCol
                        .whereEqualTo("ownerId", cleanOwner)
                        .whereIn("targetAudience", listOf("ADMIN_PRINCIPAL", "ADMINS"))
                        .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                        .limit(100)
                )?.documents?.forEach { doc -> candidateDocs[doc.id] = doc }
            }

            val deleteOps = candidateDocs.values.mapNotNull { doc ->
                val matches = ApprovalNotificationReconciler.matchesApplicant(
                    applicantUid = doc.getString("applicantUid"),
                    targetUid = doc.getString("targetUid"),
                    applicantEmail = doc.getString("applicantEmail"),
                    matchUids = uidSet,
                    matchEmailLower = emailLower
                )
                if (matches) FirestoreCacheConfigurator.BatchWriteOp.Delete(doc.reference) else null
            }
            if (deleteOps.isNotEmpty()) {
                val deleted = FirestoreCacheConfigurator.commitBatchedWrites(db, deleteOps)
                FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
                deleted
            } else 0
        }.getOrDefault(0)
    }

    fun observeAuditLogs(centralOwnerId: String): Flow<List<AuditLog>> {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "audit_logs_$cleanOwner",
            collectionGroup = COLLECTION_AUDIT_LOGS,
            queryProvider = {
                auditLogsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("timestampMillis", Query.Direction.DESCENDING)
                    .limit(50)
            },
            mapper = { snap ->
                snap.toObjects(
                    AuditLog::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.timestampMillis }
            }
        )
    }

    suspend fun loadAuditLogsPage(
        centralOwnerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 50
    ): FirestoreCachedQueryStore.FirestorePageResult<AuditLog> {
        val cleanOwner = centralOwnerId.trim()
        if (cleanOwner.isBlank()) return FirestoreCachedQueryStore.FirestorePageResult(emptyList())
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "audit_logs_$cleanOwner",
            collectionGroup = COLLECTION_AUDIT_LOGS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                auditLogsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("timestampMillis", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.getOrNull()
                }
            }
        )
    }

    suspend fun sendCustomAdminNotification(
        ownerId: String,
        targetAudience: String,
        targetUid: String,
        type: AppNotificationType,
        title: String,
        message: String,
        actorName: String,
        isInfinite: Boolean = true,
        expiresAtMillis: Long = 0L,
        expiryLabel: String = "स्थायी (Infinite)"
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "School ownerId missing" }
        val cleanTitle = title.trim().take(140)
        val cleanMessage = message.trim().take(500)
        require(cleanTitle.isNotBlank() && cleanMessage.isNotBlank()) { "सूचना शीर्षक व संदेश आवश्यक हैं।" }

        val now = System.currentTimeMillis()
        val resolvedInfinite = isInfinite || expiresAtMillis <= 0L
        val resolvedExpiryMillis = if (resolvedInfinite) 0L else expiresAtMillis
        val resolvedExpiryLabel = if (resolvedInfinite) "स्थायी (Infinite)" else expiryLabel.ifBlank { "समाप्ति निर्धारित" }.take(60)

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "targetAudience" to targetAudience.trim().ifBlank { "APPROVED_STAFF" }.take(40),
            "targetUid" to targetUid.trim().take(128),
            "type" to type.name,
            "title" to cleanTitle,
            "message" to cleanMessage,
            "applicantUid" to targetUid.trim().take(128),
            "applicantName" to "",
            "applicantEmail" to "",
            "applicantMobile" to "",
            "applicantDesignation" to "",
            "applicantSubject" to "",
            "registrationStatus" to AccountStatus.APPROVED.name,
            "actorUid" to uid,
            "actorName" to actorName.trim().ifBlank { "Admin" }.take(100),
            "readByUids" to emptyList<String>(),
            "isRead" to false,
            "isInfinite" to resolvedInfinite,
            "expiresAtMillis" to resolvedExpiryMillis,
            "expiryLabel" to resolvedExpiryLabel,
            "createdAtMillis" to now,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitTaskOfflineSafe(notificationsCol.add(payload))
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
        Unit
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
                val snap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
                if (snap != null && snap.exists()) {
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

                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        settingsRef.update(
                            mapOf(
                                "authorizedUids" to (uids + ownerId).distinct(),
                                "authorizedEmails" to emails,
                                "roleByUid" to roleByUid,
                                "roleByEmail" to roleByEmail,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }
        }
        // Mark staff_profiles/{targetUid} with new status so even cached profiles know it's not APPROVED
        runCatching {
            val staffSnap = FirestoreCacheConfigurator.safeGetDocument(staffProfilesCol.document(targetUid))
            if (staffSnap != null && staffSnap.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    staffProfilesCol.document(targetUid).update(
                        mapOf(
                            "accountStatus" to newStatus.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }
        // Sync revoked status to /users/{targetUid} so backend security rules immediately deny attendance writes
        runCatching {
            authRoleService.updateUserAccountStatus(ownerId, targetUid, newStatus)
        }
        // Revoke any existing teacher_permission_grants so revoked users cannot mark attendance
        runCatching {
            val grantRef = teacherGrantsCol.document("${ownerId}_${targetUid}")
            val grantSnap = FirestoreCacheConfigurator.safeGetDocument(grantRef)
            if (grantSnap != null && grantSnap.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    grantRef.update(
                        mapOf(
                            "globalMarkAttendance" to false,
                            "globalEditAttendanceBeforeLock" to false,
                            "isClassTeacher" to false,
                            "classSpecificGrants" to emptyMap<String, Any>(),
                            "updatedByUid" to requireUserId(),
                            "updatedAtMillis" to System.currentTimeMillis(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }
        // Deactivate any linked registered_users credential record (match by linkedAuthUid OR email)
        runCatching {
            val linkedRegUsers = FirestoreCacheConfigurator.safeGetQuery(
                registeredUsersCol.whereEqualTo("linkedAuthUid", targetUid)
            )
            val cleanEmail = targetEmail.trim().lowercase(Locale.ROOT)
            val emailRegUsers = if (cleanEmail.isNotBlank()) {
                FirestoreCacheConfigurator.safeGetQuery(
                    registeredUsersCol
                        .whereEqualTo("ownerId", ownerId)
                        .whereEqualTo("email", cleanEmail)
                )?.documents.orEmpty()
            } else emptyList()
            val allMatchedDocs = (linkedRegUsers?.documents.orEmpty() + emailRegUsers).distinctBy { it.id }
            val regOps = allMatchedDocs.map { doc ->
                FirestoreCacheConfigurator.BatchWriteOp.Update(
                    ref = doc.reference,
                    fields = mapOf(
                        "active" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (regOps.isNotEmpty()) {
                FirestoreCacheConfigurator.commitBatchedWrites(db, regOps)
            }
        }
    }

    private suspend fun syncAdminNotificationsStatus(
        ownerId: String,
        registrationUid: String,
        newStatus: String,
        applicantEmail: String = "",
        markReadByUid: String? = null
    ) {
        val cleanOwner = ownerId.trim()
        val cleanUid = registrationUid.trim()
        val emailLower = applicantEmail.trim().lowercase(Locale.ROOT)
        if (cleanOwner.isBlank()) return
        val matchUids = if (cleanUid.isNotBlank()) setOf(cleanUid) else emptySet()
        val reader = markReadByUid?.trim().orEmpty()

        runCatching {
            val candidateDocs = linkedMapOf<String, DocumentSnapshot>()
            if (cleanUid.isNotBlank()) {
                FirestoreCacheConfigurator.safeGetQuery(
                    notificationsCol
                        .whereEqualTo("ownerId", cleanOwner)
                        .whereEqualTo("applicantUid", cleanUid)
                )?.documents?.forEach { doc -> candidateDocs[doc.id] = doc }
            }
            if (emailLower.isNotBlank() || candidateDocs.isEmpty()) {
                FirestoreCacheConfigurator.safeGetQuery(
                    notificationsCol
                        .whereEqualTo("ownerId", cleanOwner)
                        .whereIn("targetAudience", listOf("ADMIN_PRINCIPAL", "ADMINS"))
                        .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                        .limit(100)
                )?.documents?.forEach { doc -> candidateDocs[doc.id] = doc }
            }

            val updateOps = mutableListOf<FirestoreCacheConfigurator.BatchWriteOp>()
            for (doc in candidateDocs.values) {
                val audience = doc.getString("targetAudience")
                val isAdminNotif = audience == "ADMIN_PRINCIPAL" || audience == "ADMINS"
                if (!isAdminNotif) continue
                val matches = ApprovalNotificationReconciler.matchesApplicant(
                    applicantUid = doc.getString("applicantUid"),
                    targetUid = doc.getString("targetUid"),
                    applicantEmail = doc.getString("applicantEmail"),
                    matchUids = matchUids,
                    matchEmailLower = emailLower
                )
                if (matches) {
                    val updates = mutableMapOf<String, Any>(
                        "registrationStatus" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (reader.isNotBlank() && newStatus != AccountStatus.PENDING_APPROVAL.name) {
                        updates["readByUids"] = FieldValue.arrayUnion(reader)
                    }
                    updateOps.add(FirestoreCacheConfigurator.BatchWriteOp.Update(doc.reference, updates))
                }
            }
            if (updateOps.isNotEmpty()) {
                FirestoreCacheConfigurator.commitBatchedWrites(db, updateOps)
                FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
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
        runCatching { FirestoreCacheConfigurator.awaitTaskOfflineSafe(auditLogsCol.add(payload)) }
    }

    companion object {
        const val COLLECTION_SCHOOL_DIRECTORY = "school_directory"
        const val PRIMARY_SCHOOL_DOC_ID = "primary_school"
        const val COLLECTION_TEACHER_REGISTRATIONS = "teacher_registrations"
        const val COLLECTION_APP_NOTIFICATIONS = "app_notifications"
        const val COLLECTION_AUDIT_LOGS = "audit_logs"
    }
}
