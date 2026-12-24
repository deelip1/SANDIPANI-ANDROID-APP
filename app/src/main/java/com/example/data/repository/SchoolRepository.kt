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
import com.example.data.model.AppReleaseInfo
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.AuditLogAction
import com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL
import com.example.data.model.BusGpsDevice
import com.example.data.model.BusLiveLocation
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.DEFAULT_SCHOOL_ID
import com.example.data.model.GpsTrackingMode
import com.example.data.model.LocationCheckIn
import com.example.data.model.MissingInfoScanReport
import com.example.data.model.RegisteredUser
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.SchoolDirectory
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.ModuleActionKey
import com.example.data.model.PermissionAuditLogDoc
import com.example.data.model.Student
import com.example.data.model.StudentDocument
import com.example.data.model.TeacherRegistration
import com.example.data.model.TransportAttendanceRecord
import com.example.data.model.TransportMode
import com.example.data.model.TriStateOverride
import com.example.data.model.UserPermissionOverrideDoc
import com.example.data.model.WorkspaceAccessState
import com.google.firebase.Firebase
import org.json.JSONObject
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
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
import kotlinx.coroutines.launch

import com.example.auth.FirebaseAuthRoleService
import com.example.auth.RoleAssignmentSpec

class SchoolRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    val studentRepository: StudentRepository = FirestoreStudentRepository(db, auth),
    val attendanceRepository: AttendanceRepository = FirestoreAttendanceRepository(db, auth),
    val userRegistrationRepository: UserRegistrationRepository = UserRegistrationRepository(db, auth),
    val authRoleService: FirebaseAuthRoleService = FirebaseAuthRoleService(db, auth)
) {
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

    private fun currentUserEmail(): String = (auth.currentUser?.email ?: "").take(150)

    private fun isBootstrapPrincipal(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(BOOTSTRAP_PRINCIPAL_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    /**
     * Idempotent in-place migration that upgrades the verified bootstrap school owner
     * (`jaiswaldilip8@gmail.com`) to [StaffRole.SUPER_ADMIN] across `school_settings` and
     * `/users/{uid}` without creating duplicate accounts or losing any historical data.
     */
    private suspend fun migrateBootstrapOwnerToSuperAdmin(
        uid: String,
        centralOwnerId: String,
        email: String,
        displayName: String,
        settingsObj: SchoolSettings?
    ) {
        val normalizedEmail = email.trim().lowercase()
        // 1. Upgrade roleByUid and roleByEmail in school_settings/{centralOwnerId}
        if (settingsObj != null) {
            val uidNeedsUpgrade = settingsObj.roleByUid[uid] != StaffRole.SUPER_ADMIN.name
            val emailNeedsUpgrade = normalizedEmail.isNotBlank() &&
                settingsObj.roleByEmail[normalizedEmail] != StaffRole.SUPER_ADMIN.name
            if (uidNeedsUpgrade || emailNeedsUpgrade) {
                runCatching {
                    val updatedRoleByUid = settingsObj.roleByUid.toMutableMap().apply {
                        put(uid, StaffRole.SUPER_ADMIN.name)
                    }
                    val updatedRoleByEmail = settingsObj.roleByEmail.toMutableMap().apply {
                        if (normalizedEmail.isNotBlank()) put(normalizedEmail, StaffRole.SUPER_ADMIN.name)
                    }
                    val updatedAuthUids = (settingsObj.authorizedUids + uid).distinct()
                    val updatedAuthEmails = if (normalizedEmail.isNotBlank()) {
                        (settingsObj.authorizedEmails + normalizedEmail).distinct()
                    } else {
                        settingsObj.authorizedEmails
                    }
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        db.collection("school_settings").document(centralOwnerId).update(
                            mapOf(
                                "authorizedUids" to updatedAuthUids,
                                "roleByUid" to updatedRoleByUid,
                                "authorizedEmails" to updatedAuthEmails,
                                "roleByEmail" to updatedRoleByEmail,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }
        }
        // 2. Upgrade /users/{uid} role document to SUPER_ADMIN (preserving createdAt and UID)
        runCatching {
            val userDocRef = db.collection("users").document(uid)
            val snap = FirestoreCacheConfigurator.safeGetDocument(userDocRef)
            if (snap != null && snap.exists()) {
                val needsSync = snap.getString("role") != StaffRole.SUPER_ADMIN.name ||
                    snap.getBoolean("isOwner") != true ||
                    snap.getBoolean("isSuperAdmin") != true ||
                    snap.getString("ownerId") != centralOwnerId
                if (needsSync) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        userDocRef.update(
                            mapOf(
                                "ownerId" to centralOwnerId,
                                "role" to StaffRole.SUPER_ADMIN.name,
                                "isOwner" to true,
                                "isSuperAdmin" to true,
                                "accountStatus" to AccountStatus.APPROVED.name,
                                "canMarkClassAttendance" to true,
                                "canMarkBusAttendance" to true,
                                "updatedByUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            } else {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    userDocRef.set(
                        mapOf(
                            "uid" to uid,
                            "ownerId" to centralOwnerId,
                            "email" to normalizedEmail.take(150),
                            "displayName" to displayName.trim().ifBlank { "Super Admin" }.take(120),
                            "role" to StaffRole.SUPER_ADMIN.name,
                            "isOwner" to true,
                            "isSuperAdmin" to true,
                            "accountStatus" to AccountStatus.APPROVED.name,
                            "isClassTeacher" to false,
                            "classTeacherClass" to "",
                            "classTeacherSection" to "",
                            "assignedClasses" to emptyList<String>(),
                            "assignedSections" to emptyList<String>(),
                            "assignedClassSections" to emptyList<String>(),
                            "assignedBusRouteIds" to emptyList<String>(),
                            "assignedBusRouteNos" to emptyList<String>(),
                            "canMarkClassAttendance" to true,
                            "canMarkBusAttendance" to true,
                            "updatedByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)

    // --- CENTRAL WORKSPACE ACCESS & RBAC RESOLUTION (ZERO AUTO-PRINCIPAL ESCALATION) ---

    suspend fun resolveWorkspaceAccessState(): Result<WorkspaceAccessState> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val email = currentUserEmail().trim().lowercase()
        val isBootstrap = isBootstrapPrincipal()

        return try {
            // 1) Read the central shared school directory pointer
            val directorySnap = FirestoreCacheConfigurator.safeGetDocument(
                db.collection(TeacherApprovalRepository.COLLECTION_SCHOOL_DIRECTORY)
                    .document(TeacherApprovalRepository.PRIMARY_SCHOOL_DOC_ID)
            )
            val directory = if (directorySnap != null && directorySnap.exists()) {
                directorySnap.toObject(
                    SchoolDirectory::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null

            // 2) CASE A: Bootstrap Super Admin (jaiswaldilip8@gmail.com) — preserves 100% of existing UID,
            //    school ownership, and records while migrating role in-place to SUPER_ADMIN
            if (isBootstrap) {
                val existingOwnSettings = FirestoreCacheConfigurator.safeGetDocument(
                    db.collection("school_settings").document(uid)
                )?.takeIf { it.exists() }
                val centralOwnerId = when {
                    existingOwnSettings != null -> uid
                    directory != null && directory.ownerId.isNotBlank() -> directory.ownerId
                    else -> uid
                }
                ensureSettingsDocExists(centralOwnerId)
                val settingsObj = FirestoreCacheConfigurator.safeGetDocument(
                    db.collection("school_settings").document(centralOwnerId)
                )?.toObject(SchoolSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                publishPrimarySchoolDirectoryIfNeeded(
                    ownerId = centralOwnerId,
                    schoolName = settingsObj?.schoolName?.ifBlank { SCHOOL_FULL_NAME_HI } ?: SCHOOL_FULL_NAME_HI,
                    academicSession = settingsObj?.academicSession?.ifBlank { "2026-27" } ?: "2026-27",
                    schoolId = settingsObj?.schoolId?.ifBlank { DEFAULT_SCHOOL_ID } ?: DEFAULT_SCHOOL_ID
                )
                val profile = ensureApprovedStaffProfile(
                    uid = uid,
                    ownerId = centralOwnerId,
                    role = StaffRole.SUPER_ADMIN,
                    displayName = currentUserName(),
                    email = email,
                    designation = "सुपर एडमिन (Super Admin)"
                )
                migrateBootstrapOwnerToSuperAdmin(
                    uid = uid,
                    centralOwnerId = centralOwnerId,
                    email = email,
                    displayName = profile.displayName.ifBlank { currentUserName() },
                    settingsObj = settingsObj
                )
                return Result.success(
                    WorkspaceAccessState.Approved(
                        centralOwnerId = centralOwnerId,
                        role = StaffRole.SUPER_ADMIN,
                        profile = profile.copy(role = StaffRole.SUPER_ADMIN.name)
                    )
                )
            }

            val schoolNameLabel = directory?.schoolName?.ifBlank { SCHOOL_FULL_NAME_HI } ?: SCHOOL_FULL_NAME_HI
            val schoolNameEnLabel = directory?.schoolNameEn?.ifBlank { SCHOOL_FULL_NAME_EN } ?: SCHOOL_FULL_NAME_EN
            val academicSessionLabel = directory?.academicSession?.ifBlank { "2026-27" } ?: "2026-27"

            // 3) CASE B: Check teacher_registrations/{uid} FIRST — authoritative approval gate!
            val regSnap = FirestoreCacheConfigurator.safeGetDocument(
                db.collection(TeacherApprovalRepository.COLLECTION_TEACHER_REGISTRATIONS)
                    .document(uid)
            )
            val registration = if (regSnap != null && regSnap.exists()) {
                regSnap.toObject(
                    TeacherRegistration::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null

            if (registration != null) {
                when (registration.statusEnum) {
                    AccountStatus.PENDING_APPROVAL -> {
                        return Result.success(
                            WorkspaceAccessState.PendingApproval(
                                registration = registration,
                                schoolName = schoolNameLabel
                            )
                        )
                    }
                    AccountStatus.REJECTED -> {
                        return Result.success(
                            WorkspaceAccessState.Rejected(
                                registration = registration,
                                schoolName = schoolNameLabel
                            )
                        )
                    }
                    AccountStatus.INACTIVE -> {
                        return Result.success(
                            WorkspaceAccessState.Inactive(
                                registration = registration,
                                schoolName = schoolNameLabel
                            )
                        )
                    }
                    AccountStatus.APPROVED -> {
                        val centralOwnerId = registration.ownerId.ifBlank { directory?.ownerId.orEmpty() }
                        // Verify user was NOT deleted/revoked from central school_settings after earlier approval!
                        val centralSettingsForCheck = if (centralOwnerId.isNotBlank()) {
                            FirestoreCacheConfigurator.safeGetDocument(
                                db.collection("school_settings").document(centralOwnerId)
                            )?.toObject(SchoolSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } else null

                        val regEmailLower = registration.email.trim().lowercase().ifBlank { email }
                        val stillAuthorized = if (centralSettingsForCheck == null) {
                            true
                        } else {
                            centralSettingsForCheck.ownerId == uid ||
                                uid in centralSettingsForCheck.authorizedUids ||
                                (regEmailLower.isNotBlank() && centralSettingsForCheck.authorizedEmails.any {
                                    it.equals(regEmailLower, ignoreCase = true)
                                })
                        }

                        if (!stillAuthorized) {
                            // User's access was deleted/revoked from school_settings — let them cleanly re-register!
                            return Result.success(
                                WorkspaceAccessState.NeedsSelfRegistration(
                                    centralSchoolOwnerId = centralOwnerId,
                                    schoolName = schoolNameLabel,
                                    schoolNameEn = schoolNameEnLabel,
                                    academicSession = academicSessionLabel
                                )
                            )
                        }

                        val approvedRole = centralSettingsForCheck?.roleByUid?.get(uid)
                            ?.let { StaffRole.safeValueOf(it) }
                            ?: registration.staffRole
                        val profile = ensureApprovedStaffProfile(
                            uid = uid,
                            ownerId = centralOwnerId,
                            role = approvedRole,
                            displayName = registration.fullName.ifBlank { currentUserName() },
                            email = registration.email.ifBlank { email },
                            designation = registration.designation.ifBlank { approvedRole.hindiLabel },
                            mobileNumber = registration.mobileNumber,
                            employeeId = registration.employeeId,
                            assignedClass = registration.classTeacherClass.ifBlank { registration.assignedClasses.firstOrNull().orEmpty() },
                            assignedSection = registration.classTeacherSection.ifBlank { registration.assignedSections.firstOrNull().orEmpty() },
                            assignedClasses = registration.assignedClasses,
                            assignedSections = registration.assignedSections,
                            assignedSubjects = registration.assignedSubjects,
                            responsibilities = registration.responsibilities,
                            canMarkAttendance = registration.canMarkAttendance,
                            canAccessStudents = registration.canAccessStudents
                        )
                        return Result.success(
                            WorkspaceAccessState.Approved(
                                centralOwnerId = centralOwnerId,
                                role = approvedRole,
                                profile = profile
                            )
                        )
                    }
                }
            }

            // 4) CASE C: Recognize imported teachers & pre-registered staff from BOTH
            //    `/staff_records` (Official Teacher Import Staff File) AND `/registered_users`
            //    using normalized email (case-insensitive, trimmed) — NEVER route to fresh registration!
            val matchedRegisteredUser = userRegistrationRepository
                .findRegisteredUserByVerifiedEmail(email)
            val matchedStaffRecord = if (email.isNotBlank() && email.contains("@")) {
                FirestoreCacheConfigurator.safeGetQuery(
                    db.collection(StaffManagementRepository.COLLECTION_STAFF_RECORDS)
                        .whereEqualTo("email", email)
                        .limit(1)
                )?.toObjects(StaffRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.firstOrNull()
            } else null

            if (matchedRegisteredUser != null || matchedStaffRecord != null) {
                val staffInactive = matchedStaffRecord != null && (
                    matchedStaffRecord.statusEnum == StaffServiceStatus.RESIGNED ||
                        matchedStaffRecord.statusEnum == StaffServiceStatus.RETIRED ||
                        matchedStaffRecord.statusEnum == StaffServiceStatus.TRANSFERRED
                    )
                val regUserInactive = matchedRegisteredUser != null && !matchedRegisteredUser.active
                if (staffInactive || regUserInactive) {
                    return Result.success(
                        WorkspaceAccessState.Inactive(
                            registration = null,
                            schoolName = schoolNameLabel
                        )
                    )
                }

                val targetOwner = listOf(
                    directory?.ownerId.orEmpty(),
                    matchedStaffRecord?.ownerId.orEmpty(),
                    matchedRegisteredUser?.ownerId.orEmpty()
                ).firstOrNull { it.isNotBlank() }.orEmpty()

                val existingProfile = FirestoreCacheConfigurator.safeGetDocument(
                    db.collection("staff_profiles").document(uid)
                )?.toObject(StaffProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

                if (existingProfile != null && existingProfile.ownerId == targetOwner &&
                    existingProfile.resolvedAccountStatus == AccountStatus.INACTIVE
                ) {
                    return Result.success(
                        WorkspaceAccessState.Inactive(
                            registration = null,
                            schoolName = schoolNameLabel
                        )
                    )
                }

                val resolvedRole = when {
                    existingProfile != null && existingProfile.ownerId == targetOwner ->
                        StaffRole.safeValueOf(existingProfile.role)
                    matchedStaffRecord != null -> StaffRole.safeValueOf(matchedStaffRecord.role)
                    matchedRegisteredUser != null -> matchedRegisteredUser.staffRole
                    else -> StaffRole.TEACHER
                }
                val resolvedName = listOf(
                    matchedStaffRecord?.fullName?.trim().orEmpty(),
                    matchedRegisteredUser?.fullName?.trim().orEmpty(),
                    existingProfile?.displayName?.trim().orEmpty(),
                    currentUserName()
                ).firstOrNull { it.isNotBlank() } ?: "Teacher"
                val resolvedCode = listOf(
                    matchedStaffRecord?.employeeCode?.trim().orEmpty(),
                    matchedRegisteredUser?.userId?.trim().orEmpty(),
                    existingProfile?.employeeId?.trim().orEmpty(),
                    existingProfile?.staffUniqueId?.trim().orEmpty()
                ).firstOrNull { it.isNotBlank() }.orEmpty()
                val resolvedDesignation = listOf(
                    matchedStaffRecord?.designation?.trim().orEmpty(),
                    matchedRegisteredUser?.designation?.trim().orEmpty(),
                    existingProfile?.designation?.trim().orEmpty()
                ).firstOrNull { it.isNotBlank() } ?: resolvedRole.hindiLabel
                val resolvedMobile = listOf(
                    matchedStaffRecord?.mobileNumber?.trim().orEmpty(),
                    matchedRegisteredUser?.mobileNumber?.trim().orEmpty(),
                    existingProfile?.mobileNumber?.trim().orEmpty()
                ).firstOrNull { it.isNotBlank() }.orEmpty()
                val resolvedClass = matchedStaffRecord?.assignedClass?.ifBlank {
                    matchedRegisteredUser?.assignedClass.orEmpty()
                } ?: matchedRegisteredUser?.assignedClass.orEmpty()
                val resolvedSection = matchedStaffRecord?.assignedSection?.ifBlank {
                    matchedRegisteredUser?.assignedSection.orEmpty()
                } ?: matchedRegisteredUser?.assignedSection.orEmpty()
                val resolvedSubjects = matchedStaffRecord?.assignedSubjects.orEmpty()

                val isAlreadyActivated = (existingProfile != null && existingProfile.ownerId == targetOwner) ||
                    (matchedRegisteredUser != null && matchedRegisteredUser.linkedAuthUid == uid)

                if (!isAlreadyActivated && targetOwner.isNotBlank()) {
                    // First-time sign-in for an imported teacher: show secure Account Activation screen
                    // instead of a fresh registration form, and link UID cleanly without duplicating records!
                    return Result.success(
                        WorkspaceAccessState.NeedsImportedTeacherActivation(
                            centralOwnerId = targetOwner,
                            schoolName = schoolNameLabel,
                            schoolNameEn = schoolNameEnLabel,
                            fullName = resolvedName,
                            email = email,
                            employeeCode = resolvedCode,
                            designation = resolvedDesignation,
                            mobileNumber = resolvedMobile,
                            role = resolvedRole,
                            assignedClass = resolvedClass,
                            assignedSection = resolvedSection,
                            assignedSubjects = resolvedSubjects,
                            staffRecordId = matchedStaffRecord?.id.orEmpty(),
                            registeredUserId = matchedRegisteredUser?.userId.orEmpty()
                        )
                    )
                }

                if (matchedRegisteredUser != null) {
                    userRegistrationRepository.linkAuthUidIfNeeded(matchedRegisteredUser, uid)
                }
                val profile = ensureApprovedStaffProfile(
                    uid = uid,
                    ownerId = targetOwner,
                    role = resolvedRole,
                    displayName = resolvedName,
                    email = email,
                    designation = resolvedDesignation,
                    staffUniqueIdOverride = resolvedCode,
                    mobileNumber = resolvedMobile,
                    employeeId = resolvedCode,
                    assignedClass = resolvedClass,
                    assignedSection = resolvedSection,
                    assignedSubjects = resolvedSubjects,
                    existingProfile = existingProfile?.takeIf { it.ownerId == targetOwner }
                )
                return Result.success(
                    WorkspaceAccessState.Approved(
                        centralOwnerId = targetOwner,
                        role = resolvedRole,
                        profile = profile
                    )
                )
            }

            // 5) CASE D: Check existing central school_settings authorization (UID or verified email)
            val centralOwnerId = directory?.ownerId.orEmpty()
            val centralSettings = if (centralOwnerId.isNotBlank()) {
                FirestoreCacheConfigurator.safeGetDocument(
                    db.collection("school_settings").document(centralOwnerId)
                )?.toObject(SchoolSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                // Legacy discovery if directory not yet created: find any school_settings authorizing this user
                val byUid = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection("school_settings")
                        .whereArrayContains("authorizedUids", uid)
                )?.toObjects(SchoolSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                val byEmail = if (email.isNotBlank()) {
                    FirestoreCacheConfigurator.safeGetQuery(
                        db.collection("school_settings")
                            .whereArrayContains("authorizedEmails", email)
                    )?.toObjects(SchoolSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                } else emptyList()
                (byUid + byEmail).firstOrNull { it.ownerId != uid }
                    ?: byUid.firstOrNull { it.ownerId == uid }
            }

            if (centralSettings != null) {
                val isOwner = centralSettings.ownerId == uid
                val isUidAuthorized = uid in centralSettings.authorizedUids
                val isEmailAuthorized = email.isNotBlank() &&
                    centralSettings.authorizedEmails.any { it.equals(email, ignoreCase = true) }

                if (isOwner || isUidAuthorized || isEmailAuthorized) {
                    val existingProfile = FirestoreCacheConfigurator.safeGetDocument(
                        db.collection("staff_profiles").document(uid)
                    )?.toObject(StaffProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

                    // Respect INACTIVE / REJECTED status on existing staff profile
                    if (existingProfile != null && existingProfile.ownerId == centralSettings.ownerId) {
                        when (existingProfile.resolvedAccountStatus) {
                            AccountStatus.INACTIVE -> return Result.success(
                                WorkspaceAccessState.Inactive(null, schoolNameLabel)
                            )
                            AccountStatus.REJECTED -> return Result.success(
                                WorkspaceAccessState.Inactive(null, schoolNameLabel)
                            )
                            else -> Unit
                        }
                    }

                    val resolvedRole = when {
                        isOwner -> StaffRole.PRINCIPAL
                        !centralSettings.roleByUid[uid].isNullOrBlank() ->
                            StaffRole.safeValueOf(centralSettings.roleByUid[uid])
                        email.isNotBlank() && !centralSettings.roleByEmail[email].isNullOrBlank() ->
                            StaffRole.safeValueOf(centralSettings.roleByEmail[email])
                        existingProfile != null && existingProfile.ownerId == centralSettings.ownerId ->
                            StaffRole.safeValueOf(existingProfile.role)
                        else -> StaffRole.TEACHER
                    }

                    // If owner of an existing school_settings and directory wasn't published yet, publish it
                    if (isOwner && directory == null) {
                        publishPrimarySchoolDirectoryIfNeeded(
                            ownerId = uid,
                            schoolName = centralSettings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                            academicSession = centralSettings.academicSession.ifBlank { "2026-27" },
                            schoolId = centralSettings.schoolId.ifBlank { DEFAULT_SCHOOL_ID }
                        )
                    }

                    val profile = ensureApprovedStaffProfile(
                        uid = uid,
                        ownerId = centralSettings.ownerId,
                        role = resolvedRole,
                        displayName = existingProfile?.displayName?.ifBlank { currentUserName() } ?: currentUserName(),
                        email = email,
                        designation = existingProfile?.designation?.ifBlank { resolvedRole.hindiLabel } ?: resolvedRole.hindiLabel,
                        existingProfile = existingProfile?.takeIf { it.ownerId == centralSettings.ownerId }
                    )
                    return Result.success(
                        WorkspaceAccessState.Approved(
                            centralOwnerId = centralSettings.ownerId,
                            role = resolvedRole,
                            profile = profile
                        )
                    )
                }
            }

            // 6) CASE E: Unrecognized new user -> NEVER make Principal & NEVER create a separate school!
            // Route strictly to Teacher Self-Registration (default role=TEACHER, status=PENDING_APPROVAL).
            Result.success(
                WorkspaceAccessState.NeedsSelfRegistration(
                    centralSchoolOwnerId = centralOwnerId,
                    schoolName = schoolNameLabel,
                    schoolNameEn = schoolNameEnLabel,
                    academicSession = academicSessionLabel
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "staff_profiles/$uid")
            Result.failure(e)
        }
    }

    /**
     * Completes first-time account activation for a teacher recognized from the official imported
     * staff master file. Links their verified Google Auth UID to the existing teacher profile
     * without creating any duplicate teacher/staff record, and logs the activation audit event.
     */
    suspend fun activateImportedTeacherAccount(
        activation: WorkspaceAccessState.NeedsImportedTeacherActivation
    ): Result<WorkspaceAccessState.Approved> {
        return try {
            val uid = requireUserId()
            val signedInEmail = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
            require(signedInEmail.isNotBlank() && signedInEmail == activation.email.trim().lowercase()) {
                "साइन-इन किया गया Google ईमेल इम्पोर्टेड शिक्षक ईमेल से मेल नहीं खाता।"
            }
            // Re-verify active status directly in Firestore before activation
            if (activation.registeredUserId.isNotBlank()) {
                val regDoc = FirestoreCacheConfigurator.safeGetDocument(
                    db.collection(UserRegistrationRepository.COLLECTION)
                        .document(activation.registeredUserId)
                )
                if (regDoc != null && regDoc.exists() && regDoc.getBoolean("active") == false) {
                    return Result.failure(
                        IllegalStateException("यह शिक्षक खाता एडमिन द्वारा निष्क्रिय (Disabled) किया गया है।")
                    )
                }
                runCatching {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        db.collection(UserRegistrationRepository.COLLECTION)
                            .document(activation.registeredUserId)
                            .update(
                                mapOf(
                                    "linkedAuthUid" to uid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                    )
                }
            }
            if (activation.staffRecordId.isNotBlank()) {
                val staffDoc = FirestoreCacheConfigurator.safeGetDocument(
                    db.collection(StaffManagementRepository.COLLECTION_STAFF_RECORDS)
                        .document(activation.staffRecordId)
                )
                val statusStr = staffDoc?.getString("status").orEmpty()
                if (statusStr in setOf("RESIGNED", "RETIRED", "TRANSFERRED")) {
                    return Result.failure(
                        IllegalStateException("यह स्टाफ रिकॉर्ड वर्तमान में सक्रिय (Active) नहीं है। कृपया प्राचार्य से संपर्क करें।")
                    )
                }
            }

            val profile = ensureApprovedStaffProfile(
                uid = uid,
                ownerId = activation.centralOwnerId,
                role = activation.role,
                displayName = activation.fullName.ifBlank { currentUserName() },
                email = signedInEmail,
                designation = activation.designation.ifBlank { activation.role.hindiLabel },
                staffUniqueIdOverride = activation.employeeCode,
                mobileNumber = activation.mobileNumber,
                employeeId = activation.employeeCode,
                assignedClass = activation.assignedClass,
                assignedSection = activation.assignedSection,
                assignedSubjects = activation.assignedSubjects
            )

            // Record immutable activation audit trail
            writeAuditEntry(
                ownerId = activation.centralOwnerId,
                action = AuditLogAction.TEACHER_ACCOUNT_ACTIVATED,
                actorRole = activation.role,
                targetUid = uid,
                targetName = activation.fullName,
                targetEmail = signedInEmail,
                details = "Imported teacher activated Google Auth account (Staff ID: ${activation.employeeCode.ifBlank { "N/A" }})"
            )

            Result.success(
                WorkspaceAccessState.Approved(
                    centralOwnerId = activation.centralOwnerId,
                    role = activation.role,
                    profile = profile
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "staff_profiles")
            Result.failure(e)
        }
    }

    /**
     * Backward-compatible wrapper retained for legacy callers; strictly delegates to
     * [resolveWorkspaceAccessState] and NEVER auto-creates a Principal profile.
     */
    suspend fun ensureWorkspaceInitialized(): Result<StaffProfile> {
        return resolveWorkspaceAccessState().mapCatching { state ->
            when (state) {
                is WorkspaceAccessState.Approved -> state.profile
                else -> throw IllegalStateException("खाता अनुमोदन लंबित है। (Account approval required.)")
            }
        }
    }

    private suspend fun publishPrimarySchoolDirectoryIfNeeded(
        ownerId: String,
        schoolName: String,
        academicSession: String,
        schoolId: String
    ) {
        val docRef = db.collection(TeacherApprovalRepository.COLLECTION_SCHOOL_DIRECTORY)
            .document(TeacherApprovalRepository.PRIMARY_SCHOOL_DOC_ID)
        val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
        if (existing != null && existing.exists()) {
            val existingOwner = existing.getString("ownerId").orEmpty()
            if (existingOwner.isNotBlank() && existingOwner != ownerId) {
                return // Preserve existing central school pointer!
            }
        }
        val payload = mapOf(
            "schoolId" to schoolId.ifBlank { DEFAULT_SCHOOL_ID }.take(80),
            "ownerId" to ownerId,
            "schoolName" to schoolName.ifBlank { SCHOOL_FULL_NAME_HI }.take(180),
            "schoolNameEn" to SCHOOL_FULL_NAME_EN.take(180),
            "academicSession" to academicSession.ifBlank { "2026-27" }.take(30),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload)) }
    }

    private suspend fun ensureApprovedStaffProfile(
        uid: String,
        ownerId: String,
        role: StaffRole,
        displayName: String,
        email: String,
        designation: String,
        staffUniqueIdOverride: String = "",
        mobileNumber: String = "",
        employeeId: String = "",
        assignedClass: String = "",
        assignedSection: String = "",
        assignedClasses: List<String> = emptyList(),
        assignedSections: List<String> = emptyList(),
        assignedSubjects: List<String> = emptyList(),
        responsibilities: String = "",
        canMarkAttendance: Boolean = true,
        canAccessStudents: Boolean = true,
        existingProfile: StaffProfile? = null
    ): StaffProfile {
        val docRef = db.collection("staff_profiles").document(uid)
        val loaded = existingProfile ?: FirestoreCacheConfigurator.safeGetDocument(docRef)?.let { snap ->
            if (snap.exists()) {
                snap.toObject(StaffProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
        }

        val uniqueId = staffUniqueIdOverride.ifBlank {
            loaded?.staffUniqueId?.ifBlank { StaffProfile.generateUniqueId(role, uid) }
                ?: StaffProfile.generateUniqueId(role, uid)
        }

        if (loaded != null && loaded.ownerId == ownerId) {
            val needsProfileUpgrade = loaded.staffUniqueId.isBlank() ||
                (role == StaffRole.SUPER_ADMIN && loaded.role != StaffRole.SUPER_ADMIN.name)
            if (needsProfileUpgrade) {
                runCatching {
                    val patch = mutableMapOf<String, Any>(
                        "staffUniqueId" to uniqueId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (role == StaffRole.SUPER_ADMIN && loaded.role != StaffRole.SUPER_ADMIN.name) {
                        patch["role"] = StaffRole.SUPER_ADMIN.name
                        patch["designation"] = loaded.designation.ifBlank { "सुपर एडमिन (Super Admin)" }
                    }
                    FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(patch))
                }
            }
            runCatching {
                authRoleService.ensureOwnUserRoleRecord(
                    ownerId = ownerId,
                    resolvedRole = role,
                    displayName = loaded.displayName.ifBlank { displayName },
                    email = loaded.email.ifBlank { email }
                )
            }
            syncLoggedInTeacherAuthLinks(
                uid = uid,
                ownerId = ownerId,
                email = loaded.email.ifBlank { email }
            )
            return loaded.copy(
                staffUniqueId = uniqueId,
                role = role.name,
                assignedClasses = loaded.assignedClasses.ifEmpty { assignedClasses },
                assignedSections = loaded.assignedSections.ifEmpty { assignedSections },
                assignedSubjects = loaded.assignedSubjects.ifEmpty { assignedSubjects },
                responsibilities = loaded.responsibilities.ifBlank { responsibilities },
                employeeId = loaded.employeeId.ifBlank { employeeId },
                canMarkAttendance = loaded.canMarkAttendance && canMarkAttendance,
                canAccessStudents = loaded.canAccessStudents && canAccessStudents
            )
        }

        val profileMap = buildMap<String, Any> {
            put("userId", uid)
            put("ownerId", ownerId)
            put("staffUniqueId", uniqueId)
            put("displayName", displayName.trim().ifBlank { "Staff" }.take(100))
            put("email", email.trim().lowercase().take(150))
            put("role", role.name)
            put("designation", designation.trim().ifBlank { role.hindiLabel }.take(80))
            put("assignedClass", assignedClass.trim().take(20))
            put("assignedSection", assignedSection.trim().take(10))
            put("mobileNumber", mobileNumber.trim().take(20))
            put("accountStatus", AccountStatus.APPROVED.name)
            put("employeeId", employeeId.trim().take(40))
            put("assignedClasses", assignedClasses)
            put("assignedSections", assignedSections)
            put("assignedSubjects", assignedSubjects)
            put("responsibilities", responsibilities.trim().take(250))
            put("canMarkAttendance", canMarkAttendance)
            put("canAccessStudents", canAccessStudents)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(profileMap)) }
        runCatching {
            authRoleService.ensureOwnUserRoleRecord(
                ownerId = ownerId,
                resolvedRole = role,
                displayName = displayName,
                email = email
            )
        }
        syncLoggedInTeacherAuthLinks(
            uid = uid,
            ownerId = ownerId,
            email = email
        )
        return StaffProfile(
            id = uid,
            userId = uid,
            ownerId = ownerId,
            staffUniqueId = uniqueId,
            displayName = displayName.trim().ifBlank { "Staff" },
            email = email.trim().lowercase(),
            role = role.name,
            designation = designation.trim().ifBlank { role.hindiLabel },
            assignedClass = assignedClass.trim(),
            assignedSection = assignedSection.trim(),
            mobileNumber = mobileNumber.trim(),
            accountStatus = AccountStatus.APPROVED.name,
            employeeId = employeeId.trim(),
            assignedClasses = assignedClasses,
            assignedSections = assignedSections,
            assignedSubjects = assignedSubjects,
            responsibilities = responsibilities.trim(),
            canMarkAttendance = canMarkAttendance,
            canAccessStudents = canAccessStudents
        )
    }

    /**
     * Backfills `teacherAuthUid` onto any active `class_teacher_assignments` and
     * `teacher_subject_mappings` that were created by Admin using the imported teacher's email
     * before the teacher's first Google Sign-In. Prevents `PERMISSION_DENIED` on attendance & students.
     */
    private suspend fun syncLoggedInTeacherAuthLinks(
        uid: String,
        ownerId: String,
        email: String
    ) {
        val cleanEmail = email.trim().lowercase()
        if (uid.isBlank() || ownerId.isBlank() || !cleanEmail.contains("@")) return
        val batchOps = mutableListOf<BatchWriteOp>()
        runCatching {
            val ctDocs = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("class_teacher_assignments")
                    .whereEqualTo("ownerId", ownerId)
                    .whereEqualTo("teacherEmail", cleanEmail)
            )?.documents.orEmpty()
            for (doc in ctDocs) {
                if (doc.getString("teacherAuthUid").isNullOrBlank()) {
                    batchOps += BatchWriteOp.Update(
                        doc.reference,
                        mapOf(
                            "teacherAuthUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
        }
        runCatching {
            val smDocs = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("teacher_subject_mappings")
                    .whereEqualTo("ownerId", ownerId)
                    .whereEqualTo("teacherEmail", cleanEmail)
            )?.documents.orEmpty()
            for (doc in smDocs) {
                if (doc.getString("teacherAuthUid").isNullOrBlank()) {
                    batchOps += BatchWriteOp.Update(
                        doc.reference,
                        mapOf(
                            "teacherAuthUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
        }
        if (batchOps.isNotEmpty()) {
            runCatching { FirestoreCacheConfigurator.commitBatchedWrites(db, batchOps) }
        }
    }

    private suspend fun ensureSettingsDocExists(ownerId: String) {
        val docRef = db.collection("school_settings").document(ownerId)
        val snap = FirestoreCacheConfigurator.safeGetDocument(docRef)
        if (snap == null || !snap.exists()) {
            val payload = mapOf(
                "ownerId" to ownerId,
                "authorizedUids" to listOf(ownerId),
                "schoolName" to SCHOOL_FULL_NAME_HI,
                "academicSession" to "2026-27",
                "schoolId" to DEFAULT_SCHOOL_ID,
                "adminNotificationEmails" to emptyList<String>(),
                "teacherCanAddStudent" to true,
                "teacherCanDeleteStudent" to false,
                "teacherCanEditBasicInfo" to true,
                "teacherCanEditContactAddress" to true,
                "teacherCanEditGovernmentIds" to false,
                "teacherCanEditAcademicTransport" to true,
                "teacherCanUploadPhotoDocs" to true,
                "teacherCanMarkAttendance" to true,
                "teacherCanExportReports" to true,
                "teacherCanSendWhatsApp" to true,
                "teacherCanTrackLocation" to true,
                "staffCanViewStudents" to true,
                "staffCanEditContact" to false,
                "staffCanSendWhatsApp" to false,
                "staffCanTrackLocation" to true,
                "studentParentCanViewAttendance" to true,
                "studentParentCanShareLocation" to true,
                "studentParentCanEditContact" to false,
                "teacherCanViewDocuments" to true,
                "teacherCanUploadDocuments" to true,
                "teacherCanDeleteDocuments" to false,
                "studentCanViewDocuments" to true,
                "studentCanUploadDocuments" to false,
                "studentCanDeleteDocuments" to false,
                "staffCanViewDocuments" to false,
                "staffCanUploadDocuments" to false,
                "staffCanDeleteDocuments" to false,
                "restrictedDocTypesForStudents" to listOf("AADHAAR_CARD", "CASTE_CERTIFICATE"),
                "restrictedDocTypesForTeachers" to emptyList<String>(),
                "customClasses" to SCHOOL_CLASSES,
                "customSections" to SCHOOL_SECTIONS,
                "roleByUid" to mapOf(ownerId to StaffRole.PRINCIPAL.name),
                "classWhatsAppGroups" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
        }
    }

    // --- REALTIME OBSERVATION STREAMS ---

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeSchoolSettings(userId: String): Flow<SchoolSettings?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val email = currentUserEmail().trim().lowercase()
        val path = "school_settings"
        emitAll(
            db.collection(path)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.toObjects(
                        SchoolSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    list.firstOrNull { it.ownerId == uid } ?: list.firstOrNull()
                }
                .flatMapLatest { byUid ->
                    if (byUid != null || email.isBlank()) {
                        flowOf(byUid)
                    } else {
                        db.collection(path)
                            .whereArrayContains("authorizedEmails", email)
                            .snapshots()
                            .map { snap ->
                                snap.toObjects(
                                    SchoolSettings::class.java,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                ).firstOrNull()
                            }
                            .catch { emit(null) }
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeRegisteredUsers(userId: String, ownerId: String): Flow<List<RegisteredUser>> =
        userRegistrationRepository.observeRegisteredUsers(userId, ownerId)

    suspend fun verifyRegisteredUserCredentials(
        ownerId: String,
        identifier: String,
        plainPassword: String
    ): Result<RegisteredUser> =
        userRegistrationRepository.verifyUserCredentials(ownerId, identifier, plainPassword)

    fun observeCurrentUserAuthRole(): Flow<com.example.auth.UserAuthRoleProfile?> =
        authRoleService.observeCurrentUserRoleProfile()

    fun observeStaffProfile(userId: String): Flow<StaffProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val path = "staff_profiles/$uid"
        emitAll(
            db.collection("staff_profiles")
                .document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            StaffProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeSchoolStaffProfiles(userId: String, ownerId: String): Flow<List<StaffProfile>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = ownerId.ifBlank { uid }
        val path = "staff_profiles"
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "staff_profiles_$targetOwner",
                collectionGroup = path,
                queryProvider = { db.collection(path).whereEqualTo("ownerId", targetOwner) },
                mapper = { snapshot ->
                    snapshot.toObjects(
                        StaffProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.displayName.lowercase() }
                },
                onError = { error -> logStreamErrorIfActive(error, OperationType.LIST, path, uid) }
            )
        )
    }

    fun observeSchoolSettingsForOwner(userId: String, schoolOwnerId: String): Flow<SchoolSettings?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim()
        if (targetOwner.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "school_settings/$targetOwner"
        emitAll(
            db.collection("school_settings")
                .document(targetOwner)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            SchoolSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    emit(null)
                }
        )
    }

    fun observeLocationCheckIns(
        userId: String,
        schoolOwnerId: String = "",
        isAdminOrPrincipal: Boolean = false
    ): Flow<List<LocationCheckIn>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        val path = "location_checkins"
        val cacheScope = if (isAdminOrPrincipal) "all" else uid
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "location_checkins_${targetOwner}_$cacheScope",
                collectionGroup = path,
                queryProvider = {
                    val base = db.collection(path).whereEqualTo("ownerId", targetOwner)
                    val scoped = if (isAdminOrPrincipal) base else base.whereEqualTo("userId", uid)
                    scoped.orderBy("capturedAtMillis", Query.Direction.DESCENDING).limit(60)
                },
                mapper = { snapshot ->
                    snapshot.toObjects(
                        LocationCheckIn::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.capturedAtMillis }
                },
                onError = { error -> logStreamErrorIfActive(error, OperationType.LIST, path, uid) }
            )
        )
    }

    suspend fun loadLocationCheckInsPage(
        userId: String,
        schoolOwnerId: String = "",
        isAdminOrPrincipal: Boolean = false,
        pageSize: Int = 40,
        startAfterCursor: DocumentSnapshot? = null
    ): Result<FirestorePageResult<LocationCheckIn>> = runCatching {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        val path = "location_checkins"
        val cacheKey = if (isAdminOrPrincipal) "${path}_admin_$targetOwner" else "${path}_self_${targetOwner}_$uid"
        FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = cacheKey,
            collectionGroup = path,
            pageSize = pageSize,
            cursor = startAfterCursor,
            queryProvider = {
                val base = db.collection(path).whereEqualTo("ownerId", targetOwner)
                val scoped = if (isAdminOrPrincipal) base else base.whereEqualTo("userId", uid)
                scoped.orderBy("capturedAtMillis", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    doc.toObject(
                        LocationCheckIn::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            },
            onError = { error -> logStreamErrorIfActive(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeBusRoutesWithDuplicateCount(
        userId: String,
        schoolOwnerId: String = ""
    ): Flow<Pair<List<BusRoute>, Int>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        val path = "bus_routes"
        emitAll(
            FirestoreCachedQueryStore.observeCachedQuery(
                cacheKey = "bus_routes_$targetOwner",
                collectionGroup = path,
                queryProvider = { db.collection(path).whereEqualTo("ownerId", targetOwner) },
                mapper = { snapshot ->
                    val raw = snapshot.toObjects(
                        BusRoute::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val unique = com.example.util.BusRouteDeduplicator.deduplicate(raw)
                    val dupCount = (raw.size - unique.size).coerceAtLeast(0)
                    unique to dupCount
                },
                emptyValue = emptyList<BusRoute>() to 0,
                onError = { error -> logStreamErrorIfActive(error, OperationType.LIST, path, uid) }
            )
        )
    }

    fun observeBusRoutes(userId: String, schoolOwnerId: String = ""): Flow<List<BusRoute>> =
        observeBusRoutesWithDuplicateCount(userId, schoolOwnerId).map { it.first }

    fun observeTransportAttendance(userId: String, schoolOwnerId: String = ""): Flow<List<TransportAttendanceRecord>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        val path = "transport_attendance"
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "transport_attendance_$targetOwner",
                collectionGroup = path,
                queryProvider = { db.collection(path).whereEqualTo("ownerId", targetOwner) },
                mapper = { snapshot ->
                    snapshot.toObjects(
                        TransportAttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                },
                onError = { error -> logStreamErrorIfActive(error, OperationType.LIST, path, uid) }
            )
        )
    }

    /**
     * Route-scoped transport attendance stream for Bus In-Charge, Driver, and Conductor roles,
     * aligned with backend Firestore Security Rules that enforce assignment-scoped reads.
     */
    fun observeTransportAttendanceForRoutes(
        userId: String,
        schoolOwnerId: String,
        assignedRouteIds: List<String>
    ): Flow<List<TransportAttendanceRecord>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        val cleanIds = assignedRouteIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
        if (cleanIds.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        val path = "transport_attendance"
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "transport_att_routes_${targetOwner}_${cleanIds.sorted().joinToString(",")}",
                collectionGroup = path,
                queryProvider = {
                    db.collection(path)
                        .whereEqualTo("ownerId", targetOwner)
                        .whereIn("routeId", cleanIds)
                },
                mapper = { snapshot ->
                    snapshot.toObjects(
                        TransportAttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                },
                onError = { error -> logStreamErrorIfActive(error, OperationType.LIST, path, uid) }
            )
        )
    }

    fun observeBusLiveLocations(userId: String, schoolOwnerId: String = ""): Flow<List<BusLiveLocation>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        val path = "bus_live_locations"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerId", targetOwner)
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BusLiveLocation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.capturedAtMillis }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    emit(emptyList())
                }
        )
    }

    fun observeBusGpsDevices(userId: String, schoolOwnerId: String = ""): Flow<List<BusGpsDevice>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        val path = "bus_gps_devices"
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "bus_gps_devices_$targetOwner",
                collectionGroup = path,
                queryProvider = { db.collection(path).whereEqualTo("ownerId", targetOwner) },
                mapper = { snapshot ->
                    snapshot.toObjects(
                        BusGpsDevice::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.lastVerifiedAtMillis }
                },
                onError = { error -> logStreamErrorIfActive(error, OperationType.LIST, path, uid) }
            )
        )
    }

    suspend fun saveLocationCheckIn(
        ownerId: String,
        authorizedUids: List<String>,
        subjectName: String,
        subjectRole: StaffRole,
        className: String,
        section: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        addressNote: String,
        capturedAtMillis: Long
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val checkInId = sanitizeId("${uid}_${subjectRole.name}_${capturedAtMillis}")
        val docPath = "location_checkins/$checkInId"
        return try {
            require(latitude in -90.0..90.0 && longitude in -180.0..180.0) { "अमान्य GPS निर्देशांक।" }
            val safeAuthorized = (authorizedUids + ownerId + uid).distinct().take(50)
            val payload = mapOf(
                "ownerId" to ownerId,
                "authorizedUids" to safeAuthorized,
                "userId" to uid,
                "subjectName" to subjectName.trim().ifBlank { currentUserName() }.take(120),
                "subjectRole" to subjectRole.name,
                "className" to className.trim().take(20),
                "section" to section.trim().take(10),
                "latitude" to latitude,
                "longitude" to longitude,
                "accuracyMeters" to accuracyMeters.coerceIn(0.0, 100000.0),
                "addressNote" to addressNote.trim().take(200),
                "capturedAtMillis" to capturedAtMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("location_checkins").document(checkInId).set(payload)
            )
            FirestoreCachedQueryStore.invalidateCollection("location_checkins")
            Result.success(checkInId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveClassWhatsAppGroup(
        ownerId: String,
        classKey: String,
        groupUrl: String,
        existingGroups: Map<String, String>
    ): Result<Unit> {
        val docPath = "school_settings/$ownerId"
        return try {
            requireUserId()
            val cleanedKey = classKey.trim().take(30)
            require(cleanedKey.isNotBlank()) { "कक्षा-सेक्शन चुनें।" }
            val updatedMap = existingGroups.toMutableMap()
            val trimmedUrl = groupUrl.trim()
            if (trimmedUrl.isBlank()) {
                updatedMap.remove(cleanedKey)
            } else {
                updatedMap[cleanedKey] = trimmedUrl.take(250)
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("school_settings").document(ownerId).update(
                    mapOf(
                        "classWhatsAppGroups" to updatedMap,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOwnStaffProfile(
        displayName: String,
        designation: String,
        dateOfBirth: String,
        mobileNumber: String,
        photoBase64: String? = null
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docPath = "staff_profiles/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName.trim().ifBlank { currentUserName() }.take(100),
                "designation" to designation.trim().take(80),
                "dateOfBirth" to dateOfBirth.trim().take(20),
                "mobileNumber" to mobileNumber.trim().take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photoBase64 != null) {
                updates["photoBase64"] = photoBase64.take(340000)
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("staff_profiles").document(uid).update(updates)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Persists the authenticated user's selected eye-friendly theme (`preferredTheme`)
     * to both `users/{uid}` and `staff_profiles/{uid}` (whichever exists) so it stays
     * synchronized across logins and devices for every user role.
     */
    suspend fun saveUserPreferredTheme(themeOption: com.example.util.AppThemeOption): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            val payload = mapOf(
                "preferredTheme" to themeOption.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            var updatedAny = false
            runCatching {
                val userRef = db.collection("users").document(uid)
                if (FirestoreCacheConfigurator.safeGetDocument(userRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(userRef.update(payload))
                    updatedAny = true
                }
            }
            runCatching {
                val staffRef = db.collection("staff_profiles").document(uid)
                if (FirestoreCacheConfigurator.safeGetDocument(staffRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(staffRef.update(payload))
                    updatedAny = true
                }
            }
            if (!updatedAny) {
                // Best-effort offline/cache write if document hasn't been fetched yet
                runCatching {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        db.collection("staff_profiles").document(uid).update(payload)
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    /**
     * Persists the authenticated user's selected global Display Zoom (`preferredZoomScale`, 0.85..1.50)
     * to both `users/{uid}` and `staff_profiles/{uid}` so it stays synchronized across devices.
     */
    suspend fun saveUserPreferredZoomScale(zoomScale: Float): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val clamped = com.example.util.DisplayZoomOption.clampScale(zoomScale).toDouble()
        return try {
            val payload = mapOf(
                "preferredZoomScale" to clamped,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            var updatedAny = false
            runCatching {
                val userRef = db.collection("users").document(uid)
                if (FirestoreCacheConfigurator.safeGetDocument(userRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(userRef.update(payload))
                    updatedAny = true
                }
            }
            runCatching {
                val staffRef = db.collection("staff_profiles").document(uid)
                if (FirestoreCacheConfigurator.safeGetDocument(staffRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(staffRef.update(payload))
                    updatedAny = true
                }
            }
            if (!updatedAny) {
                runCatching {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        db.collection("staff_profiles").document(uid).update(payload)
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    /**
     * Enables ANY authenticated user role (Super Admin, Principal, Vice Principal, Wing In-charge,
     * Teacher, Staff, Student, Parent) to upload, update (with background removal), or remove
     * their own profile photo cleanly across `staff_profiles/{uid}` and `users/{uid}`.
     */
    suspend fun saveOwnProfilePhoto(
        photoBase64: String,
        thumbnailBase64: String,
        ownerId: String = "",
        email: String = ""
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanPhoto = photoBase64.trim().take(340000)
        val cleanThumb = thumbnailBase64.trim().take(60000)
        return try {
            val payload = mapOf(
                "photoBase64" to cleanPhoto,
                "photoThumbnailBase64" to cleanThumb,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            var wroteAny = false
            var lastErr: Exception? = null

            val staffRef = db.collection("staff_profiles").document(uid)
            try {
                if (FirestoreCacheConfigurator.safeGetDocument(staffRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(staffRef.update(payload))
                    wroteAny = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastErr = e
            }

            val userRef = db.collection("users").document(uid)
            try {
                if (FirestoreCacheConfigurator.safeGetDocument(userRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(userRef.update(payload))
                    wroteAny = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (lastErr == null) lastErr = e
            }

            // If user is also in staff_records and is authorized to update it (e.g. Admin/SuperAdmin),
            // best-effort mirror so Staff Directory & Staff ID Card stay in sync immediately.
            val cleanOwner = ownerId.trim()
            val cleanEmail = email.trim().lowercase()
            if (cleanOwner.isNotBlank() && cleanEmail.isNotBlank()) {
                val staffDocs = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection("staff_records")
                        .whereEqualTo("ownerId", cleanOwner)
                        .whereEqualTo("email", cleanEmail)
                        .limit(3)
                )
                staffDocs?.documents.orEmpty().forEach { doc ->
                    runCatching {
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            doc.reference.update(
                                mapOf(
                                    "photoBase64" to cleanPhoto,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
            }

            if (wroteAny) {
                Result.success(Unit)
            } else {
                val err = lastErr ?: IllegalStateException("प्रोफ़ाइल दस्तावेज़ नहीं मिला। कृपया पुनः लॉगिन करें।")
                handleFirestoreError(err, OperationType.UPDATE, "staff_profiles/$uid")
                Result.failure(err)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "staff_profiles/$uid")
            Result.failure(e)
        }
    }

    fun observeStudents(userId: String): Flow<List<Student>> =
        studentRepository.observeStudents(userId)

    fun observeStudentsByClass(
        userId: String,
        className: String,
        section: String? = null
    ): Flow<List<Student>> =
        studentRepository.observeStudentsByClass(userId, className, section)

    fun observeStudentById(userId: String, studentId: String): Flow<Student?> =
        studentRepository.observeStudentById(userId, studentId)

    fun observeFilteredStudents(
        userId: String,
        query: String = "",
        className: String? = null,
        section: String? = null
    ): Flow<List<Student>> =
        studentRepository.observeFilteredStudents(userId, query, className, section)

    suspend fun getStudents(userId: String): Result<List<Student>> =
        studentRepository.getStudents(userId)

    suspend fun searchStudents(
        userId: String,
        query: String = "",
        className: String? = null,
        section: String? = null
    ): Result<List<Student>> =
        studentRepository.searchStudents(userId, query, className, section)

    suspend fun scanStudentsMissingInfo(
        userId: String,
        className: String? = null,
        section: String? = null,
        schoolOwnerId: String? = null
    ): Result<MissingInfoScanReport> =
        studentRepository.scanStudentsMissingInfo(userId, className, section, schoolOwnerId)

    suspend fun getStudentsByClass(
        userId: String,
        className: String,
        section: String? = null
    ): Result<List<Student>> =
        studentRepository.getStudentsByClass(userId, className, section)

    suspend fun getStudentById(studentId: String): Result<Student?> =
        studentRepository.getStudentById(studentId)

    suspend fun findStudentByRollNumber(
        userId: String,
        className: String,
        section: String,
        rollNo: String
    ): Result<Student?> =
        studentRepository.findStudentByRollNumber(userId, className, section, rollNo)

    fun observeAttendanceRecords(userId: String): Flow<List<AttendanceRecord>> =
        attendanceRepository.observeAttendanceRecords(userId)

    fun observeAttendanceByDate(userId: String, dateIso: String): Flow<List<AttendanceRecord>> =
        attendanceRepository.observeAttendanceByDate(userId, dateIso)

    suspend fun getAttendanceRecords(userId: String): Result<List<AttendanceRecord>> =
        attendanceRepository.getAttendanceRecords(userId)

    suspend fun getAttendanceForClassAndDate(
        ownerId: String,
        dateIso: String,
        className: String,
        section: String
    ): Result<AttendanceRecord?> =
        attendanceRepository.getAttendanceForClassAndDate(ownerId, dateIso, className, section)

    fun observeStudentsForSchool(userId: String, schoolOwnerId: String): Flow<List<Student>> =
        studentRepository.observeStudentsForSchool(userId, schoolOwnerId)

    fun observeStudentsForClassSections(
        userId: String,
        schoolOwnerId: String,
        classSections: List<com.example.util.ClassSectionKey>
    ): Flow<List<Student>> =
        studentRepository.observeStudentsForClassSections(userId, schoolOwnerId, classSections)

    fun observeStudentsByIds(
        userId: String,
        schoolOwnerId: String,
        studentIds: List<String>
    ): Flow<List<Student>> =
        studentRepository.observeStudentsByIds(userId, schoolOwnerId, studentIds)

    fun observeAttendanceForSchool(userId: String, schoolOwnerId: String): Flow<List<AttendanceRecord>> =
        attendanceRepository.observeAttendanceForSchool(userId, schoolOwnerId)

    fun observeDocuments(
        userId: String,
        schoolOwnerId: String = "",
        studentId: String? = null
    ): Flow<List<StudentDocument>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        val targetStudent = studentId?.trim()?.takeIf { it.isNotBlank() }
        val path = "student_documents"
        emitAll(
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = if (targetStudent != null) "student_documents_${targetOwner}_$targetStudent" else "student_documents_$targetOwner",
                collectionGroup = path,
                queryProvider = {
                    val base = db.collection(path).whereEqualTo("ownerId", targetOwner)
                    val filtered = if (targetStudent != null) base.whereEqualTo("studentId", targetStudent) else base
                    filtered.orderBy("createdAt", Query.Direction.DESCENDING).limit(60)
                },
                mapper = { snapshot ->
                    snapshot.toObjects(
                        StudentDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                },
                onError = { error -> logStreamErrorIfActive(error, OperationType.LIST, path, uid) }
            )
        )
    }

    suspend fun loadDocumentsPage(
        schoolOwnerId: String,
        studentId: String? = null,
        pageSize: Int = 40,
        cursor: DocumentSnapshot? = null
    ): Result<FirestoreCachedQueryStore.FirestorePageResult<StudentDocument>> = runCatching {
        val uid = requireUserId()
        val targetOwner = schoolOwnerId.trim().ifBlank { uid }
        val targetStudent = studentId?.trim()?.takeIf { it.isNotBlank() }
        val path = "student_documents"
        FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = if (targetStudent != null) "docs_${targetOwner}_$targetStudent" else "docs_$targetOwner",
            collectionGroup = path,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                val base = db.collection(path).whereEqualTo("ownerId", targetOwner)
                val filtered = if (targetStudent != null) base.whereEqualTo("studentId", targetStudent) else base
                filtered.orderBy("createdAt", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { snap ->
                    snap.toObject(StudentDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            },
            onError = { error -> logStreamErrorIfActive(error, OperationType.LIST, path, uid) }
        )
    }

    /**
     * Fetches the full base64 document payload on demand from `student_document_blobs/{docId}`
     * (falling back cleanly to legacy inline `doc.contentBase64` when already present).
     */
    suspend fun getStudentDocumentContent(document: StudentDocument): Result<String> = runCatching {
        val inline = document.contentBase64.trim()
        if (inline.isNotBlank()) return@runCatching inline
        val docId = document.id.trim()
        if (docId.isBlank()) return@runCatching ""
        val blobSnap = FirestoreCacheConfigurator.getCacheFirst(
            db.collection("student_document_blobs").document(docId)
        )
        blobSnap?.getString("contentBase64").orEmpty().trim()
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

    // --- STUDENT CRUD & BULK IMPORT (Delegated to StudentRepository) ---

    suspend fun createStudent(
        student: Student,
        ownerId: String,
        authorizedUids: List<String>
    ): Result<String> = studentRepository.createStudent(student, ownerId, authorizedUids)

    suspend fun importStudentsBatch(
        students: List<Student>,
        ownerId: String,
        authorizedUids: List<String>
    ): Result<Int> = studentRepository.importStudentsBatch(students, ownerId, authorizedUids)

    suspend fun getStudentsForSchool(
        userId: String,
        schoolOwnerId: String
    ): Result<List<Student>> = studentRepository.getStudentsForSchool(userId, schoolOwnerId)

    suspend fun getStudentFullMedia(studentId: String): Result<Pair<String, String>> =
        studentRepository.getStudentFullMedia(studentId)

    suspend fun reconcileStudentsBatch(
        updates: List<Pair<Student, Student>>,
        additions: List<Student>,
        ownerId: String,
        authorizedUids: List<String>,
        effectiveRoleOverride: StaffRole? = null
    ): Result<Pair<Int, Int>> = studentRepository.reconcileStudentsBatch(
        updates = updates,
        additions = additions,
        ownerId = ownerId,
        authorizedUids = authorizedUids,
        effectiveRoleOverride = effectiveRoleOverride
    )

    suspend fun updateStudent(
        existing: Student,
        updated: Student,
        effectiveRoleOverride: StaffRole? = null
    ): Result<Unit> =
        studentRepository.updateStudent(existing, updated, effectiveRoleOverride)

    suspend fun deleteStudent(
        studentId: String,
        effectiveRoleOverride: StaffRole? = null
    ): Result<Unit> =
        studentRepository.deleteStudent(studentId, effectiveRoleOverride)

    suspend fun bulkUpdateMinorityStatus(
        ownerId: String,
        actorRole: StaffRole,
        actorName: String,
        actorEmail: String,
        updates: List<Triple<String, Boolean, String>>,
        summaryDetails: String,
        effectiveRoleOverride: StaffRole? = null,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Result<Int> {
        val result = studentRepository.bulkUpdateMinorityStatus(
            ownerId = ownerId,
            updates = updates,
            effectiveRoleOverride = effectiveRoleOverride,
            onProgress = onProgress
        )
        if (result.isSuccess) {
            val count = result.getOrDefault(0)
            if (count > 0) {
                runCatching {
                    recordSecurityAuditLog(
                        ownerId = ownerId,
                        action = com.example.data.model.AuditLogAction.STUDENT_RECONCILIATION,
                        actorRole = actorRole,
                        actorName = actorName,
                        targetUid = ownerId,
                        targetName = "Minority Category Bulk Update",
                        targetEmail = actorEmail,
                        details = summaryDetails.ifBlank {
                            "Bulk tagged $count student(s) Minority Category in Firestore via atomic writeBatch."
                        }.take(500)
                    )
                }
            }
        }
        return result
    }

    // --- DOCUMENTS CRUD ---

    suspend fun uploadStudentDocument(
        student: Student,
        docType: String,
        title: String,
        fileName: String,
        mimeType: String,
        fileSizeBytes: Long,
        contentBase64: String
    ): Result<String> {
        var docPath = "student_documents"
        return try {
            val uid = requireUserId()
            require(student.id.isNotBlank()) { "विद्यार्थी आईडी आवश्यक है।" }
            require(fileSizeBytes <= 600_000L && contentBase64.length <= 650_000) {
                "फ़ाइल का आकार 450 KB से अधिक है। कृपया छोटा या कंप्रेस्ड दस्तावेज़ चुनें।"
            }

            val docRef = db.collection("student_documents").document()
            val blobRef = db.collection("student_document_blobs").document(docRef.id)
            docPath = docRef.path
            val safeAuthorized = (student.authorizedUids + student.ownerId).distinct().take(50)

            val metaPayload = mapOf(
                "ownerId" to student.ownerId,
                "authorizedUids" to safeAuthorized,
                "studentId" to student.id,
                "studentName" to student.name.take(120),
                "docType" to docType,
                "title" to title.trim().ifBlank { fileName }.take(120),
                "fileName" to fileName.trim().take(160),
                "mimeType" to mimeType.take(80),
                "fileSizeBytes" to fileSizeBytes,
                "contentBase64" to "",
                "uploadedByUid" to uid,
                "uploadedByName" to currentUserName(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val blobPayload = mapOf(
                "ownerId" to student.ownerId,
                "authorizedUids" to safeAuthorized,
                "studentId" to student.id,
                "docType" to docType,
                "contentBase64" to contentBase64,
                "uploadedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(docRef, metaPayload)
            batch.set(blobRef, blobPayload)
            FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())

            // Increment documentCount and sync document reference placeholders on student record
            val studentDocUpdates = mutableMapOf<String, Any>(
                "documentCount" to FieldValue.increment(1L),
                "documentRefs" to (student.documentRefs + (docType to docRef.id)).entries
                    .take(20)
                    .associate { (k, v) -> k to v },
                "updatedByUid" to uid,
                "updatedByName" to currentUserName(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (docType == "AADHAAR_CARD") {
                studentDocUpdates["aadhaarCardDocRef"] = docRef.id
            } else if (docType == "PREVIOUS_MARKSHEET") {
                studentDocUpdates["previousMarksheetDocRef"] = docRef.id
            }
            // Sync denormalized document counter on student record when caller has student-edit privileges
            runCatching {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    db.collection("students").document(student.id).update(studentDocUpdates)
                )
            }
            FirestoreCachedQueryStore.invalidateCollection("student_documents")
            FirestoreCachedQueryStore.invalidateCollection("students")

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudentDocument(document: StudentDocument): Result<Unit> {
        val docPath = "student_documents/${document.id}"
        return try {
            val uid = requireUserId()
            require(document.id.isNotBlank()) { "अमान्य दस्तावेज़ आईडी।" }
            val delBatch = db.batch()
            delBatch.delete(db.collection("student_documents").document(document.id))
            delBatch.delete(db.collection("student_document_blobs").document(document.id))
            FirestoreCacheConfigurator.awaitOfflineSafe(delBatch.commit())

            if (document.studentId.isNotBlank()) {
                val studentDoc = FirestoreCacheConfigurator.safeGetDocument(
                    db.collection("students").document(document.studentId)
                )
                val currentCount = studentDoc?.getLong("documentCount") ?: 0L
                if (studentDoc != null && studentDoc.exists()) {
                    val updates = mutableMapOf<String, Any>(
                        "updatedByUid" to uid,
                        "updatedByName" to currentUserName(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (currentCount > 0L) {
                        updates["documentCount"] = currentCount - 1L
                    }
                    if (studentDoc.getString("aadhaarCardDocRef") == document.id) {
                        updates["aadhaarCardDocRef"] = ""
                    }
                    if (studentDoc.getString("previousMarksheetDocRef") == document.id) {
                        updates["previousMarksheetDocRef"] = ""
                    }
                    val existingRefs = (studentDoc.get("documentRefs") as? Map<*, *>)
                        ?.entries
                        ?.mapNotNull { (k, v) ->
                            val ks = k as? String
                            val vs = v as? String
                            if (ks != null && vs != null && vs != document.id) ks to vs else null
                        }
                        ?.toMap()
                    if (existingRefs != null) {
                        updates["documentRefs"] = existingRefs
                    }
                    runCatching {
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            db.collection("students").document(document.studentId).update(updates)
                        )
                    }
                }
            }
            FirestoreCachedQueryStore.invalidateCollection("student_documents")
            FirestoreCachedQueryStore.invalidateCollection("students")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- ATTENDANCE MARKING & PRINCIPAL OVERRIDE (Delegated to AttendanceRepository) ---

    suspend fun saveAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, String>,
        markedByRole: StaffRole,
        canApproveAttendance: Boolean = false
    ): Result<Unit> = attendanceRepository.saveAttendance(
        ownerId = ownerId,
        authorizedUids = authorizedUids,
        dateIso = dateIso,
        className = className,
        section = section,
        entries = entries,
        markedByRole = markedByRole,
        canApproveAttendance = canApproveAttendance
    )

    suspend fun saveSingleStudentAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        student: Student,
        dateIso: String,
        status: AttendanceStatus,
        markedByRole: StaffRole,
        canApproveAttendance: Boolean = false
    ): Result<Unit> = attendanceRepository.saveSingleStudentAttendance(
        ownerId = ownerId,
        authorizedUids = authorizedUids,
        student = student,
        dateIso = dateIso,
        status = status,
        markedByRole = markedByRole,
        canApproveAttendance = canApproveAttendance
    )

    suspend fun deleteAttendanceRecord(recordId: String): Result<Unit> =
        attendanceRepository.deleteAttendanceRecord(recordId)

    // --- PRINCIPAL PERMISSIONS & STAFF ACCESS ---

    suspend fun updateSchoolPermissions(settings: SchoolSettings): Result<Unit> {
        val docPath = "school_settings/${settings.ownerId}"
        return try {
            requireUserId()
            require(settings.ownerId.isNotBlank()) { "स्कूल आईडी उपलब्ध नहीं है।" }
            val syncedSettings = if (settings.documentRbacMatrix.isNotEmpty()) {
                com.example.util.DocumentRbacEngine.applyMatrixToSettings(settings, settings.documentRbacMatrix)
            } else {
                settings
            }
            val payload = hashMapOf<String, Any>(
                "schoolName" to syncedSettings.schoolName.trim().ifBlank { SCHOOL_FULL_NAME_HI }.take(160),
                "academicSession" to syncedSettings.academicSession.trim().ifBlank { "2026-27" }.take(30),
                "teacherCanAddStudent" to syncedSettings.teacherCanAddStudent,
                "teacherCanDeleteStudent" to syncedSettings.teacherCanDeleteStudent,
                "teacherCanEditBasicInfo" to syncedSettings.teacherCanEditBasicInfo,
                "teacherCanEditContactAddress" to syncedSettings.teacherCanEditContactAddress,
                "teacherCanEditGovernmentIds" to syncedSettings.teacherCanEditGovernmentIds,
                "teacherCanEditAcademicTransport" to syncedSettings.teacherCanEditAcademicTransport,
                "teacherCanUploadPhotoDocs" to syncedSettings.teacherCanUploadDocuments,
                "teacherCanMarkAttendance" to syncedSettings.teacherCanMarkAttendance,
                "teacherCanExportReports" to syncedSettings.teacherCanExportReports,
                "teacherCanSendWhatsApp" to syncedSettings.teacherCanSendWhatsApp,
                "teacherCanTrackLocation" to syncedSettings.teacherCanTrackLocation,
                "staffCanViewStudents" to syncedSettings.staffCanViewStudents,
                "staffCanEditContact" to syncedSettings.staffCanEditContact,
                "staffCanSendWhatsApp" to syncedSettings.staffCanSendWhatsApp,
                "staffCanTrackLocation" to syncedSettings.staffCanTrackLocation,
                "studentParentCanViewAttendance" to syncedSettings.studentParentCanViewAttendance,
                "studentParentCanShareLocation" to syncedSettings.studentParentCanShareLocation,
                "studentParentCanEditContact" to syncedSettings.studentParentCanEditContact,
                "teacherCanViewDocuments" to syncedSettings.teacherCanViewDocuments,
                "teacherCanUploadDocuments" to syncedSettings.teacherCanUploadDocuments,
                "teacherCanDeleteDocuments" to syncedSettings.teacherCanDeleteDocuments,
                "studentCanViewDocuments" to syncedSettings.studentCanViewDocuments,
                "studentCanUploadDocuments" to syncedSettings.studentCanUploadDocuments,
                "studentCanDeleteDocuments" to syncedSettings.studentCanDeleteDocuments,
                "staffCanViewDocuments" to syncedSettings.staffCanViewDocuments,
                "staffCanUploadDocuments" to syncedSettings.staffCanUploadDocuments,
                "staffCanDeleteDocuments" to syncedSettings.staffCanDeleteDocuments,
                "restrictedDocTypesForStudents" to syncedSettings.restrictedDocTypesForStudents.distinct().take(10),
                "restrictedDocTypesForTeachers" to syncedSettings.restrictedDocTypesForTeachers.distinct().take(10),
                "customClasses" to syncedSettings.effectiveClasses.distinct().take(30),
                "customSections" to syncedSettings.effectiveSections.distinct().take(20),
                "classSectionsMap" to syncedSettings.classSectionsMap.entries
                    .take(30)
                    .associate { (k, v) -> k.trim().take(20) to v.map { it.trim().uppercase().take(10) }.filter { it.isNotBlank() }.distinct().sorted().take(20) },
                "classWhatsAppGroups" to syncedSettings.classWhatsAppGroups,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (syncedSettings.documentRbacMatrix.isNotEmpty()) {
                payload["documentRbacMatrix"] = syncedSettings.documentRbacMatrix
            }
            val batch = db.batch()
            batch.update(db.collection("school_settings").document(syncedSettings.ownerId), payload)
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveClassSectionsMap(
        ownerId: String,
        classSectionsMap: Map<String, List<String>>,
        customSections: List<String>,
        customClasses: List<String>? = null
    ): Result<Unit> {
        val docPath = "school_settings/$ownerId"
        return try {
            requireUserId()
            require(ownerId.isNotBlank()) { "स्कूल आईडी उपलब्ध नहीं है।" }
            val sanitizedMap = classSectionsMap.entries
                .filter { it.key.isNotBlank() }
                .take(30)
                .associate { (cls, secs) ->
                    cls.trim().take(20) to secs.map { it.trim().uppercase().take(10) }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .sorted()
                        .take(20)
                }
            val allCustomSections = (customSections + sanitizedMap.values.flatten() + SCHOOL_SECTIONS)
                .map { it.trim().uppercase().take(10) }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
                .take(20)
            val updatePayload = mutableMapOf<String, Any>(
                "classSectionsMap" to sanitizedMap,
                "customSections" to allCustomSections,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val resolvedClasses = ((customClasses.orEmpty()) + sanitizedMap.keys + SCHOOL_CLASSES)
                .map { it.trim().take(20) }
                .filter { it.isNotBlank() }
                .distinct()
                .sortedWith(
                    compareBy(
                        { SCHOOL_CLASSES.indexOfFirst { c -> c.equals(it, ignoreCase = true) }.let { idx -> if (idx == -1) 999 else idx } },
                        { it.toIntOrNull() ?: 999 },
                        { it }
                    )
                )
                .take(30)
            if (resolvedClasses.isNotEmpty()) {
                updatePayload["customClasses"] = resolvedClasses
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("school_settings").document(ownerId).update(updatePayload)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun writeAuditEntry(
        ownerId: String,
        action: AuditLogAction,
        actorRole: StaffRole,
        targetUid: String,
        targetName: String,
        targetEmail: String = "",
        details: String
    ): Result<Unit> {
        val docPath = TeacherApprovalRepository.COLLECTION_AUDIT_LOGS
        return try {
            val uid = requireUserId()
            if (ownerId.isBlank()) return Result.success(Unit)
            val docRef = db.collection(docPath).document()
            val payload = mapOf(
                "ownerId" to ownerId.take(128),
                "action" to action.name,
                "actorUid" to uid,
                "actorName" to currentUserName().take(120),
                "actorRole" to actorRole.name,
                "targetUid" to targetUid.trim().take(128),
                "targetName" to targetName.trim().take(120),
                "targetEmail" to targetEmail.trim().lowercase().take(150),
                "details" to details.trim().take(600),
                "timestampMillis" to System.currentTimeMillis(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemberRole(
        ownerId: String,
        memberUidRaw: String,
        newRole: StaffRole,
        existingRoleMap: Map<String, String>,
        actorRole: StaffRole = StaffRole.ADMIN,
        actorEmail: String = auth.currentUser?.email.orEmpty(),
        actorName: String = auth.currentUser?.displayName.orEmpty()
    ): Result<Unit> {
        val memberUid = memberUidRaw.trim()
        val docPath = "school_settings/$ownerId"
        return try {
            val actorUid = requireUserId()
            require(memberUid.matches(Regex("^[a-zA-Z0-9_\\-]{6,128}$"))) {
                "अमान्य यूज़र UID प्रारूप।"
            }

            // Read existing profile & /users/{uid} doc FIRST so we preserve class/bus assignments
            // and enforce strict Owner / Principal role security before mutating anything.
            val profileRef = db.collection("staff_profiles").document(memberUid)
            val profileSnap = FirestoreCacheConfigurator.safeGetDocument(profileRef)
            val profileEmail = profileSnap?.getString("email").orEmpty().trim().lowercase()
            val profileName = profileSnap?.getString("displayName").orEmpty()
            val existingUserDoc = FirestoreCacheConfigurator.safeGetDocument(
                db.collection(com.example.auth.FirebaseAuthRoleService.COLLECTION_USERS)
                    .document(memberUid)
            )

            val settingsRef = db.collection("school_settings").document(ownerId)
            val settingsSnap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
            @Suppress("UNCHECKED_CAST")
            val liveRoleByUid = (settingsSnap?.get("roleByUid") as? Map<String, String>).orEmpty()
            val existingRoleRaw = liveRoleByUid[memberUid]
                ?: existingUserDoc?.getString("role")
                ?: profileSnap?.getString("role")
            val existingRole = existingRoleRaw?.let { StaffRole.safeValueOf(it) }

            val guard = com.example.util.DynamicRbacEngine.validateRoleMutation(
                actorRole = actorRole,
                actorEmail = actorEmail,
                actorUid = actorUid,
                ownerId = ownerId,
                targetUid = memberUid,
                targetEmail = profileEmail,
                targetExistingRole = existingRole,
                proposedRole = newRole
            )
            if (!guard.allowed) {
                recordSecurityAuditLog(
                    ownerId = ownerId,
                    action = com.example.data.model.AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT,
                    actorRole = actorRole,
                    actorName = actorName,
                    targetUid = memberUid,
                    targetName = profileName.ifBlank { memberUid },
                    targetEmail = profileEmail,
                    details = "Blocked role change ${existingRole?.name ?: "NONE"} -> ${newRole.name}: ${guard.denialReason.orEmpty()}"
                )
                return Result.failure(SecurityException(guard.denialReason ?: "Unauthorized role change blocked."))
            }

            val updatedRoles = (if (liveRoleByUid.isNotEmpty()) liveRoleByUid else existingRoleMap)
                .toMutableMap().apply {
                    put(memberUid, newRole.name)
                }
            val settingsPatch = hashMapOf<String, Any>(
                "authorizedUids" to FieldValue.arrayUnion(memberUid),
                "roleByUid" to updatedRoles,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (profileEmail.isNotBlank() && profileEmail.contains("@")) {
                @Suppress("UNCHECKED_CAST")
                val liveRoleByEmail = (settingsSnap?.get("roleByEmail") as? Map<String, String>).orEmpty().toMutableMap()
                liveRoleByEmail[profileEmail] = newRole.name
                settingsPatch["roleByEmail"] = liveRoleByEmail
                settingsPatch["authorizedEmails"] = FieldValue.arrayUnion(profileEmail)
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(settingsRef.update(settingsPatch))
            recordSecurityAuditLog(
                ownerId = ownerId,
                action = com.example.data.model.AuditLogAction.ROLE_CHANGED,
                actorRole = actorRole,
                actorName = actorName,
                targetUid = memberUid,
                targetName = profileName.ifBlank { memberUid },
                targetEmail = profileEmail,
                details = "Role changed from ${existingRole?.name ?: "UNSET"} to ${newRole.name}"
            )

            runCatching {
                val existingIsCt = existingUserDoc?.getBoolean("isClassTeacher") == true
                val existingCtClass = existingUserDoc?.getString("classTeacherClass").orEmpty()
                val existingCtSec = existingUserDoc?.getString("classTeacherSection").orEmpty()
                @Suppress("UNCHECKED_CAST")
                val existingClasses = (existingUserDoc?.get("assignedClasses") as? List<String>).orEmpty()
                @Suppress("UNCHECKED_CAST")
                val existingSecs = (existingUserDoc?.get("assignedSections") as? List<String>).orEmpty()
                @Suppress("UNCHECKED_CAST")
                val existingClassSecs = (existingUserDoc?.get("assignedClassSections") as? List<String>).orEmpty()
                @Suppress("UNCHECKED_CAST")
                val existingRouteIds = (existingUserDoc?.get("assignedBusRouteIds") as? List<String>).orEmpty()
                @Suppress("UNCHECKED_CAST")
                val existingRouteNos = (existingUserDoc?.get("assignedBusRouteNos") as? List<String>).orEmpty()
                val existingCanMarkClass = existingUserDoc?.getBoolean("canMarkClassAttendance") == true &&
                    (existingIsCt || existingClassSecs.isNotEmpty())

                val effectiveCanMarkClass = when {
                    newRole.isAdminOrPrincipal -> true
                    newRole == StaffRole.CLASS_TEACHER -> true
                    newRole == StaffRole.TEACHER || newRole == StaffRole.COMPUTER_OPERATOR ->
                        existingIsCt || existingCanMarkClass
                    else -> false
                }
                val effectiveCanMarkBus = newRole.isAdminOrPrincipal || newRole.isTransportCrew ||
                    existingRouteIds.isNotEmpty() || existingRouteNos.isNotEmpty()

                if (profileSnap != null && profileSnap.exists()) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        profileRef.update(
                            mapOf(
                                "ownerId" to ownerId,
                                "role" to newRole.name,
                                "designation" to newRole.hindiLabel,
                                "canMarkAttendance" to effectiveCanMarkClass,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }

                authRoleService.assignUserRoleAndAssignments(
                    ownerId = ownerId,
                    targetUid = memberUid,
                    targetEmail = profileEmail,
                    targetDisplayName = profileName,
                    spec = RoleAssignmentSpec(
                        role = newRole,
                        accountStatus = AccountStatus.APPROVED,
                        isClassTeacher = newRole == StaffRole.CLASS_TEACHER || (existingIsCt && (newRole == StaffRole.TEACHER || newRole.isAdminOrPrincipal)),
                        classTeacherClass = existingCtClass,
                        classTeacherSection = existingCtSec,
                        assignedClasses = existingClasses,
                        assignedSections = existingSecs,
                        assignedClassSections = existingClassSecs,
                        assignedBusRouteIds = existingRouteIds,
                        assignedBusRouteNos = existingRouteNos,
                        canMarkClassAttendance = effectiveCanMarkClass,
                        canMarkBusAttendance = effectiveCanMarkBus
                    )
                )

                val roleSyncOps = mutableListOf<BatchWriteOp>()
                // Keep teacher_registrations/{memberUid} in sync
                val regRef = db.collection(TeacherApprovalRepository.COLLECTION_TEACHER_REGISTRATIONS)
                    .document(memberUid)
                if (FirestoreCacheConfigurator.safeGetDocument(regRef)?.exists() == true) {
                    roleSyncOps += BatchWriteOp.Update(
                        regRef,
                        mapOf(
                            "role" to newRole.name,
                            "canMarkAttendance" to effectiveCanMarkClass,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                // Sync linked registered_users docs (by linkedAuthUid AND by email)
                val seenRegUserIds = mutableSetOf<String>()
                val linkedRegUsers = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection("registered_users")
                        .whereEqualTo("ownerId", ownerId)
                        .whereEqualTo("linkedAuthUid", memberUid)
                )
                linkedRegUsers?.documents.orEmpty().forEach { doc ->
                    if (seenRegUserIds.add(doc.id)) {
                        roleSyncOps += BatchWriteOp.Update(
                            doc.reference,
                            mapOf(
                                "role" to newRole.name,
                                "designation" to newRole.hindiLabel,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                if (profileEmail.isNotBlank()) {
                    val byEmailRegUsers = FirestoreCacheConfigurator.safeGetQuery(
                        db.collection("registered_users")
                            .whereEqualTo("ownerId", ownerId)
                            .whereEqualTo("email", profileEmail)
                    )
                    byEmailRegUsers?.documents.orEmpty().forEach { doc ->
                        if (seenRegUserIds.add(doc.id)) {
                            roleSyncOps += BatchWriteOp.Update(
                                doc.reference,
                                mapOf(
                                    "role" to newRole.name,
                                    "designation" to newRole.hindiLabel,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    // Also sync staff_records directory if matching email exists
                    val byEmailStaffRecords = FirestoreCacheConfigurator.safeGetQuery(
                        db.collection(StaffManagementRepository.COLLECTION_STAFF_RECORDS)
                            .whereEqualTo("ownerId", ownerId)
                            .whereEqualTo("email", profileEmail)
                    )
                    byEmailStaffRecords?.documents.orEmpty().forEach { doc ->
                        roleSyncOps += BatchWriteOp.Update(
                            doc.reference,
                            mapOf(
                                "role" to newRole.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                if (roleSyncOps.isNotEmpty()) {
                    FirestoreCacheConfigurator.commitBatchedWrites(db, roleSyncOps)
                }
            }
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection("staff_records")
            FirestoreCachedQueryStore.invalidateCollection("teacher_registrations")
            FirestoreCachedQueryStore.invalidateCollection("registered_users")
            FirestoreCachedQueryStore.invalidateCollection("audit_logs")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun authorizeTeacherUid(
        ownerId: String,
        teacherUidRaw: String,
        assignedRole: StaffRole = StaffRole.TEACHER,
        existingRoleMap: Map<String, String> = emptyMap(),
        actorRole: StaffRole = StaffRole.ADMIN,
        actorEmail: String = auth.currentUser?.email.orEmpty(),
        actorName: String = auth.currentUser?.displayName.orEmpty()
    ): Result<Unit> {
        val rawInput = teacherUidRaw.trim()
        val docPath = "school_settings/$ownerId"
        return try {
            val actorUid = requireUserId()
            // Enforce strict Owner-only Principal / Super Admin assignment guard
            val guard = com.example.util.DynamicRbacEngine.validateRoleMutation(
                actorRole = actorRole,
                actorEmail = actorEmail,
                actorUid = actorUid,
                ownerId = ownerId,
                targetUid = rawInput,
                targetEmail = null,
                targetExistingRole = null,
                proposedRole = assignedRole
            )
            if (!guard.allowed) {
                recordSecurityAuditLog(
                    ownerId = ownerId,
                    action = com.example.data.model.AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT,
                    actorRole = actorRole,
                    actorName = actorName,
                    targetUid = rawInput.take(128),
                    targetName = rawInput.take(120),
                    targetEmail = "",
                    details = "Blocked unauthorized role grant (${assignedRole.name}): ${guard.denialReason.orEmpty()}"
                )
                return Result.failure(SecurityException(guard.denialReason ?: "Unauthorized role assignment blocked."))
            }
            // Allow Principal to enter either a human-readable Unique Staff ID (e.g., TCH-4821) or Firebase UID
            var teacherUid = rawInput
            if (rawInput.matches(Regex("^[a-zA-Z]{2,5}-[0-9]{3,8}$"))) {
                val matchedProfile = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection("staff_profiles")
                        .whereEqualTo("staffUniqueId", rawInput.uppercase())
                )?.toObjects(StaffProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.firstOrNull()
                if (matchedProfile != null && matchedProfile.userId.isNotBlank()) {
                    teacherUid = matchedProfile.userId
                } else {
                    throw IllegalArgumentException("यूनिक आईडी '${rawInput.uppercase()}' से कोई पंजीकृत शिक्षक/स्टाफ प्रोफ़ाइल नहीं मिली।")
                }
            }
            require(teacherUid.matches(Regex("^[a-zA-Z0-9_\\-]{6,128}$"))) {
                "अमान्य यूनिक आईडी या यूज़र UID प्रारूप।"
            }
            val updatedRoles = existingRoleMap.toMutableMap().apply {
                put(teacherUid, assignedRole.name)
            }
            val settingsRef = db.collection("school_settings").document(ownerId)
            FirestoreCacheConfigurator.awaitOfflineSafe(
                settingsRef.update(
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "roleByUid" to updatedRoles,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            // If this user already has a staff_profiles document, update their role & ownerId directly
            runCatching {
                val profileRef = db.collection("staff_profiles").document(teacherUid)
                val profileSnap = FirestoreCacheConfigurator.safeGetDocument(profileRef)
                if (profileSnap != null && profileSnap.exists()) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        profileRef.update(
                            mapOf(
                                "ownerId" to ownerId,
                                "role" to assignedRole.name,
                                "designation" to assignedRole.hindiLabel,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
                authRoleService.assignUserRoleAndAssignments(
                    ownerId = ownerId,
                    targetUid = teacherUid,
                    targetEmail = profileSnap?.getString("email").orEmpty(),
                    targetDisplayName = profileSnap?.getString("displayName").orEmpty(),
                    spec = RoleAssignmentSpec(
                        role = assignedRole,
                        accountStatus = AccountStatus.APPROVED,
                        canMarkClassAttendance = assignedRole.isAdminOrPrincipal,
                        canMarkBusAttendance = assignedRole.isAdminOrPrincipal || assignedRole.isTransportCrew
                    )
                )
            }

            // Propagate teacher access to existing school students, docs, and attendance in safe chunked batches
            val students = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("students").whereEqualTo("ownerId", ownerId)
            )
            val batchOps = mutableListOf<BatchWriteOp>()
            val uid = requireUserId()
            students?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "updatedByUid" to uid,
                        "updatedByName" to currentUserName(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val docs = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("student_documents").whereEqualTo("ownerId", ownerId)
            )
            docs?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val attendance = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("attendance_records").whereEqualTo("ownerId", ownerId)
            )
            attendance?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val busRoutes = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("bus_routes").whereEqualTo("ownerId", ownerId)
            )
            busRoutes?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val transportAtt = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("transport_attendance").whereEqualTo("ownerId", ownerId)
            )
            transportAtt?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val busLive = FirestoreCacheConfigurator.safeGetQuery(
                db.collection("bus_live_locations").whereEqualTo("ownerId", ownerId)
            )
            busLive?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (batchOps.isNotEmpty()) {
                FirestoreCacheConfigurator.commitBatchedWrites(db, batchOps)
            }
            FirestoreCachedQueryStore.invalidateCollection("students")
            FirestoreCachedQueryStore.invalidateCollection("student_documents")
            FirestoreCachedQueryStore.invalidateCollection("attendance_records")
            FirestoreCachedQueryStore.invalidateCollection("bus_routes")
            FirestoreCachedQueryStore.invalidateCollection("transport_attendance")
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun revokeTeacherUid(
        ownerId: String,
        teacherUid: String,
        existingRoleMap: Map<String, String> = emptyMap()
    ): Result<Unit> {
        val docPath = "school_settings/$ownerId"
        return try {
            val actorUid = requireUserId()
            val actorEmail = auth.currentUser?.email.orEmpty().trim().lowercase()
            require(teacherUid != ownerId) { "Owner / Super Admin का एक्सेस हटाया नहीं जा सकता।" }
            val profileSnap = FirestoreCacheConfigurator.safeGetDocument(
                db.collection("staff_profiles").document(teacherUid)
            )
            val regSnap = FirestoreCacheConfigurator.safeGetDocument(
                db.collection(TeacherApprovalRepository.COLLECTION_TEACHER_REGISTRATIONS)
                    .document(teacherUid)
            )
            val targetEmail = (profileSnap?.getString("email")
                ?: regSnap?.getString("email")
                ?: "").trim().lowercase()

            val settingsSnap = FirestoreCacheConfigurator.safeGetDocument(
                db.collection("school_settings").document(ownerId)
            )
            val currentSettings = settingsSnap?.toObject(SchoolSettings::class.java)

            val existingTargetRoleRaw = currentSettings?.roleByUid?.get(teacherUid)
                ?: profileSnap?.getString("role")
            val existingTargetRole = existingTargetRoleRaw?.let { StaffRole.safeValueOf(it) }
            val isActorOwner = com.example.util.DynamicRbacEngine.isVerifiedOwnerEmail(actorEmail) ||
                actorUid == ownerId
            if (com.example.util.DynamicRbacEngine.isVerifiedOwnerEmail(targetEmail) ||
                existingTargetRole == StaffRole.SUPER_ADMIN
            ) {
                recordSecurityAuditLog(
                    ownerId = ownerId,
                    action = com.example.data.model.AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT,
                    actorRole = currentSettings?.roleForUser(actorUid, actorEmail) ?: StaffRole.ADMIN,
                    actorName = currentUserName(),
                    targetUid = teacherUid,
                    targetName = profileSnap?.getString("fullName").orEmpty().ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                    targetEmail = targetEmail,
                    details = "Blocked attempt to revoke Owner / Super Admin account."
                )
                return Result.failure(SecurityException("Owner / Super Admin (${com.example.util.OWNER_DISPLAY_NAME}) का अकाउंट हटाया या बदला नहीं जा सकता।"))
            }
            if (existingTargetRole == StaffRole.PRINCIPAL && !isActorOwner) {
                recordSecurityAuditLog(
                    ownerId = ownerId,
                    action = com.example.data.model.AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT,
                    actorRole = currentSettings?.roleForUser(actorUid, actorEmail) ?: StaffRole.ADMIN,
                    actorName = currentUserName(),
                    targetUid = teacherUid,
                    targetName = profileSnap?.getString("fullName").orEmpty().ifBlank { teacherUid },
                    targetEmail = targetEmail,
                    details = "Blocked non-SuperAdmin attempt to revoke Principal account."
                )
                return Result.failure(SecurityException("केवल Owner / Super Admin ही Principal अकाउंट हटा या संशोधित कर सकते हैं।"))
            }

            val updates = mutableMapOf<String, Any>(
                "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val effectiveRoleByUid = existingRoleMap.ifEmpty { currentSettings?.roleByUid.orEmpty() }
            if (effectiveRoleByUid.containsKey(teacherUid)) {
                updates["roleByUid"] = effectiveRoleByUid.filterKeys { it != teacherUid }
            }
            if (targetEmail.isNotBlank()) {
                updates["authorizedEmails"] = FieldValue.arrayRemove(targetEmail)
                val existingRoleByEmail = currentSettings?.roleByEmail.orEmpty()
                if (existingRoleByEmail.keys.any { it.equals(targetEmail, ignoreCase = true) }) {
                    updates["roleByEmail"] = existingRoleByEmail.filterKeys {
                        !it.equals(targetEmail, ignoreCase = true)
                    }
                }
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("school_settings").document(ownerId).update(updates)
            )

            // Clean up teacher_registrations, staff_profiles, /users, and registered_users so
            // a revoked/deleted user can cleanly re-register and appear in Pending Approval.
            runCatching {
                if (regSnap?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(regSnap.reference.delete())
                }
            }
            runCatching {
                if (profileSnap?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        profileSnap.reference.update(
                            mapOf(
                                "accountStatus" to AccountStatus.INACTIVE.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }
            runCatching {
                val userDocRef = db.collection("users").document(teacherUid)
                if (FirestoreCacheConfigurator.safeGetDocument(userDocRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        userDocRef.update(
                            mapOf(
                                "accountStatus" to AccountStatus.INACTIVE.name,
                                "canMarkClassAttendance" to false,
                                "canMarkBusAttendance" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }
            runCatching {
                val linkedByUid = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection("registered_users")
                        .whereEqualTo("ownerId", ownerId)
                        .whereEqualTo("linkedAuthUid", teacherUid)
                )?.documents.orEmpty()
                val linkedByEmail = if (targetEmail.isNotBlank()) {
                    FirestoreCacheConfigurator.safeGetQuery(
                        db.collection("registered_users")
                            .whereEqualTo("ownerId", ownerId)
                            .whereEqualTo("email", targetEmail)
                    )?.documents.orEmpty()
                } else emptyList()
                (linkedByUid + linkedByEmail).distinctBy { it.id }.forEach { doc ->
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        doc.reference.update(
                            mapOf(
                                "active" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }

            val uid = requireUserId()
            val batchOps = mutableListOf<BatchWriteOp>()
            FirestoreCacheConfigurator.safeGetQuery(
                db.collection("students").whereEqualTo("ownerId", ownerId)
            )?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                        "updatedByUid" to uid,
                        "updatedByName" to currentUserName(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            FirestoreCacheConfigurator.safeGetQuery(
                db.collection("student_documents").whereEqualTo("ownerId", ownerId)
            )?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            FirestoreCacheConfigurator.safeGetQuery(
                db.collection("attendance_records").whereEqualTo("ownerId", ownerId)
            )?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            FirestoreCacheConfigurator.safeGetQuery(
                db.collection("bus_routes").whereEqualTo("ownerId", ownerId)
            )?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            FirestoreCacheConfigurator.safeGetQuery(
                db.collection("transport_attendance").whereEqualTo("ownerId", ownerId)
            )?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            FirestoreCacheConfigurator.safeGetQuery(
                db.collection("bus_live_locations").whereEqualTo("ownerId", ownerId)
            )?.documents.orEmpty().forEach { doc ->
                batchOps += BatchWriteOp.Update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (batchOps.isNotEmpty()) {
                FirestoreCacheConfigurator.commitBatchedWrites(db, batchOps)
            }
            FirestoreCachedQueryStore.invalidateCollection("students")
            FirestoreCachedQueryStore.invalidateCollection("student_documents")
            FirestoreCachedQueryStore.invalidateCollection("attendance_records")
            FirestoreCachedQueryStore.invalidateCollection("bus_routes")
            FirestoreCachedQueryStore.invalidateCollection("transport_attendance")
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection("teacher_registrations")
            FirestoreCachedQueryStore.invalidateCollection("registered_users")
            FirestoreCachedQueryStore.invalidateCollection("audit_logs")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Owner / Super Admin ONLY: updates the centralized database-backed dynamic role permission
     * matrix (`rolePermissionsMatrix`) and per-user overrides (`userPermissionOverrides`).
     * Changes propagate immediately to all active user sessions via Firestore real-time listeners.
     */
    suspend fun saveDynamicPermissionMatrix(
        ownerId: String,
        actorRole: StaffRole,
        actorEmail: String,
        actorName: String,
        roleMatrix: Map<String, Map<String, Boolean>>,
        userOverrides: Map<String, Map<String, Boolean>>,
        changeSummary: String,
        notifyUsers: Boolean = true,
        broadcastToAllUsers: Boolean = false,
        affectedUserUids: List<String> = emptyList()
    ): Result<Unit> {
        val docPath = "school_settings/$ownerId"
        return try {
            val actorUid = requireUserId()
            val isOwner = com.example.util.DynamicRbacEngine.isVerifiedOwnerEmail(actorEmail) ||
                actorRole == StaffRole.SUPER_ADMIN ||
                actorUid == ownerId
            if (!isOwner) {
                recordSecurityAuditLog(
                    ownerId = ownerId,
                    action = com.example.data.model.AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT,
                    actorRole = actorRole,
                    actorName = actorName,
                    targetUid = ownerId,
                    targetName = "Dynamic Permission Matrix",
                    targetEmail = actorEmail,
                    details = "Blocked non-SuperAdmin permission matrix update: ${changeSummary.take(200)}"
                )
                return Result.failure(
                    SecurityException("केवल Owner / Super Admin (${com.example.util.OWNER_DISPLAY_NAME}) ही डायनामिक भूमिका और अनुमति मैट्रिक्स बदल सकते हैं।")
                )
            }

            // Normalize every role key case-insensitively and auto-hydrate missing defaults
            // (including Wing In-charge) without overwriting any custom toggles from the Super Admin.
            val sanitizedRoleMatrix = com.example.util.DynamicRbacEngine.hydrateMissingRoleDefaults(roleMatrix)
            val sanitizedUserOverrides = userOverrides
                .filterKeys { it.isNotBlank() && it != ownerId }
                .mapValues { (_, perms) ->
                    perms.entries.mapNotNull { (k, v) ->
                        com.example.util.DynamicPermissionKey.fromKey(k)?.let { it.key to v }
                    }.toMap()
                }
                .filterValues { it.isNotEmpty() }

            // Single atomic WriteBatch commit for sub-second save confirmation (offline-safe)
            val batch = db.batch()
            batch.update(
                db.collection("school_settings").document(ownerId),
                mapOf(
                    "rolePermissionsMatrix" to sanitizedRoleMatrix,
                    "userPermissionOverrides" to sanitizedUserOverrides,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())

            // Run Audit Log + optional Notification dispatch asynchronously so slow writes
            // NEVER block or stall the Super Admin save confirmation!
            kotlinx.coroutines.CoroutineScope(
                kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.SupervisorJob()
            ).launch {
                runCatching {
                    recordSecurityAuditLog(
                        ownerId = ownerId,
                        action = com.example.data.model.AuditLogAction.PERMISSIONS_UPDATED,
                        actorRole = StaffRole.SUPER_ADMIN,
                        actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                        targetUid = ownerId,
                        targetName = "Dynamic RBAC Matrix",
                        targetEmail = actorEmail,
                        details = buildString {
                            append(changeSummary.trim().ifBlank {
                                "Updated rolePermissionsMatrix (${sanitizedRoleMatrix.size} roles) and userPermissionOverrides (${sanitizedUserOverrides.size} users)."
                            })
                            append(" [NotifyUsers=$notifyUsers, Broadcast=$broadcastToAllUsers]")
                        }.take(500)
                    )
                }
                if (notifyUsers) {
                    runCatching {
                        dispatchSuperAdminActionNotification(
                            ownerId = ownerId,
                            actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                            type = com.example.data.model.AppNotificationType.TEACHER_PERMISSIONS_UPDATED,
                            title = "अनुमतियाँ अपडेट की गईं (Permissions Updated)",
                            message = changeSummary.trim().ifBlank {
                                "Super Admin द्वारा भूमिका व यूज़र अनुमतियाँ अपडेट कर दी गई हैं।"
                            },
                            notifyUsers = true,
                            broadcastToAllUsers = broadcastToAllUsers || affectedUserUids.isEmpty(),
                            targetUids = affectedUserUids
                        )
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Owner / Super Admin ONLY: updates school-wide default theme (`defaultSchoolTheme`)
     * and the master Super Admin Task Notification toggle (`superAdminNotificationsEnabled`).
     */
    suspend fun updateSuperAdminGovernanceSettings(
        ownerId: String,
        actorRole: StaffRole,
        actorEmail: String,
        actorName: String,
        defaultSchoolTheme: String? = null,
        superAdminNotificationsEnabled: Boolean? = null,
        notifyAllUsers: Boolean = false
    ): Result<Unit> {
        val docPath = "school_settings/$ownerId"
        return try {
            val actorUid = requireUserId()
            val isOwner = com.example.util.DynamicRbacEngine.isVerifiedOwnerEmail(actorEmail) ||
                actorRole == StaffRole.SUPER_ADMIN ||
                actorUid == ownerId
            if (!isOwner) {
                return Result.failure(SecurityException("केवल Owner / Super Admin ही यह सेटिंग बदल सकते हैं।"))
            }
            val updates = hashMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            val detailParts = mutableListOf<String>()
            if (!defaultSchoolTheme.isNullOrBlank()) {
                val parsed = com.example.util.AppThemeOption.fromName(defaultSchoolTheme)
                updates["defaultSchoolTheme"] = parsed.name
                detailParts.add("defaultSchoolTheme=${parsed.name}")
            }
            if (superAdminNotificationsEnabled != null) {
                updates["superAdminNotificationsEnabled"] = superAdminNotificationsEnabled
                detailParts.add("superAdminNotificationsEnabled=$superAdminNotificationsEnabled")
            }
            if (detailParts.isEmpty()) return Result.success(Unit)

            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("school_settings").document(ownerId).update(updates)
            )

            kotlinx.coroutines.CoroutineScope(
                kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.SupervisorJob()
            ).launch {
                runCatching {
                    recordSecurityAuditLog(
                        ownerId = ownerId,
                        action = com.example.data.model.AuditLogAction.PERMISSIONS_UPDATED,
                        actorRole = StaffRole.SUPER_ADMIN,
                        actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                        targetUid = ownerId,
                        targetName = "Super Admin Governance Settings",
                        targetEmail = actorEmail,
                        details = "Updated ${detailParts.joinToString(", ")} [NotifyAll=$notifyAllUsers]".take(500)
                    )
                }
                if (notifyAllUsers && !defaultSchoolTheme.isNullOrBlank()) {
                    val parsed = com.example.util.AppThemeOption.fromName(defaultSchoolTheme)
                    runCatching {
                        dispatchSuperAdminActionNotification(
                            ownerId = ownerId,
                            actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                            type = com.example.data.model.AppNotificationType.GENERAL_NOTICE,
                            title = "विद्यालय डिफ़ॉल्ट थीम अपडेट (School Default Theme)",
                            message = "Super Admin ने विद्यालय की डिफ़ॉल्ट थीम '${parsed.titleEn} (${parsed.titleHi})' सेट की है। आप टॉप बार से अपनी पसंद की थीम कभी भी चुन सकते हैं।",
                            notifyUsers = true,
                            broadcastToAllUsers = true,
                            targetUids = emptyList()
                        )
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Centralized Super Admin action notification dispatcher.
     * - When [notifyUsers] is TRUE: creates persistent Firestore notification document(s) in
     *   `app_notifications` for affected users (or broadcasts to `APPROVED_STAFF`), updating
     *   their notification bell immediately.
     * - When [notifyUsers] is FALSE: executes silently and sends ZERO user notifications.
     */
    suspend fun dispatchSuperAdminActionNotification(
        ownerId: String,
        actorName: String,
        type: com.example.data.model.AppNotificationType,
        title: String,
        message: String,
        notifyUsers: Boolean,
        broadcastToAllUsers: Boolean = false,
        targetUids: List<String> = emptyList()
    ): Int {
        if (!notifyUsers) return 0
        val cleanOwner = ownerId.trim()
        val actorUid = auth.currentUser?.uid.orEmpty()
        if (cleanOwner.isBlank() || actorUid.isBlank()) return 0

        val cleanActor = actorName.trim().ifBlank { com.example.util.OWNER_DISPLAY_NAME }.take(120)
        val cleanTitle = title.trim().take(160)
        val cleanMsg = message.trim().take(1200)
        val nowMillis = System.currentTimeMillis()
        val distinctTargets = targetUids.map { it.trim() }.filter { it.isNotBlank() && it != actorUid }.distinct()

        val batch = db.batch()
        var createdCount = 0

        if (broadcastToAllUsers || distinctTargets.isEmpty()) {
            val docRef = db.collection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS).document()
            batch.set(
                docRef,
                hashMapOf<String, Any>(
                    "ownerId" to cleanOwner,
                    "type" to type.name,
                    "targetAudience" to "APPROVED_STAFF",
                    "targetUid" to cleanOwner,
                    "title" to cleanTitle,
                    "message" to cleanMsg,
                    "applicantUid" to actorUid,
                    "applicantName" to cleanActor,
                    "applicantEmail" to "",
                    "applicantMobile" to "",
                    "applicantDesignation" to "Super Admin",
                    "applicantSubject" to "",
                    "registrationStatus" to "",
                    "actorUid" to actorUid,
                    "actorName" to cleanActor,
                    "readByUids" to listOf(actorUid),
                    "dismissedByUids" to emptyList<String>(),
                    "isRead" to false,
                    "isInfinite" to true,
                    "expiresAtMillis" to 0L,
                    "expiryLabel" to "स्थायी (Infinite)",
                    "createdAtMillis" to nowMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            createdCount = 1
        } else {
            distinctTargets.take(25).forEach { targetUid ->
                val docRef = db.collection(TeacherApprovalRepository.COLLECTION_APP_NOTIFICATIONS).document()
                batch.set(
                    docRef,
                    hashMapOf<String, Any>(
                        "ownerId" to cleanOwner,
                        "type" to type.name,
                        "targetAudience" to "USER",
                        "targetUid" to targetUid,
                        "title" to cleanTitle,
                        "message" to cleanMsg,
                        "applicantUid" to targetUid,
                        "applicantName" to cleanActor,
                        "applicantEmail" to "",
                        "applicantMobile" to "",
                        "applicantDesignation" to "Super Admin Update",
                        "applicantSubject" to "",
                        "registrationStatus" to "",
                        "actorUid" to actorUid,
                        "actorName" to cleanActor,
                        "readByUids" to emptyList<String>(),
                        "dismissedByUids" to emptyList<String>(),
                        "isRead" to false,
                        "isInfinite" to true,
                        "expiresAtMillis" to 0L,
                        "expiryLabel" to "स्थायी (Infinite)",
                        "createdAtMillis" to nowMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                createdCount++
            }
        }

        if (createdCount > 0) {
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
            FirestoreCachedQueryStore.invalidateCollection("app_notifications")
        }
        return createdCount
    }

    /**
     * Owner / Super Admin ONLY: appoints a verified user to the Principal role with effective dates,
     * preserves appointment history, assigns `StaffRole.PRINCIPAL`, and writes an immutable audit log.
     */
    suspend fun appointPrincipalByOwner(
        ownerId: String,
        actorRole: StaffRole,
        actorEmail: String,
        actorName: String,
        targetUid: String,
        targetName: String,
        targetEmail: String,
        employeeId: String,
        designation: String,
        effectiveFromDate: String,
        effectiveToDate: String,
        remarks: String,
        notifyUsers: Boolean = true
    ): Result<Unit> {
        val docPath = "school_settings/$ownerId"
        return try {
            val actorUid = requireUserId()
            val cleanTargetUid = targetUid.trim()
            val cleanTargetEmail = targetEmail.trim().lowercase()
            require(cleanTargetUid.isNotBlank()) { "मान्य स्टाफ सदस्य चुनें।" }

            val guard = com.example.util.DynamicRbacEngine.validateRoleMutation(
                actorRole = actorRole,
                actorEmail = actorEmail,
                actorUid = actorUid,
                ownerId = ownerId,
                targetUid = cleanTargetUid,
                targetEmail = cleanTargetEmail,
                targetExistingRole = null,
                proposedRole = StaffRole.PRINCIPAL
            )
            if (!guard.allowed) {
                recordSecurityAuditLog(
                    ownerId = ownerId,
                    action = com.example.data.model.AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT,
                    actorRole = actorRole,
                    actorName = actorName,
                    targetUid = cleanTargetUid,
                    targetName = targetName.ifBlank { cleanTargetUid },
                    targetEmail = cleanTargetEmail,
                    details = "Blocked Principal appointment: ${guard.denialReason.orEmpty()}"
                )
                return Result.failure(SecurityException(guard.denialReason ?: "केवल Owner / Super Admin ही प्राचार्य नियुक्त कर सकते हैं।"))
            }

            val settingsRef = db.collection("school_settings").document(ownerId)
            val snap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
            val currentSettings = snap?.toObject(SchoolSettings::class.java)
                ?: SchoolSettings(ownerId = ownerId, authorizedUids = listOf(ownerId))

            val updatedRoleByUid = currentSettings.roleByUid.toMutableMap().apply {
                put(cleanTargetUid, StaffRole.PRINCIPAL.name)
            }
            val updatedRoleByEmail = currentSettings.roleByEmail.toMutableMap().apply {
                if (cleanTargetEmail.isNotBlank() && cleanTargetEmail.contains("@")) {
                    put(cleanTargetEmail, StaffRole.PRINCIPAL.name)
                }
            }

            val nowMillis = System.currentTimeMillis()
            val newAppointment = com.example.util.PrincipalAppointmentRecord(
                id = "princ_${nowMillis}_${cleanTargetUid.take(8)}",
                userUid = cleanTargetUid,
                userName = targetName.trim().take(120),
                userEmail = cleanTargetEmail.take(120),
                employeeId = employeeId.trim().take(40),
                designation = designation.trim().ifBlank { "Principal" }.take(80),
                effectiveFromDate = effectiveFromDate.trim().take(20),
                effectiveToDate = effectiveToDate.trim().take(20),
                status = com.example.util.PrincipalAppointmentStatus.ACTIVE.name,
                appointedByUid = actorUid,
                appointedByName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME }.take(100),
                appointedAtMillis = nowMillis,
                revokedAtMillis = 0L,
                remarks = remarks.trim().take(240)
            )
            val updatedAppointments = (currentSettings.parsedPrincipalAppointments + newAppointment)
                .takeLast(40)
                .map { it.toMap() }

            val patch = hashMapOf<String, Any>(
                "authorizedUids" to FieldValue.arrayUnion(cleanTargetUid),
                "roleByUid" to updatedRoleByUid,
                "roleByEmail" to updatedRoleByEmail,
                "principalAppointments" to updatedAppointments,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanTargetEmail.isNotBlank() && cleanTargetEmail.contains("@")) {
                patch["authorizedEmails"] = FieldValue.arrayUnion(cleanTargetEmail)
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(settingsRef.update(patch))

            runCatching {
                val userDocRef = db.collection("users").document(cleanTargetUid)
                if (FirestoreCacheConfigurator.safeGetDocument(userDocRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        userDocRef.update(
                            mapOf(
                                "role" to StaffRole.PRINCIPAL.name,
                                "accountStatus" to AccountStatus.APPROVED.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }
            runCatching {
                val profileDocRef = db.collection("staff_profiles").document(cleanTargetUid)
                if (FirestoreCacheConfigurator.safeGetDocument(profileDocRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        profileDocRef.update(
                            mapOf(
                                "role" to StaffRole.PRINCIPAL.name,
                                "accountStatus" to AccountStatus.APPROVED.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }

            recordSecurityAuditLog(
                ownerId = ownerId,
                action = com.example.data.model.AuditLogAction.PRINCIPAL_APPOINTED,
                actorRole = StaffRole.SUPER_ADMIN,
                actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                targetUid = cleanTargetUid,
                targetName = targetName.trim().ifBlank { cleanTargetUid },
                targetEmail = cleanTargetEmail,
                details = "Appointed Principal (EmpID=${employeeId.ifBlank { "-" }}, From=${effectiveFromDate.ifBlank { "Immediate" }}, To=${effectiveToDate.ifBlank { "Ongoing" }}, NotifyUsers=$notifyUsers). Remarks: ${remarks.ifBlank { "-" }}"
            )
            if (notifyUsers) {
                runCatching {
                    dispatchSuperAdminActionNotification(
                        ownerId = ownerId,
                        actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                        type = com.example.data.model.AppNotificationType.ROLE_CHANGED,
                        title = "प्राचार्य नियुक्ति (Principal Appointed)",
                        message = "बधाई हो $targetName! Super Admin ने आपको विद्यालय का प्राचार्य (Principal) नियुक्त किया है।",
                        notifyUsers = true,
                        broadcastToAllUsers = false,
                        targetUids = listOf(cleanTargetUid)
                    )
                }
            }
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection("audit_logs")
            FirestoreCachedQueryStore.invalidateCollection("app_notifications")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Owner / Super Admin ONLY: activates, deactivates, or revokes an existing Principal appointment
     * while preserving full appointment history and logging an immutable audit record.
     */
    suspend fun updatePrincipalAppointmentStatus(
        ownerId: String,
        actorRole: StaffRole,
        actorEmail: String,
        actorName: String,
        appointmentId: String,
        targetUid: String,
        newStatus: com.example.util.PrincipalAppointmentStatus,
        fallbackRoleOnRevoke: StaffRole = StaffRole.TEACHER,
        remarks: String,
        notifyUsers: Boolean = true
    ): Result<Unit> {
        val docPath = "school_settings/$ownerId"
        return try {
            val actorUid = requireUserId()
            val isOwner = com.example.util.DynamicRbacEngine.isVerifiedOwnerEmail(actorEmail) ||
                actorRole == StaffRole.SUPER_ADMIN ||
                actorUid == ownerId
            if (!isOwner) {
                recordSecurityAuditLog(
                    ownerId = ownerId,
                    action = com.example.data.model.AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT,
                    actorRole = actorRole,
                    actorName = actorName,
                    targetUid = targetUid,
                    targetName = targetUid,
                    targetEmail = actorEmail,
                    details = "Blocked non-SuperAdmin attempt to change Principal status to ${newStatus.name}."
                )
                return Result.failure(
                    SecurityException("केवल Owner / Super Admin ही प्राचार्य नियुक्ति सक्रिय/निष्क्रिय या निरस्त कर सकते हैं।")
                )
            }

            val settingsRef = db.collection("school_settings").document(ownerId)
            val snap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
            val currentSettings = snap?.toObject(SchoolSettings::class.java)
                ?: return Result.failure(IllegalStateException("स्कूल सेटिंग्स उपलब्ध नहीं हैं।"))

            val nowMillis = System.currentTimeMillis()
            val targetEntry = currentSettings.parsedPrincipalAppointments.firstOrNull { it.id == appointmentId }
            val resolvedTargetUid = targetEntry?.userUid?.ifBlank { targetUid } ?: targetUid
            val resolvedTargetEmail = targetEntry?.userEmail.orEmpty().trim().lowercase()
            val resolvedTargetName = targetEntry?.userName.orEmpty().ifBlank { resolvedTargetUid }

            val updatedAppointments = currentSettings.parsedPrincipalAppointments.map { rec ->
                if (rec.id == appointmentId) {
                    rec.copy(
                        status = newStatus.name,
                        revokedAtMillis = if (newStatus == com.example.util.PrincipalAppointmentStatus.ACTIVE) 0L else nowMillis,
                        remarks = remarks.trim().ifBlank { rec.remarks }.take(240)
                    )
                } else {
                    rec
                }
            }.map { it.toMap() }

            val newRole = if (newStatus == com.example.util.PrincipalAppointmentStatus.ACTIVE) {
                StaffRole.PRINCIPAL
            } else {
                fallbackRoleOnRevoke
            }
            val updatedRoleByUid = currentSettings.roleByUid.toMutableMap().apply {
                if (resolvedTargetUid.isNotBlank() && resolvedTargetUid != ownerId) {
                    put(resolvedTargetUid, newRole.name)
                }
            }
            val updatedRoleByEmail = currentSettings.roleByEmail.toMutableMap().apply {
                if (resolvedTargetEmail.isNotBlank() &&
                    !com.example.util.DynamicRbacEngine.isVerifiedOwnerEmail(resolvedTargetEmail)
                ) {
                    put(resolvedTargetEmail, newRole.name)
                }
            }

            FirestoreCacheConfigurator.awaitOfflineSafe(
                settingsRef.update(
                    mapOf(
                        "principalAppointments" to updatedAppointments,
                        "roleByUid" to updatedRoleByUid,
                        "roleByEmail" to updatedRoleByEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            if (resolvedTargetUid.isNotBlank() && resolvedTargetUid != ownerId) {
                runCatching {
                    val userDocRef = db.collection("users").document(resolvedTargetUid)
                    if (FirestoreCacheConfigurator.safeGetDocument(userDocRef)?.exists() == true) {
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            userDocRef.update(
                                mapOf(
                                    "role" to newRole.name,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
                runCatching {
                    val profileDocRef = db.collection("staff_profiles").document(resolvedTargetUid)
                    if (FirestoreCacheConfigurator.safeGetDocument(profileDocRef)?.exists() == true) {
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            profileDocRef.update(
                                mapOf(
                                    "role" to newRole.name,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
            }

            recordSecurityAuditLog(
                ownerId = ownerId,
                action = if (newStatus == com.example.util.PrincipalAppointmentStatus.ACTIVE) {
                    com.example.data.model.AuditLogAction.PRINCIPAL_APPOINTED
                } else {
                    com.example.data.model.AuditLogAction.PRINCIPAL_REVOKED
                },
                actorRole = StaffRole.SUPER_ADMIN,
                actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                targetUid = resolvedTargetUid,
                targetName = resolvedTargetName,
                targetEmail = resolvedTargetEmail,
                details = "Principal appointment $appointmentId set to ${newStatus.name} (effective role=${newRole.name}, NotifyUsers=$notifyUsers). Remarks: ${remarks.ifBlank { "-" }}"
            )
            if (notifyUsers && resolvedTargetUid.isNotBlank()) {
                runCatching {
                    dispatchSuperAdminActionNotification(
                        ownerId = ownerId,
                        actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                        type = com.example.data.model.AppNotificationType.ROLE_CHANGED,
                        title = "प्राचार्य नियुक्ति स्थिति अपडेट (${newStatus.labelHi})",
                        message = "$resolvedTargetName की प्राचार्य नियुक्ति स्थिति '${newStatus.labelEn}' (प्रभावी भूमिका: ${newRole.hindiLabel}) कर दी गई है।",
                        notifyUsers = true,
                        broadcastToAllUsers = false,
                        targetUids = listOf(resolvedTargetUid)
                    )
                }
            }
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection("audit_logs")
            FirestoreCachedQueryStore.invalidateCollection("app_notifications")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Strictly Owner / Super Admin (`Deelip Jaiswal`) exclusive workflow to appoint a verified
     * staff/teacher user as either an Overall School Vice Principal or Wing-Assigned Vice Principal.
     * Supports multiple active Wing-Assigned Vice Principals simultaneously.
     */
    suspend fun appointVicePrincipalByOwner(
        ownerId: String,
        actorRole: StaffRole,
        actorEmail: String,
        actorName: String,
        targetUid: String,
        targetName: String,
        targetEmail: String,
        employeeId: String,
        designation: String,
        wingScope: com.example.util.VicePrincipalWingScope,
        effectiveFromDate: String,
        effectiveToDate: String,
        remarks: String,
        notifyUsers: Boolean = true
    ): Result<com.example.util.VicePrincipalAppointmentRecord> {
        val docPath = "$COLLECTION_SCHOOL_SETTINGS/$ownerId"
        return try {
            val uid = requireUserId()
            if (!com.example.util.DynamicRbacEngine.isVerifiedSuperAdmin(actorRole, actorEmail)) {
                recordSecurityAuditLog(
                    ownerId = ownerId,
                    action = com.example.data.model.AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT,
                    actorRole = actorRole,
                    actorName = actorName,
                    targetUid = targetUid,
                    targetName = targetName,
                    targetEmail = targetEmail,
                    details = "Blocked unauthorized Vice Principal appointment attempt by ${actorRole.name}"
                )
                return Result.failure(
                    SecurityException("सुरक्षा प्रतिबंध: केवल Owner / Super Admin (${com.example.util.OWNER_DISPLAY_NAME}) ही उप-प्राचार्य नियुक्त कर सकते हैं।")
                )
            }
            val cleanTargetUid = targetUid.trim()
            val cleanEmail = targetEmail.trim().lowercase()
            require(cleanTargetUid.isNotBlank() || cleanEmail.isNotBlank()) {
                "उप-प्राचार्य नियुक्ति के लिए मान्य यूज़र चुनें।"
            }
            if (com.example.util.DynamicRbacEngine.isVerifiedOwnerEmail(cleanEmail)) {
                return Result.failure(
                    IllegalArgumentException("Owner / Super Admin खाता पहले से सर्वोच्च अधिकार रखता है।")
                )
            }

            val settingsRef = db.collection(COLLECTION_SCHOOL_SETTINGS).document(ownerId)
            val snap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
            val currentSettings = snap?.toObject(
                SchoolSettings::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("विद्यालय सेटिंग्स उपलब्ध नहीं हैं।"))

            val now = System.currentTimeMillis()
            val existingRecords = currentSettings.parsedVicePrincipalAppointments.map { rec ->
                if (rec.statusEnum == com.example.util.PrincipalAppointmentStatus.ACTIVE &&
                    rec.wingScopeEnum == wingScope &&
                    ((cleanTargetUid.isNotBlank() && rec.userUid == cleanTargetUid) ||
                        (cleanEmail.isNotBlank() && rec.userEmail.equals(cleanEmail, ignoreCase = true)))
                ) {
                    rec.copy(
                        status = com.example.util.PrincipalAppointmentStatus.INACTIVE.name,
                        revokedAtMillis = now,
                        remarks = (rec.remarks + " | Replaced by updated appointment").trim().take(300)
                    )
                } else {
                    rec
                }
            }

            val newRecord = com.example.util.VicePrincipalAppointmentRecord(
                id = "VP_${now}_${cleanTargetUid.take(6).ifBlank { "USR" }}",
                userUid = cleanTargetUid,
                userName = targetName.trim().ifBlank { cleanEmail.substringBefore("@") }.take(120),
                userEmail = cleanEmail,
                employeeId = employeeId.trim().take(40),
                designation = designation.trim().ifBlank { "उप-प्राचार्य (Vice Principal)" }.take(80),
                wingScope = wingScope.name,
                effectiveFromDate = effectiveFromDate.trim().take(20),
                effectiveToDate = effectiveToDate.trim().take(20),
                status = com.example.util.PrincipalAppointmentStatus.ACTIVE.name,
                appointedByUid = uid,
                appointedByName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME }.take(120),
                appointedAtMillis = now,
                revokedAtMillis = 0L,
                remarks = remarks.trim().take(300)
            )

            val updatedRoleByUid = currentSettings.roleByUid.toMutableMap()
            val updatedRoleByEmail = currentSettings.roleByEmail.toMutableMap()
            val updatedAuthUids = currentSettings.authorizedUids.toMutableSet()
            val updatedAuthEmails = currentSettings.authorizedEmails.toMutableSet()

            if (cleanTargetUid.isNotBlank()) {
                updatedRoleByUid[cleanTargetUid] = StaffRole.VICE_PRINCIPAL.name
                updatedAuthUids.add(cleanTargetUid)
            }
            if (cleanEmail.isNotBlank()) {
                updatedRoleByEmail[cleanEmail] = StaffRole.VICE_PRINCIPAL.name
                updatedAuthEmails.add(cleanEmail)
            }

            val updatedAppointments = (listOf(newRecord) + existingRecords).take(60).map { it.toMap() }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                settingsRef.update(
                    mapOf(
                        "roleByUid" to updatedRoleByUid,
                        "roleByEmail" to updatedRoleByEmail,
                        "authorizedUids" to updatedAuthUids.toList().take(300),
                        "authorizedEmails" to updatedAuthEmails.toList().take(300),
                        "vicePrincipalAppointments" to updatedAppointments,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            if (cleanTargetUid.isNotBlank()) {
                val userDocRef = db.collection(COLLECTION_USERS).document(cleanTargetUid)
                if (FirestoreCacheConfigurator.safeGetDocument(userDocRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        userDocRef.update(
                            mapOf(
                                "role" to StaffRole.VICE_PRINCIPAL.name,
                                "accountStatus" to AccountStatus.APPROVED.name,
                                "updatedByUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
                val profileDocRef = db.collection(COLLECTION_STAFF_PROFILES).document(cleanTargetUid)
                if (FirestoreCacheConfigurator.safeGetDocument(profileDocRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        profileDocRef.update(
                            mapOf(
                                "role" to StaffRole.VICE_PRINCIPAL.name,
                                "accountStatus" to AccountStatus.APPROVED.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }

            recordSecurityAuditLog(
                ownerId = ownerId,
                action = com.example.data.model.AuditLogAction.VICE_PRINCIPAL_APPOINTED,
                actorRole = StaffRole.SUPER_ADMIN,
                actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                targetUid = cleanTargetUid,
                targetName = newRecord.userName,
                targetEmail = cleanEmail,
                details = "Owner appointed ${newRecord.userName} as Vice Principal (${wingScope.labelEn}) effective ${newRecord.effectiveFromDate.ifBlank { "Immediate" }} (NotifyUsers=$notifyUsers). Remarks: ${newRecord.remarks.ifBlank { "-" }}"
            )
            if (notifyUsers && cleanTargetUid.isNotBlank()) {
                runCatching {
                    dispatchSuperAdminActionNotification(
                        ownerId = ownerId,
                        actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                        type = com.example.data.model.AppNotificationType.ROLE_CHANGED,
                        title = "उप-प्राचार्य (Vice Principal) नियुक्ति",
                        message = "${com.example.util.OWNER_DISPLAY_NAME} द्वारा ${newRecord.userName} को ${wingScope.labelHi} हेतु उप-प्राचार्य नियुक्त किया गया (प्रभावी: ${newRecord.effectiveFromDate.ifBlank { "तत्काल" }})।",
                        notifyUsers = true,
                        broadcastToAllUsers = false,
                        targetUids = listOf(cleanTargetUid)
                    )
                }
            }
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection("audit_logs")
            FirestoreCachedQueryStore.invalidateCollection("app_notifications")
            Result.success(newRecord)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Strictly Owner / Super Admin exclusive workflow to activate, deactivate, or revoke a
     * Vice Principal appointment while maintaining full appointment history and audit trail.
     */
    suspend fun updateVicePrincipalAppointmentStatus(
        ownerId: String,
        actorRole: StaffRole,
        actorEmail: String,
        actorName: String,
        appointmentId: String,
        targetUid: String,
        newStatus: com.example.util.PrincipalAppointmentStatus,
        fallbackRoleOnRevoke: StaffRole = StaffRole.TEACHER,
        remarks: String = "",
        notifyUsers: Boolean = true
    ): Result<Unit> {
        val docPath = "$COLLECTION_SCHOOL_SETTINGS/$ownerId"
        return try {
            val uid = requireUserId()
            if (!com.example.util.DynamicRbacEngine.isVerifiedSuperAdmin(actorRole, actorEmail)) {
                recordSecurityAuditLog(
                    ownerId = ownerId,
                    action = com.example.data.model.AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT,
                    actorRole = actorRole,
                    actorName = actorName,
                    targetUid = targetUid,
                    targetName = "",
                    targetEmail = "",
                    details = "Blocked unauthorized Vice Principal status update (${newStatus.name}) by ${actorRole.name}"
                )
                return Result.failure(
                    SecurityException("केवल Owner / Super Admin ही उप-प्राचार्य नियुक्ति स्थिति बदल सकते हैं।")
                )
            }

            val settingsRef = db.collection(COLLECTION_SCHOOL_SETTINGS).document(ownerId)
            val snap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
            val currentSettings = snap?.toObject(
                SchoolSettings::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("विद्यालय सेटिंग्स उपलब्ध नहीं हैं।"))

            val now = System.currentTimeMillis()
            var resolvedTargetUid = targetUid.trim()
            var resolvedTargetEmail = ""
            var resolvedTargetName = ""
            var resolvedWingLabel = ""

            val updatedRecords = currentSettings.parsedVicePrincipalAppointments.map { rec ->
                if (rec.id == appointmentId) {
                    if (resolvedTargetUid.isBlank()) resolvedTargetUid = rec.userUid
                    resolvedTargetEmail = rec.userEmail
                    resolvedTargetName = rec.userName
                    resolvedWingLabel = rec.wingScopeEnum.labelEn
                    rec.copy(
                        status = newStatus.name,
                        revokedAtMillis = if (newStatus == com.example.util.PrincipalAppointmentStatus.ACTIVE) 0L else now,
                        remarks = remarks.trim().ifBlank { rec.remarks }.take(300)
                    )
                } else {
                    rec
                }
            }

            // Keep VICE_PRINCIPAL role if the user still holds another ACTIVE Vice Principal appointment
            val stillHasActiveVp = updatedRecords.any { rec ->
                rec.statusEnum == com.example.util.PrincipalAppointmentStatus.ACTIVE &&
                    ((resolvedTargetUid.isNotBlank() && rec.userUid == resolvedTargetUid) ||
                        (resolvedTargetEmail.isNotBlank() && rec.userEmail.equals(resolvedTargetEmail, ignoreCase = true)))
            }
            val newRole = if (newStatus == com.example.util.PrincipalAppointmentStatus.ACTIVE || stillHasActiveVp) {
                StaffRole.VICE_PRINCIPAL
            } else {
                fallbackRoleOnRevoke
            }

            val updatedRoleByUid = currentSettings.roleByUid.toMutableMap()
            val updatedRoleByEmail = currentSettings.roleByEmail.toMutableMap()
            if (resolvedTargetUid.isNotBlank()) updatedRoleByUid[resolvedTargetUid] = newRole.name
            if (resolvedTargetEmail.isNotBlank()) updatedRoleByEmail[resolvedTargetEmail.lowercase()] = newRole.name

            FirestoreCacheConfigurator.awaitOfflineSafe(
                settingsRef.update(
                    mapOf(
                        "roleByUid" to updatedRoleByUid,
                        "roleByEmail" to updatedRoleByEmail,
                        "vicePrincipalAppointments" to updatedRecords.take(60).map { it.toMap() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            if (resolvedTargetUid.isNotBlank()) {
                val userDocRef = db.collection(COLLECTION_USERS).document(resolvedTargetUid)
                if (FirestoreCacheConfigurator.safeGetDocument(userDocRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        userDocRef.update(
                            mapOf(
                                "role" to newRole.name,
                                "updatedByUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
                val profileDocRef = db.collection(COLLECTION_STAFF_PROFILES).document(resolvedTargetUid)
                if (FirestoreCacheConfigurator.safeGetDocument(profileDocRef)?.exists() == true) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        profileDocRef.update(
                            mapOf(
                                "role" to newRole.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }

            recordSecurityAuditLog(
                ownerId = ownerId,
                action = if (newStatus == com.example.util.PrincipalAppointmentStatus.ACTIVE) {
                    com.example.data.model.AuditLogAction.VICE_PRINCIPAL_APPOINTED
                } else {
                    com.example.data.model.AuditLogAction.VICE_PRINCIPAL_REVOKED
                },
                actorRole = StaffRole.SUPER_ADMIN,
                actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                targetUid = resolvedTargetUid,
                targetName = resolvedTargetName,
                targetEmail = resolvedTargetEmail,
                details = "Vice Principal appointment $appointmentId ($resolvedWingLabel) set to ${newStatus.name} (effective role=${newRole.name}, NotifyUsers=$notifyUsers). Remarks: ${remarks.ifBlank { "-" }}"
            )
            if (notifyUsers && resolvedTargetUid.isNotBlank()) {
                runCatching {
                    dispatchSuperAdminActionNotification(
                        ownerId = ownerId,
                        actorName = actorName.ifBlank { com.example.util.OWNER_DISPLAY_NAME },
                        type = com.example.data.model.AppNotificationType.ROLE_CHANGED,
                        title = "उप-प्राचार्य नियुक्ति स्थिति अपडेट (${newStatus.labelHi})",
                        message = "$resolvedTargetName की उप-प्राचार्य नियुक्ति स्थिति '${newStatus.labelEn}' (प्रभावी भूमिका: ${newRole.hindiLabel}) कर दी गई है।",
                        notifyUsers = true,
                        broadcastToAllUsers = false,
                        targetUids = listOf(resolvedTargetUid)
                    )
                }
            }
            FirestoreCachedQueryStore.invalidateCollection("staff_profiles")
            FirestoreCachedQueryStore.invalidateCollection("audit_logs")
            FirestoreCachedQueryStore.invalidateCollection("app_notifications")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Writes an immutable security/governance audit record to `audit_logs`.
     */
    suspend fun recordSecurityAuditLog(
        ownerId: String,
        action: com.example.data.model.AuditLogAction,
        actorRole: StaffRole,
        actorName: String,
        targetUid: String,
        targetName: String,
        targetEmail: String,
        details: String
    ) {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return
        runCatching {
            val actorUid = auth.currentUser?.uid.orEmpty()
            if (actorUid.isBlank()) return@runCatching
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection(TeacherApprovalRepository.COLLECTION_AUDIT_LOGS).document().set(
                    mapOf(
                        "ownerId" to cleanOwner,
                        "action" to action.name,
                        "actorUid" to actorUid,
                        "actorName" to actorName.trim().ifBlank { currentUserName() }.take(120),
                        "actorRole" to actorRole.name,
                        "targetUid" to targetUid.trim().take(128),
                        "targetName" to targetName.trim().take(120),
                        "targetEmail" to targetEmail.trim().lowercase().take(120),
                        "details" to details.trim().take(500),
                        "timestampMillis" to System.currentTimeMillis(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
        }
    }

    // --- BUS ROUTE MASTER, TRANSPORT ATTENDANCE & CLASSES/SECTIONS MASTER ---

    suspend fun saveBusRoute(
        route: BusRoute,
        ownerId: String,
        authorizedUids: List<String>
    ): Result<String> {
        var docPath = "bus_routes"
        return try {
            val uid = requireUserId()
            val cleanedRouteNo = route.routeNo.trim().take(40)
            val cleanedRouteName = route.routeName.trim().take(120)
            val cleanedBusNumber = route.busNumber.trim().take(40)
            require(cleanedRouteNo.isNotBlank()) { "रूट क्रमांक (Route No) आवश्यक है।" }
            require(cleanedRouteName.isNotBlank()) { "रूट का नाम आवश्यक है।" }
            require(cleanedBusNumber.isNotBlank()) { "बस नंबर आवश्यक है।" }

            // Prevent creating duplicate bus_routes documents when saving/importing a route that
            // already exists under the same canonical route number or vehicle number.
            val resolvedDocId = if (route.id.isNotBlank()) {
                route.id.trim()
            } else {
                val existingMatch = FirestoreCacheConfigurator.safeGetQuery(
                    db.collection("bus_routes").whereEqualTo("ownerId", ownerId)
                )?.toObjects(
                    BusRoute::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.let { existingRoutes ->
                    com.example.util.BusRouteDeduplicator.findExistingMatch(
                        existingRoutes = existingRoutes,
                        candidate = route.copy(routeNo = cleanedRouteNo, busNumber = cleanedBusNumber)
                    )
                }
                existingMatch?.id?.takeIf { it.isNotBlank() }
                    ?: com.example.util.BusRouteDeduplicator.canonicalDocId(ownerId, cleanedRouteNo, cleanedBusNumber)
            }
            val docRef = db.collection("bus_routes").document(resolvedDocId)
            docPath = docRef.path

            val extraCrewUids = listOf(
                route.driverUid,
                route.conductorUid,
                route.inchargeTeacherUid,
                route.inchargeTeacher2Uid
            )
                .map { it.trim() }
                .filter { it.length >= 6 }
            val safeAuthorized = (authorizedUids + ownerId + uid + extraCrewUids).distinct().take(50)

            val cleanedWaypoints = route.routeWaypoints
                .map { it.trim().take(120) }
                .filter { it.isNotBlank() }
                .take(40)
            val cleanedStopTimings = route.stopTimings
                .map { it.trim().take(180) }
                .filter { it.isNotBlank() }
                .take(60)

            val commonPayload = mutableMapOf<String, Any>(
                "authorizedUids" to safeAuthorized,
                "routeNo" to cleanedRouteNo,
                "routeName" to cleanedRouteName,
                "busNumber" to cleanedBusNumber,
                "stops" to route.stops.trim().take(600),
                "routeWaypoints" to cleanedWaypoints,
                "driverName" to route.driverName.trim().take(100),
                "driverMobile" to route.driverMobile.trim().take(20),
                "driverUid" to route.driverUid.trim().take(128),
                "driverStaffId" to route.driverStaffId.trim().uppercase().take(32),
                "conductorName" to route.conductorName.trim().take(100),
                "conductorMobile" to route.conductorMobile.trim().take(20),
                "conductorUid" to route.conductorUid.trim().take(128),
                "conductorStaffId" to route.conductorStaffId.trim().uppercase().take(32),
                "inchargeTeacherName" to route.inchargeTeacherName.trim().take(100),
                "inchargeTeacherMobile" to route.inchargeTeacherMobile.trim().take(20),
                "inchargeTeacherUid" to route.inchargeTeacherUid.trim().take(128),
                "inchargeTeacherStaffId" to route.inchargeTeacherStaffId.trim().uppercase().take(32),
                "inchargeTeacher2Name" to route.inchargeTeacher2Name.trim().take(100),
                "inchargeTeacher2Mobile" to route.inchargeTeacher2Mobile.trim().take(20),
                "inchargeTeacher2Uid" to route.inchargeTeacher2Uid.trim().take(128),
                "inchargeTeacher2StaffId" to route.inchargeTeacher2StaffId.trim().uppercase().take(32),
                "busId" to route.busId.trim().take(40),
                "busName" to route.busName.trim().take(80),
                "busCapacity" to route.busCapacity.coerceIn(0, 200),
                "busType" to route.busType.trim().take(50),
                "fitnessExpiry" to route.fitnessExpiry.trim().take(30),
                "insuranceExpiry" to route.insuranceExpiry.trim().take(30),
                "permitExpiry" to route.permitExpiry.trim().take(30),
                "gpsTrackingId" to route.gpsTrackingId.trim().take(60),
                "routeDescription" to route.routeDescription.trim().take(240),
                "startingPoint" to route.startingPoint.trim().take(120),
                "destination" to route.destination.trim().take(120),
                "estimatedDistance" to route.estimatedDistance.trim().take(40),
                "estimatedTravelTime" to route.estimatedTravelTime.trim().take(40),
                "stopTimings" to cleanedStopTimings,
                "effectiveFromDate" to route.effectiveFromDate.trim().take(30),
                "effectiveToDate" to route.effectiveToDate.trim().take(30),
                "remarks" to route.remarks.trim().take(240),
                "active" to route.active,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val existing = com.example.data.firestore.FirestoreCacheConfigurator.getCacheFirst(docRef)
            if (existing != null && existing.exists()) {
                val prevBus = existing.getString("busNumber").orEmpty()
                val prevDriver = existing.getString("driverName").orEmpty()
                val prevConductor = existing.getString("conductorName").orEmpty()
                com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                    docRef.update(commonPayload)
                )
                if (prevBus != cleanedBusNumber || prevDriver != route.driverName.trim() || prevConductor != route.conductorName.trim()) {
                    appendTransportAuditLog(
                        ownerId = ownerId,
                        action = com.example.data.model.AuditLogAction.TRANSPORT_MAPPING_UPDATED,
                        actorUid = uid,
                        actorRole = StaffRole.ADMIN,
                        targetId = docRef.id,
                        targetName = "$cleanedRouteNo ($cleanedBusNumber)",
                        details = "Bus: $prevBus->$cleanedBusNumber | Driver: $prevDriver->${route.driverName.trim()} | Conductor: $prevConductor->${route.conductorName.trim()}"
                    )
                }
            } else {
                commonPayload["ownerId"] = ownerId
                commonPayload["createdAt"] = FieldValue.serverTimestamp()
                com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                    docRef.set(commonPayload)
                )
            }
            val savedRouteId = docRef.id
            val cleanRouteNo = route.routeNo.trim().take(40)
            if (route.driverUid.isNotBlank()) {
                authRoleService.syncBusRouteAssignmentForMember(
                    ownerId = ownerId,
                    memberUid = route.driverUid,
                    routeId = savedRouteId,
                    routeNo = cleanRouteNo,
                    fallbackRole = StaffRole.DRIVER,
                    memberName = route.driverName
                )
            }
            if (route.conductorUid.isNotBlank()) {
                authRoleService.syncBusRouteAssignmentForMember(
                    ownerId = ownerId,
                    memberUid = route.conductorUid,
                    routeId = savedRouteId,
                    routeNo = cleanRouteNo,
                    fallbackRole = StaffRole.CONDUCTOR,
                    memberName = route.conductorName
                )
            }
            if (route.inchargeTeacherUid.isNotBlank()) {
                authRoleService.syncBusRouteAssignmentForMember(
                    ownerId = ownerId,
                    memberUid = route.inchargeTeacherUid,
                    routeId = savedRouteId,
                    routeNo = cleanRouteNo,
                    fallbackRole = StaffRole.BUS_INCHARGE,
                    memberName = route.inchargeTeacherName
                )
            }
            if (route.inchargeTeacher2Uid.isNotBlank()) {
                authRoleService.syncBusRouteAssignmentForMember(
                    ownerId = ownerId,
                    memberUid = route.inchargeTeacher2Uid,
                    routeId = savedRouteId,
                    routeNo = cleanRouteNo,
                    fallbackRole = StaffRole.BUS_INCHARGE,
                    memberName = route.inchargeTeacher2Name
                )
            }
            FirestoreCachedQueryStore.invalidateCollection("bus_routes")
            FirestoreCachedQueryStore.invalidateCollection("audit_logs")
            Result.success(savedRouteId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Bulk upserts BusRoute documents safely without deleting or duplicating existing routes.
     * Returns Pair(createdCount, updatedCount).
     */
    suspend fun bulkUpsertBusRoutes(
        routes: List<BusRoute>,
        ownerId: String,
        authorizedUids: List<String>
    ): Result<Pair<Int, Int>> {
        if (routes.isEmpty()) return Result.success(0 to 0)
        return try {
            requireUserId()
            val uniqueRoutes = com.example.util.BusRouteDeduplicator.deduplicate(routes)
            var created = 0
            var updated = 0
            for (route in uniqueRoutes) {
                val isExisting = route.id.isNotBlank()
                val res = saveBusRoute(route, ownerId, authorizedUids)
                if (res.isSuccess) {
                    if (isExisting) updated++ else created++
                } else {
                    res.exceptionOrNull()?.let { throw it }
                }
            }
            Result.success(created to updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "bus_routes/bulk_upsert")
            Result.failure(e)
        }
    }

    /**
     * Safely merges complementary fields from duplicate `bus_routes` documents into a single
     * canonical document per unique route and removes only the redundant duplicate documents.
     * Requires Admin / Principal permission per Firestore rules.
     */
    suspend fun deduplicateBusRoutesInFirestore(
        ownerId: String,
        authorizedUids: List<String>
    ): Result<com.example.util.BusRouteDeduplicator.DeduplicationCleanupResult> = runCatching {
        requireUserId()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "विद्यालय डेटाबेस अभी तैयार नहीं है।" }

        val snap = FirestoreCacheConfigurator.safeGetQuery(
            db.collection("bus_routes").whereEqualTo("ownerId", cleanOwner)
        ) ?: return@runCatching com.example.util.BusRouteDeduplicator.DeduplicationCleanupResult(
            totalBefore = 0,
            uniqueRemaining = 0,
            removedDuplicatesCount = 0
        )
        val raw = snap.toObjects(
            BusRoute::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        )
        val groups = com.example.util.BusRouteDeduplicator.groupDuplicates(raw)
        val groupsWithDups = groups.filter { it.duplicateDocIds.isNotEmpty() }
        if (groupsWithDups.isEmpty()) {
            return@runCatching com.example.util.BusRouteDeduplicator.DeduplicationCleanupResult(
                totalBefore = raw.size,
                uniqueRemaining = raw.size,
                removedDuplicatesCount = 0
            )
        }

        // Step 1: Persist any merged complementary fields on the surviving canonical route BEFORE deleting duplicates.
        groupsWithDups.forEach { group ->
            if (group.winnerNeedsUpdate && group.winner.id.isNotBlank()) {
                saveBusRoute(group.winner, cleanOwner, authorizedUids).getOrThrow()
            }
        }

        // Step 2: Delete only the redundant duplicate document IDs in safe Firestore batches.
        val allDupIds = groupsWithDups.flatMap { it.duplicateDocIds }.distinct()
        var deleted = 0
        for (chunk in allDupIds.chunked(400)) {
            try {
                val batch = db.batch()
                chunk.forEach { dupId ->
                    batch.delete(db.collection("bus_routes").document(dupId))
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
                deleted += chunk.size
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, "bus_routes/dedup_batch")
                throw e
            }
        }

        com.example.util.BusRouteDeduplicator.DeduplicationCleanupResult(
            totalBefore = raw.size,
            uniqueRemaining = (raw.size - deleted).coerceAtLeast(0),
            removedDuplicatesCount = deleted
        ).also {
            FirestoreCachedQueryStore.invalidateCollection("bus_routes")
        }
    }

    /**
     * Bulk updates existing students' busRouteNo, transportMode, and optional stop/village
     * without ever creating duplicate student records.
     */
    suspend fun bulkAssignStudentsToBusRoutes(
        allocations: List<Triple<String, String, String>>, // Triple(studentId, routeNo, transportModeName)
        optionalVillageByStudentId: Map<String, String> = emptyMap()
    ): Result<Int> {
        if (allocations.isEmpty()) return Result.success(0)
        val docPath = "students"
        return try {
            val uid = requireUserId()
            val deduped = allocations
                .filter { it.first.isNotBlank() }
                .associateBy { it.first }
                .values
                .toList()
            deduped.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (studentId, rawRouteNo, rawMode) ->
                    val cleanedRoute = rawRouteNo.trim().take(40)
                    val mode = TransportMode.safeValueOf(rawMode)
                    val ref = db.collection("students").document(studentId)
                    val updates = mutableMapOf<String, Any>(
                        "busRouteNo" to if (mode == TransportMode.SCHOOL_BUS) cleanedRoute else "",
                        "transportMode" to mode.name,
                        "updatedByUid" to uid,
                        "updatedByName" to currentUserName(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    val stopName = optionalVillageByStudentId[studentId]?.trim().orEmpty()
                    if (stopName.isNotBlank()) {
                        updates["villageName"] = stopName.take(80)
                    }
                    batch.update(ref, updates)
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
            }
            FirestoreCachedQueryStore.invalidateCollection("students")
            Result.success(deduped.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordTransportImportAuditLog(
        ownerId: String,
        actorRole: StaffRole,
        fileName: String,
        datasetLabel: String,
        createdRoutes: Int,
        updatedRoutes: Int,
        staffUpserted: Int,
        studentsMapped: Int,
        skippedCount: Int
    ) {
        val uid = runCatching { requireUserId() }.getOrNull() ?: return
        val summary = "File: ${fileName.take(80)} | Dataset: $datasetLabel | +$createdRoutes new, ~$updatedRoutes updated, $staffUpserted staff, $studentsMapped students, $skippedCount skipped"
        appendTransportAuditLog(
            ownerId = ownerId,
            action = com.example.data.model.AuditLogAction.TRANSPORT_DATA_IMPORT,
            actorUid = uid,
            actorRole = actorRole,
            targetId = "transport_import_${System.currentTimeMillis()}",
            targetName = fileName.ifBlank { datasetLabel }.take(120),
            details = summary
        )
    }

    private suspend fun appendTransportAuditLog(
        ownerId: String,
        action: com.example.data.model.AuditLogAction,
        actorUid: String,
        actorRole: StaffRole,
        targetId: String,
        targetName: String,
        details: String
    ) {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank() || actorUid.isBlank()) return
        val logId = "aud_tr_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        runCatching {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("audit_logs").document(logId).set(
                    mapOf(
                        "ownerId" to cleanOwner,
                        "action" to action.name,
                        "actorUid" to actorUid.trim(),
                        "actorName" to currentUserName().take(120),
                        "actorRole" to actorRole.name,
                        "targetUid" to targetId.trim().take(128),
                        "targetName" to targetName.trim().take(120),
                        "targetEmail" to "",
                        "details" to details.trim().take(580),
                        "timestampMillis" to System.currentTimeMillis(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
        }
    }

    suspend fun updateBusRouteWaypoints(
        routeId: String,
        waypoints: List<String>
    ): Result<Unit> {
        val docPath = "bus_routes/$routeId"
        return try {
            requireUserId()
            require(routeId.isNotBlank()) { "अमान्य बस रूट आईडी।" }
            val cleaned = waypoints
                .map { it.trim().take(120) }
                .filter { it.isNotBlank() }
                .take(30)
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("bus_routes").document(routeId).update(
                    mapOf(
                        "routeWaypoints" to cleaned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            FirestoreCachedQueryStore.invalidateCollection("bus_routes")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun publishBusLiveLocation(
        ownerId: String,
        authorizedUids: List<String>,
        route: BusRoute,
        latitude: Double,
        longitude: Double,
        speedKmh: Double,
        bearing: Double,
        accuracyMeters: Double,
        statusNote: String,
        updatedByRole: StaffRole,
        capturedAtMillis: Long
    ): Result<Unit> {
        val safeRouteId = route.id.ifBlank { sanitizeId(route.routeNo) }
        val docPath = "bus_live_locations/$safeRouteId"
        return try {
            val uid = requireUserId()
            require(safeRouteId.isNotBlank()) { "बस रूट आईडी आवश्यक है।" }
            require(latitude in -90.0..90.0 && longitude in -180.0..180.0) { "अमान्य GPS निर्देशांक।" }

            val safeAuthorized = (authorizedUids + route.authorizedUids + ownerId + uid).distinct().take(50)
            val docRef = db.collection("bus_live_locations").document(safeRouteId)
            val existing = FirestoreCacheConfigurator.getCacheFirst(docRef)
                ?: FirestoreCacheConfigurator.safeGetDocument(docRef)

            if (existing != null && existing.exists()) {
                com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                    docRef.update(
                        mapOf(
                            "routeNo" to route.routeNo.trim().take(40),
                            "busNumber" to route.busNumber.trim().take(40),
                            "driverName" to route.driverName.trim().take(100),
                            "latitude" to latitude,
                            "longitude" to longitude,
                            "speedKmh" to speedKmh.coerceIn(0.0, 250.0),
                            "bearing" to bearing.coerceIn(0.0, 360.0),
                            "accuracyMeters" to accuracyMeters.coerceIn(0.0, 100000.0),
                            "statusNote" to statusNote.trim().take(200),
                            "updatedByUid" to uid,
                            "updatedByName" to currentUserName(),
                            "updatedByRole" to updatedByRole.name,
                            "capturedAtMillis" to capturedAtMillis,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                    docRef.set(
                        mapOf(
                            "ownerId" to ownerId,
                            "authorizedUids" to safeAuthorized,
                            "routeId" to safeRouteId,
                            "routeNo" to route.routeNo.trim().take(40),
                            "busNumber" to route.busNumber.trim().take(40),
                            "driverName" to route.driverName.trim().take(100),
                            "latitude" to latitude,
                            "longitude" to longitude,
                            "speedKmh" to speedKmh.coerceIn(0.0, 250.0),
                            "bearing" to bearing.coerceIn(0.0, 360.0),
                            "accuracyMeters" to accuracyMeters.coerceIn(0.0, 100000.0),
                            "statusNote" to statusNote.trim().take(200),
                            "updatedByUid" to uid,
                            "updatedByName" to currentUserName(),
                            "updatedByRole" to updatedByRole.name,
                            "capturedAtMillis" to capturedAtMillis,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Links and verifies a Bus GPS device (`bus_gps_devices/{routeId}`), syncs `gpsTrackingId` on `bus_routes`,
     * and publishes an initial live verified coordinate ping to `bus_live_locations/{routeId}` so the bus
     * immediately renders as Active & Live on the map.
     */
    suspend fun saveAndVerifyBusGpsDevice(
        ownerId: String,
        authorizedUids: List<String>,
        route: BusRoute,
        deviceIdOrImei: String,
        simOrProvider: String,
        trackingMode: GpsTrackingMode,
        webhookOrApiEndpoint: String,
        active: Boolean,
        verifiedLatitude: Double,
        verifiedLongitude: Double,
        accuracyMeters: Double,
        updatedByRole: StaffRole
    ): Result<BusGpsDevice> {
        val safeRouteId = route.id.ifBlank { sanitizeId(route.routeNo) }
        val docPath = "bus_gps_devices/$safeRouteId"
        return try {
            val uid = requireUserId()
            require(safeRouteId.isNotBlank()) { "बस रूट आईडी आवश्यक है।" }
            val validationErr = com.example.util.BusGpsTelemetryHelper.validateDeviceOnboarding(
                deviceIdOrImei = deviceIdOrImei,
                simOrProvider = simOrProvider,
                trackingMode = trackingMode,
                webhookOrApiEndpoint = webhookOrApiEndpoint
            )
            require(validationErr == null) { validationErr ?: "अमान्य GPS डिवाइस विवरण।" }

            val nowMillis = System.currentTimeMillis()
            val signalLabel = com.example.util.BusGpsTelemetryHelper.estimateSignalStrengthLabel(accuracyMeters)
            val safeAuthorized = (authorizedUids + route.authorizedUids + ownerId + uid).distinct().take(50)
            val cleanDeviceId = deviceIdOrImei.trim().take(64)
            val cleanSim = simOrProvider.trim().take(80)
            val cleanWebhook = webhookOrApiEndpoint.trim().take(240)
            val actorName = currentUserName()

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "authorizedUids" to safeAuthorized,
                "routeId" to safeRouteId,
                "routeNo" to route.routeNo.trim().take(40),
                "routeName" to route.routeName.trim().take(120),
                "busNumber" to route.busNumber.trim().take(40),
                "deviceIdOrImei" to cleanDeviceId,
                "simOrProvider" to cleanSim,
                "trackingMode" to trackingMode.name,
                "webhookOrApiEndpoint" to cleanWebhook,
                "active" to active,
                "verifiedLive" to active,
                "signalStrength" to signalLabel.take(60),
                "lastLatitude" to verifiedLatitude,
                "lastLongitude" to verifiedLongitude,
                "lastVerifiedAtMillis" to nowMillis,
                "configuredByUid" to uid,
                "configuredByName" to actorName.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("bus_gps_devices").document(safeRouteId).set(payload, SetOptions.merge())
            )

            // Sync gpsTrackingId on the BusRoute record without blocking offline mode
            runCatching {
                com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                    db.collection("bus_routes").document(safeRouteId).update(
                        mapOf(
                            "gpsTrackingId" to cleanDeviceId.take(60),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }

            // Publish initial verified live location ping if active
            if (active && verifiedLatitude in -90.0..90.0 && verifiedLongitude in -180.0..180.0) {
                publishBusLiveLocation(
                    ownerId = ownerId,
                    authorizedUids = safeAuthorized,
                    route = route,
                    latitude = verifiedLatitude,
                    longitude = verifiedLongitude,
                    speedKmh = 0.0,
                    bearing = 0.0,
                    accuracyMeters = accuracyMeters.coerceAtLeast(10.0),
                    statusNote = "GPS डिवाइस ($cleanDeviceId) सफलतापूर्वक कनेक्ट व सक्रिय",
                    updatedByRole = updatedByRole,
                    capturedAtMillis = nowMillis
                )
            }

            FirestoreCachedQueryStore.invalidateCollection("bus_gps_devices")
            FirestoreCachedQueryStore.invalidateCollection("bus_routes")
            Result.success(
                BusGpsDevice(
                    id = safeRouteId,
                    ownerId = ownerId,
                    authorizedUids = safeAuthorized,
                    routeId = safeRouteId,
                    routeNo = route.routeNo,
                    routeName = route.routeName,
                    busNumber = route.busNumber,
                    deviceIdOrImei = cleanDeviceId,
                    simOrProvider = cleanSim,
                    trackingMode = trackingMode.name,
                    webhookOrApiEndpoint = cleanWebhook,
                    active = active,
                    verifiedLive = active,
                    signalStrength = signalLabel,
                    lastLatitude = verifiedLatitude,
                    lastLongitude = verifiedLongitude,
                    lastVerifiedAtMillis = nowMillis,
                    configuredByUid = uid,
                    configuredByName = actorName
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBusRoute(routeId: String): Result<Unit> {
        val docPath = "bus_routes/$routeId"
        return try {
            requireUserId()
            require(routeId.isNotBlank()) { "अमान्य बस रूट आईडी।" }
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("bus_routes").document(routeId).delete()
            )
            runCatching {
                com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                    db.collection("bus_live_locations").document(routeId).delete()
                )
            }
            runCatching {
                com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(
                    db.collection("bus_gps_devices").document(routeId).delete()
                )
            }
            FirestoreCachedQueryStore.invalidateCollection("bus_routes")
            FirestoreCachedQueryStore.invalidateCollection("bus_gps_devices")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTransportAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        route: BusRoute,
        tripType: BusTripType,
        entries: Map<String, String>,
        entryTimestamps: Map<String, String>,
        markedByRole: StaffRole,
        affectedClasses: Set<Pair<String, String>> = emptySet()
    ): Result<Unit> {
        val safeRouteId = route.id.ifBlank { sanitizeId(route.routeNo) }
        val recordId = sanitizeId("${ownerId}_${dateIso}_${safeRouteId}_${tripType.name}")
        val docPath = "transport_attendance/$recordId"
        return try {
            val uid = requireUserId()
            require(dateIso.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "अमान्य दिनांक प्रारूप।" }
            require(route.routeNo.isNotBlank() && route.busNumber.isNotBlank()) { "बस रूट विवरण आवश्यक हैं।" }

            val total = entries.size.toLong()
            val boarded = entries.values.count { it == "BOARDED" }.toLong()
            val arrivedDropped = entries.values.count { it == "ARRIVED_DROPPED" }.toLong()
            val absent = entries.values.count { it == "ABSENT" }.toLong()
            val safeAuthorized = (authorizedUids + route.authorizedUids + ownerId + uid).distinct().take(50)

            val docRef = db.collection("transport_attendance").document(recordId)
            val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
            if (existing != null && existing.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    docRef.update(
                        mapOf(
                            "routeNo" to route.routeNo.trim().take(40),
                            "busNumber" to route.busNumber.trim().take(40),
                            "totalStudents" to total,
                            "boardedCount" to boarded,
                            "arrivedDroppedCount" to arrivedDropped,
                            "absentCount" to absent,
                            "entries" to entries,
                            "entryTimestamps" to entryTimestamps,
                            "markedByUid" to uid,
                            "markedByName" to currentUserName(),
                            "markedByRole" to markedByRole.name,
                            "markedBy" to uid,
                            "role" to StaffRole.ATTENDANCE_SOURCE_BUS_STAFF,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    docRef.set(
                        mapOf(
                            "ownerId" to ownerId,
                            "authorizedUids" to safeAuthorized,
                            "dateIso" to dateIso,
                            "routeId" to safeRouteId,
                            "routeNo" to route.routeNo.trim().take(40),
                            "busNumber" to route.busNumber.trim().take(40),
                            "tripType" to tripType.name,
                            "totalStudents" to total,
                            "boardedCount" to boarded,
                            "arrivedDroppedCount" to arrivedDropped,
                            "absentCount" to absent,
                            "entries" to entries,
                            "entryTimestamps" to entryTimestamps,
                            "markedByUid" to uid,
                            "markedByName" to currentUserName(),
                            "markedByRole" to markedByRole.name,
                            "markedBy" to uid,
                            "role" to StaffRole.ATTENDANCE_SOURCE_BUS_STAFF,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            val nowMillis = System.currentTimeMillis()
            val markerName = currentUserName()
            val affectedClassesSummary = affectedClasses
                .map { (c, s) -> if (s.isNotBlank()) "$c-$s" else c }
                .sorted()
                .joinToString(", ")
            val busAlert = com.example.util.AttendanceNotificationFormatter.buildBusAttendanceAlert(
                dateIso = dateIso,
                tripType = tripType,
                routeNo = route.routeNo,
                busNumber = route.busNumber,
                markedByName = markerName,
                markedByRole = markedByRole,
                totalStudents = total,
                pickedUpOrDroppedCount = boarded + arrivedDropped,
                absentCount = absent,
                nowMillis = nowMillis,
                affectedClassesSummary = affectedClassesSummary
            )
            AttendanceNotificationDispatcher.dispatchToAdminAndClassTeachers(
                db = db,
                ownerId = ownerId,
                actorUid = uid,
                actorName = markerName,
                alert = busAlert,
                statusTag = "SAVED",
                idPrefix = "bus_${tripType.eventCode}_${safeRouteId}_$dateIso",
                affectedClasses = affectedClasses,
                broadcastToApprovedStaff = true,
                nowMillis = nowMillis
            )
            FirestoreCachedQueryStore.invalidateCollection("transport_attendance")
            FirestoreCachedQueryStore.invalidateCollection("app_notifications")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun assignStudentsToBusRoute(
        studentIdsToAssign: List<String>,
        studentIdsToUnassign: List<String>,
        routeNo: String
    ): Result<Int> {
        val docPath = "students"
        return try {
            val uid = requireUserId()
            val cleanedRoute = routeNo.trim().take(40)
            val totalOps = studentIdsToAssign.size + studentIdsToUnassign.size
            if (totalOps == 0) return Result.success(0)

            val allOps = buildList {
                studentIdsToAssign.distinct().forEach { id -> add(id to true) }
                studentIdsToUnassign.distinct().forEach { id -> add(id to false) }
            }
            allOps.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (studentId, assign) ->
                    val ref = db.collection("students").document(studentId)
                    val updates = mapOf(
                        "busRouteNo" to if (assign) cleanedRoute else "",
                        "transportMode" to if (assign && cleanedRoute.isNotBlank()) TransportMode.SCHOOL_BUS.name else TransportMode.SELF.name,
                        "updatedByUid" to uid,
                        "updatedByName" to currentUserName(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.update(ref, updates)
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
            }
            FirestoreCachedQueryStore.invalidateCollection("students")
            Result.success(allOps.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCustomClassesAndSections(
        ownerId: String,
        classes: List<String>,
        sections: List<String>
    ): Result<Unit> {
        val docPath = "school_settings/$ownerId"
        return try {
            requireUserId()
            val cleanedClasses = classes.map { it.trim().take(20) }.filter { it.isNotBlank() }.distinct().take(30)
            val cleanedSections = sections.map { it.trim().uppercase().take(10) }.filter { it.isNotBlank() }.distinct().take(20)
            require(cleanedClasses.isNotEmpty()) { "कम से कम 1 कक्षा आवश्यक है।" }
            require(cleanedSections.isNotEmpty()) { "कम से कम 1 सेक्शन आवश्यक है।" }
            FirestoreCacheConfigurator.awaitOfflineSafe(
                db.collection("school_settings").document(ownerId).update(
                    mapOf(
                        "customClasses" to cleanedClasses,
                        "customSections" to cleanedSections,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- APP VERSION UPDATE NOTIFICATION (PLAY-POLICY COMPLIANT ONE-TAP UPDATE) ---

    fun observeLatestAppRelease(): Flow<AppReleaseInfo?> {
        return FirestoreCachedQueryStore.observeCachedDocument(
            cacheKey = "latest_app_release_$DOC_CURRENT_APP_RELEASE",
            collectionGroup = COLLECTION_APP_RELEASES,
            docRefProvider = {
                db.collection(COLLECTION_APP_RELEASES).document(DOC_CURRENT_APP_RELEASE)
            },
            mapper = { snap ->
                if (snap == null || !snap.exists()) null
                else snap.toObject(AppReleaseInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )
    }

    suspend fun publishAppRelease(
        ownerId: String,
        latestVersionCode: Int,
        latestVersionName: String,
        minSupportedVersionCode: Int,
        releaseTitle: String,
        releaseNotes: String,
        updateUrl: String,
        forceUpdate: Boolean,
        publisherName: String
    ): Result<AppReleaseInfo> {
        val docRef = db.collection(COLLECTION_APP_RELEASES).document(DOC_CURRENT_APP_RELEASE)
        return try {
            val uid = requireUserId()
            require(latestVersionCode >= 1) { "Version Code 1 या अधिक होना चाहिए।" }
            val cleanVersionName = latestVersionName.trim().take(40)
            require(cleanVersionName.isNotBlank()) { "Version Name आवश्यक है (उदा. 1.2)।" }
            val cleanUrl = updateUrl.trim().take(500)
            require(AppReleaseInfo.isValidSafeUpdateUrl(cleanUrl)) {
                "अपडेट लिंक केवल सत्यापित https:// या Google Play (market://) URL होना चाहिए।"
            }
            val cleanMinCode = minSupportedVersionCode.coerceIn(1, latestVersionCode)
            val cleanTitle = releaseTitle.trim().ifBlank { "नया ऐप अपडेट उपलब्ध (v$cleanVersionName)" }.take(120)
            val cleanNotes = releaseNotes.trim().take(1200)
            val cleanPublisher = publisherName.trim().ifBlank { currentUserName() }.take(100)
            val nowMillis = System.currentTimeMillis()

            val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
            if (existing != null && existing.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    docRef.update(
                        mapOf(
                            "ownerId" to ownerId,
                            "latestVersionCode" to latestVersionCode,
                            "latestVersionName" to cleanVersionName,
                            "minSupportedVersionCode" to cleanMinCode,
                            "releaseTitle" to cleanTitle,
                            "releaseNotes" to cleanNotes,
                            "updateUrl" to cleanUrl,
                            "forceUpdate" to forceUpdate,
                            "publishedByUid" to uid,
                            "publishedByName" to cleanPublisher,
                            "publishedAtMillis" to nowMillis,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    docRef.set(
                        mapOf(
                            "ownerId" to ownerId,
                            "latestVersionCode" to latestVersionCode,
                            "latestVersionName" to cleanVersionName,
                            "minSupportedVersionCode" to cleanMinCode,
                            "releaseTitle" to cleanTitle,
                            "releaseNotes" to cleanNotes,
                            "updateUrl" to cleanUrl,
                            "forceUpdate" to forceUpdate,
                            "publishedByUid" to uid,
                            "publishedByName" to cleanPublisher,
                            "publishedAtMillis" to nowMillis,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_RELEASES)
            Result.success(
                AppReleaseInfo(
                    id = DOC_CURRENT_APP_RELEASE,
                    ownerId = ownerId,
                    latestVersionCode = latestVersionCode,
                    latestVersionName = cleanVersionName,
                    minSupportedVersionCode = cleanMinCode,
                    releaseTitle = cleanTitle,
                    releaseNotes = cleanNotes,
                    updateUrl = cleanUrl,
                    forceUpdate = forceUpdate,
                    publishedByUid = uid,
                    publishedByName = cleanPublisher,
                    publishedAtMillis = nowMillis
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Live listener for the signed-in user's own `/user_permissions/{userId}` document so overrides
     * propagate instantaneously without requiring logout or app restart.
     */
    fun observeOwnUserPermissionOverride(userId: String): Flow<UserPermissionOverrideDoc?> {
        val cleanUid = userId.trim()
        if (cleanUid.isBlank()) return flowOf(null)
        return db.collection(COLLECTION_USER_PERMISSIONS)
            .document(cleanUid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserPermissionOverrideDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { emit(null) }
    }

    /**
     * Session-cached query for all `/user_permissions` override docs in a school workspace
     * (readable by Super Admin, Admin, Principal, or delegated `user_permissions.manage` users).
     */
    fun observeUserPermissionOverridesForSchool(ownerId: String): Flow<List<UserPermissionOverrideDoc>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "user_permissions_school_$cleanOwner",
            collectionGroup = COLLECTION_USER_PERMISSIONS,
            queryProvider = {
                db.collection(COLLECTION_USER_PERMISSIONS).whereEqualTo("ownerId", cleanOwner)
            },
            mapper = { qs ->
                qs.documents.mapNotNull { snap ->
                    snap.toObject(UserPermissionOverrideDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
        )
    }

    /**
     * Session-cached query for immutable `/permission_audit_logs` records for a school workspace.
     */
    fun observePermissionAuditLogsForSchool(ownerId: String): Flow<List<PermissionAuditLogDoc>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "permission_audit_logs_$cleanOwner",
            collectionGroup = COLLECTION_PERMISSION_AUDIT_LOGS,
            queryProvider = {
                db.collection(COLLECTION_PERMISSION_AUDIT_LOGS)
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("timestampMillis", Query.Direction.DESCENDING)
                    .limit(50)
            },
            mapper = { qs ->
                qs.documents.mapNotNull { snap ->
                    snap.toObject(PermissionAuditLogDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedByDescending { it.timestampMillis }
            }
        )
    }

    suspend fun loadPermissionAuditLogsPage(
        ownerId: String,
        pageSize: Int = 40,
        startAfterCursor: DocumentSnapshot? = null
    ): Result<FirestorePageResult<PermissionAuditLogDoc>> = runCatching {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return@runCatching FirestorePageResult(emptyList())
        FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "permission_audit_logs_$cleanOwner",
            collectionGroup = COLLECTION_PERMISSION_AUDIT_LOGS,
            pageSize = pageSize,
            cursor = startAfterCursor,
            queryProvider = {
                db.collection(COLLECTION_PERMISSION_AUDIT_LOGS)
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("timestampMillis", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    doc.toObject(
                        PermissionAuditLogDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
        )
    }

    /**
     * Atomically writes `/user_permissions/{targetUserId}` and appends an immutable
     * `/permission_audit_logs/{logId}` entry in a single Firestore `WriteBatch`.
     * Enforces Super Admin protection (cannot edit or downgrade Super Admin accounts).
     */
    suspend fun saveUserPermissionOverride(
        ownerId: String,
        targetProfile: StaffProfile,
        modules: Map<AppModuleKey, Map<ModuleActionKey, TriStateOverride>>,
        dataScope: AcademicDataScopeOverride,
        note: String,
        expiresAtMillis: Long,
        actorRole: StaffRole,
        actorEmail: String,
        actorName: String,
        previousDoc: UserPermissionOverrideDoc?,
        isReset: Boolean = false
    ): Result<UserPermissionOverrideDoc> {
        val cleanOwner = ownerId.trim()
        val targetUid = targetProfile.userId.ifBlank { targetProfile.id }.trim()
        val docPath = "$COLLECTION_USER_PERMISSIONS/$targetUid"
        return try {
            val actorUid = requireUserId()
            require(cleanOwner.isNotBlank()) { "School ownerId आवश्यक है।" }
            require(targetUid.isNotBlank()) { "मान्य उपयोगकर्ता UID आवश्यक है।" }

            val targetRole = targetProfile.roleEnum
            if (com.example.util.ModulePermissionResolver.isProtectedSuperAdmin(
                    role = targetRole,
                    email = targetProfile.email,
                    uid = targetUid,
                    ownerId = cleanOwner
                )
            ) {
                return Result.failure(
                    SecurityException("Super Admin खाते की अनुमतियों को बदला, घटाया या लॉक नहीं किया जा सकता।")
                )
            }

            // Sanitize modules map: only keep explicit ALLOW/DENY entries
            val sanitizedModules: Map<String, Map<String, String>> = if (isReset) {
                emptyMap()
            } else {
                modules.entries.mapNotNull { (modKey, actMap) ->
                    val cleanedActions = actMap.entries
                        .filter { (_, decision) -> decision != TriStateOverride.INHERIT }
                        .associate { (actKey, decision) -> actKey.key to decision.wireValue }
                    if (cleanedActions.isEmpty()) null else modKey.key to cleanedActions
                }.toMap()
            }

            val cleanScope = if (isReset) AcademicDataScopeOverride.INHERIT else dataScope
            val cleanNote = note.trim().take(300)
            val cleanExpiry = if (isReset) 0L else expiresAtMillis.coerceAtLeast(0L)
            val cleanActorName = actorName.trim().ifBlank { currentUserName() }.take(120)
            val nowMillis = System.currentTimeMillis()

            val permRef = db.collection(COLLECTION_USER_PERMISSIONS).document(targetUid)
            val existingSnap = FirestoreCacheConfigurator.safeGetDocument(permRef)
            val existingCreatedAt = existingSnap?.getTimestamp("createdAt")

            val payload = linkedMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "userId" to targetUid,
                "userEmail" to targetProfile.email.trim().lowercase().take(150),
                "userName" to targetProfile.displayName.trim().ifBlank { "Staff Member" }.take(120),
                "userRole" to targetRole.name,
                "userDesignation" to targetProfile.designation.trim().take(80),
                "staffUniqueId" to targetProfile.resolvedUniqueId.trim().take(40),
                "modules" to sanitizedModules,
                "dataScope" to cleanScope.wireValue,
                "note" to cleanNote,
                "expiresAtMillis" to cleanExpiry,
                "updatedByUid" to actorUid,
                "updatedByName" to cleanActorName,
                "updatedByRole" to actorRole.name,
                "updatedAt" to FieldValue.serverTimestamp(),
                "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp())
            )

            val prevJson = JSONObject(previousDoc?.modules ?: emptyMap<String, Any>()).toString().take(4000)
            val newJson = JSONObject(sanitizedModules).toString().take(4000)
            val overrideCount = sanitizedModules.values.sumOf { it.size } +
                if (cleanScope != AcademicDataScopeOverride.INHERIT) 1 else 0
            val summary = if (isReset) {
                "सभी व्यक्तिगत अनुमति ओवरराइड हटाकर भूमिका डिफ़ॉल्ट पर रीसेट किया गया (Reset all overrides to role defaults)."
            } else {
                buildString {
                    append("${targetProfile.displayName}: $overrideCount ओवरराइड सहेजे गए")
                    if (cleanScope != AcademicDataScopeOverride.INHERIT) {
                        append(" • डेटा दायरा: ${cleanScope.labelEn}")
                    }
                    if (cleanExpiry > 0L) append(" • समाप्ति तिथि सेट")
                }.take(300)
            }

            val logRef = db.collection(COLLECTION_PERMISSION_AUDIT_LOGS).document()
            val auditPayload = linkedMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "targetUserId" to targetUid,
                "targetUserName" to targetProfile.displayName.trim().take(120),
                "targetUserEmail" to targetProfile.email.trim().lowercase().take(150),
                "targetUserRole" to targetRole.name,
                "actionType" to if (isReset) "OVERRIDE_RESET" else "OVERRIDE_SAVED",
                "actionSummary" to summary,
                "previousModulesJson" to prevJson,
                "newModulesJson" to newJson,
                "previousDataScope" to (previousDoc?.dataScope ?: AcademicDataScopeOverride.INHERIT.wireValue),
                "newDataScope" to cleanScope.wireValue,
                "reasonNote" to cleanNote,
                "expiresAtMillis" to cleanExpiry,
                "actorUid" to actorUid,
                "actorName" to cleanActorName,
                "actorRole" to actorRole.name,
                "timestampMillis" to nowMillis,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(permRef, payload)
            batch.set(logRef, auditPayload)
            FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_USER_PERMISSIONS)
            FirestoreCachedQueryStore.invalidateCollection(COLLECTION_PERMISSION_AUDIT_LOGS)

            Result.success(
                UserPermissionOverrideDoc(
                    id = targetUid,
                    ownerId = cleanOwner,
                    userId = targetUid,
                    userEmail = targetProfile.email.trim().lowercase(),
                    userName = targetProfile.displayName.trim(),
                    userRole = targetRole.name,
                    userDesignation = targetProfile.designation.trim(),
                    staffUniqueId = targetProfile.resolvedUniqueId.trim(),
                    modules = sanitizedModules,
                    dataScope = cleanScope.wireValue,
                    note = cleanNote,
                    expiresAtMillis = cleanExpiry,
                    updatedByUid = actorUid,
                    updatedByName = cleanActorName,
                    updatedByRole = actorRole.name
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_SCHOOL_SETTINGS = "school_settings"
        const val COLLECTION_USERS = "users"
        const val COLLECTION_STAFF_PROFILES = "staff_profiles"
        const val COLLECTION_USER_PERMISSIONS = "user_permissions"
        const val COLLECTION_PERMISSION_AUDIT_LOGS = "permission_audit_logs"
        const val COLLECTION_APP_RELEASES = "app_releases"
        const val DOC_CURRENT_APP_RELEASE = "current"

        fun mergeSingleStudentEntry(
            existingEntries: Map<String, String>,
            studentId: String,
            status: AttendanceStatus
        ): Map<String, String> =
            FirestoreAttendanceRepository.mergeSingleStudentEntry(
                existingEntries = existingEntries,
                studentId = studentId,
                status = status
            )
    }
}
