package com.example.data.repository

import android.content.Context
import java.util.Locale
import com.example.R
import com.example.auth.FirebaseAuthRoleService
import com.example.auth.RoleAssignmentSpec
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AccountStatus
import com.example.data.model.AppNotificationType
import com.example.data.model.AttendanceLockStatus
import com.example.data.model.AttendanceModificationAudit
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.AuditLogAction
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.ClassPermissionFlags
import com.example.data.model.ClassTeacherBusConfirmation
import com.example.data.model.NotificationDeliveryChannel
import com.example.data.model.NotificationDeliveryLog
import com.example.data.model.NotificationDeliveryStatus
import com.example.data.model.NotificationGatewayMode
import com.example.data.model.NotificationTemplateConfig
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SchoolWing
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TransportAttendanceRecord
import com.example.data.model.WingAccessLevel
import com.example.data.model.WingAccessStatus
import com.example.data.model.WingModuleKey
import com.example.data.model.WingModulePermissionSet
import com.example.data.model.WingReportScope
import com.example.util.AdvancedAttendanceAndPermissionHelper
import com.example.util.AttendanceNotificationFormatter
import com.example.util.CentralizedPermissionService
import com.example.util.WingPermissionEngine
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
import kotlinx.coroutines.tasks.await

/**
 * Cloud Firestore repository for:
 *  - Granular per-class teacher permission grants (`teacher_permission_grants`)
 *  - Mandatory Attendance Locking & Principal/Admin Unlock/Edit with immutable history (`attendance_modification_logs`)
 *  - Two-Event Bus Attendance (`ARRIVAL` & `DEPARTURE`) with automatic Principal/Admin/Teacher alerts
 *  - Class Teacher Bus Attendance Review Confirmations (`class_teacher_confirmations`)
 *  - Idempotent Parent SMS & WhatsApp Delivery Logs (`notification_delivery_logs`) & Templates (`notification_configs`)
 */
class AdvancedAttendanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val grantsCol get() = db.collection(COLLECTION_TEACHER_GRANTS)
    private val confirmationsCol get() = db.collection(COLLECTION_CONFIRMATIONS)
    private val modLogsCol get() = db.collection(COLLECTION_MODIFICATION_LOGS)
    private val deliveryLogsCol get() = db.collection(COLLECTION_DELIVERY_LOGS)
    private val notifConfigCol get() = db.collection(COLLECTION_NOTIFICATION_CONFIGS)
    private val notificationsCol get() = db.collection(COLLECTION_APP_NOTIFICATIONS)
    private val auditLogsCol get() = db.collection(COLLECTION_AUDIT_LOGS)
    private val classAttendanceCol get() = db.collection(COLLECTION_ATTENDANCE_RECORDS)
    private val transportAttendanceCol get() = db.collection(COLLECTION_TRANSPORT_ATTENDANCE)
    private val authRoleService = FirebaseAuthRoleService(db, auth)

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) throw IllegalStateException("Google साइन-इन आवश्यक है।")
        return uid
    }

    private fun currentUserName(): String {
        val user = auth.currentUser
        return (user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")
            ?: "Staff").take(100)
    }

    private fun sanitizeId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)

    // =========================================================================
    // 1. GRANULAR PER-TEACHER & CLASS-SPECIFIC PERMISSION GRANTS
    // =========================================================================

    fun observeAllTeacherPermissionGrants(ownerId: String): Flow<List<TeacherPermissionGrant>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "teacher_grants_$cleanOwner",
            collectionGroup = COLLECTION_TEACHER_GRANTS,
            queryProvider = { grantsCol.whereEqualTo("ownerId", cleanOwner) },
            mapper = { snap ->
                snap.toObjects(
                    TeacherPermissionGrant::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.teacherName.lowercase() }
            }
        )
    }

    fun observeOwnTeacherPermissionGrant(ownerId: String, teacherUid: String): Flow<TeacherPermissionGrant?> {
        val cleanOwner = ownerId.trim()
        val cleanUid = teacherUid.trim()
        if (cleanOwner.isBlank() || cleanUid.isBlank()) return kotlinx.coroutines.flow.flowOf(null)
        val docId = sanitizeId("${cleanOwner}_${cleanUid}")
        return FirestoreCachedQueryStore.observeCachedDocument(
            cacheKey = "own_teacher_grant_${cleanOwner}_$cleanUid",
            collectionGroup = COLLECTION_TEACHER_GRANTS,
            docRefProvider = { grantsCol.document(docId) },
            mapper = { snap ->
                if (snap != null && snap.exists()) {
                    snap.toObject(
                        TeacherPermissionGrant::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else null
            }
        )
    }

    suspend fun saveTeacherPermissionGrant(
        grant: TeacherPermissionGrant,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(actorRole.isAdminOrPrincipal) {
            "केवल प्राचार्य या एडमिन ही शिक्षक अनुमतियाँ अपडेट कर सकते हैं।"
        }
        require(grant.ownerId.isNotBlank() && grant.teacherUid.isNotBlank()) { "अमान्य शिक्षक या विद्यालय आईडी।" }

        val docId = sanitizeId("${grant.ownerId}_${grant.teacherUid}")
        val nowMillis = System.currentTimeMillis()
        val docRef = grantsCol.document(docId)
        val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)

        val serializedClassGrants = grant.classSpecificGrants.mapValues { (_, flags) ->
            mapOf(
                "canViewStudents" to flags.canViewStudents,
                "canViewAttendance" to flags.canViewAttendance,
                "canMarkAttendance" to flags.canMarkAttendance,
                "canEditAttendanceBeforeLock" to flags.canEditAttendanceBeforeLock,
                "canEditStudentProfile" to flags.canEditStudentProfile,
                "canUpdateStudentMobile" to flags.canUpdateStudentMobile,
                "canUpdateStudentAddress" to flags.canUpdateStudentAddress,
                "canUpdateStudentInfo" to flags.canUpdateStudentInfo,
                "canViewReports" to flags.canViewReports,
                "canExportReports" to flags.canExportReports,
                "canManageAssignedClasses" to flags.canManageAssignedClasses
            )
        }

        val payload = hashMapOf<String, Any>(
            "ownerId" to grant.ownerId.trim(),
            "teacherUid" to grant.teacherUid.trim(),
            "teacherUserId" to grant.teacherUserId.trim().take(64),
            "teacherName" to grant.teacherName.trim().take(120),
            "teacherEmail" to grant.teacherEmail.trim().lowercase(Locale.ROOT).take(150),
            "isClassTeacher" to grant.isClassTeacher,
            "classTeacherClass" to grant.classTeacherClass.trim().take(20),
            "classTeacherSection" to grant.classTeacherSection.trim().take(10),
            "additionalClassTeacherSections" to grant.additionalClassTeacherSections.distinct().take(10),
            "subjectAssignedClasses" to grant.subjectAssignedClasses.distinct().take(40),
            "globalViewStudents" to grant.globalViewStudents,
            "globalViewAttendance" to grant.globalViewAttendance,
            "globalMarkAttendance" to grant.globalMarkAttendance,
            "globalEditAttendanceBeforeLock" to grant.globalEditAttendanceBeforeLock,
            "globalEditStudentProfile" to grant.globalEditStudentProfile,
            "globalUpdateStudentMobile" to grant.globalUpdateStudentMobile,
            "globalUpdateStudentAddress" to grant.globalUpdateStudentAddress,
            "globalUpdateStudentInfo" to grant.globalUpdateStudentInfo,
            "globalViewReports" to grant.globalViewReports,
            "globalExportReports" to grant.globalExportReports,
            "globalManageAssignedClasses" to grant.globalManageAssignedClasses,
            "classSpecificGrants" to serializedClassGrants,
            "updatedByUid" to uid,
            "updatedByName" to actorName.ifBlank { currentUserName() }.take(100),
            "updatedAtMillis" to nowMillis,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing?.exists() != true) {
            payload["createdAt"] = FieldValue.serverTimestamp()
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
        } else {
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(payload))
        }
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_TEACHER_GRANTS)

        val cleanEmail = grant.teacherEmail.trim().lowercase(Locale.ROOT)
        // Mirror ALL authorized class-sections (Class Teacher + Subject + Grant overrides) into /users/{teacherUid}
        // so database-level Firestore Rules allow reading ONLY authorized students and marking ONLY permitted attendance.
        runCatching {
            val markableClassKeys = grant.classSpecificGrants
                .filterValues { it.canMarkAttendance }
                .keys
                .toList()
            val viewableClassKeys = grant.classSpecificGrants
                .filterValues { it.canViewStudents || it.canViewAttendance || it.canMarkAttendance }
                .keys
                .toList()
            val ctPrimaryKey = if (grant.isClassTeacher && grant.classTeacherClass.isNotBlank()) {
                listOf(
                    com.example.auth.FirebaseAuthRoleService.normalizeClassSectionKey(
                        grant.classTeacherClass,
                        grant.classTeacherSection.ifBlank { "A" }
                    )
                )
            } else emptyList()
            val allClassKeys = (ctPrimaryKey + grant.additionalClassTeacherSections + grant.subjectAssignedClasses + viewableClassKeys)
                .map { it.trim().uppercase(Locale.ROOT).replace("-", "_") }
                .filter { it.contains("_") }
                .distinct()

            authRoleService.assignUserRoleAndAssignments(
                ownerId = grant.ownerId,
                targetUid = grant.teacherUid,
                targetEmail = cleanEmail,
                targetDisplayName = grant.teacherName,
                spec = RoleAssignmentSpec(
                    role = StaffRole.TEACHER,
                    accountStatus = AccountStatus.APPROVED,
                    isClassTeacher = grant.isClassTeacher,
                    classTeacherClass = grant.classTeacherClass,
                    classTeacherSection = grant.classTeacherSection,
                    assignedClassSections = allClassKeys,
                    canMarkClassAttendance = grant.globalMarkAttendance || grant.isClassTeacher || markableClassKeys.isNotEmpty(),
                    canMarkBusAttendance = false
                )
            )
        }

        // Ensure teacher UID & lowercase email + TEACHER role are registered on school_settings/{ownerId}
        runCatching {
            val settingsRef = db.collection("school_settings").document(grant.ownerId.trim())
            val settingsSnap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
            if (settingsSnap?.exists() == true) {
                val adminRoles = setOf("SUPER_ADMIN", "ADMIN", "PRINCIPAL", "VICE_PRINCIPAL")
                val cleanTeacherUid = grant.teacherUid.trim()
                val settingsUpdate = mutableMapOf<String, Any>(
                    "authorizedUids" to FieldValue.arrayUnion(cleanTeacherUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                @Suppress("UNCHECKED_CAST")
                val roleByUid = ((settingsSnap.get("roleByUid") as? Map<String, Any?>) ?: emptyMap())
                    .mapNotNull { (k, v) -> (v as? String)?.let { k to it } }
                    .toMap()
                    .toMutableMap()
                if (cleanTeacherUid.isNotBlank() && roleByUid[cleanTeacherUid] !in adminRoles) {
                    roleByUid[cleanTeacherUid] = StaffRole.TEACHER.name
                    settingsUpdate["roleByUid"] = roleByUid
                }
                if (cleanEmail.isNotBlank() && cleanEmail.contains("@")) {
                    settingsUpdate["authorizedEmails"] = FieldValue.arrayUnion(cleanEmail)
                    @Suppress("UNCHECKED_CAST")
                    val roleByEmail = ((settingsSnap.get("roleByEmail") as? Map<String, Any?>) ?: emptyMap())
                        .mapNotNull { (k, v) -> (v as? String)?.let { k to it } }
                        .toMap()
                        .toMutableMap()
                    if (roleByEmail[cleanEmail] !in adminRoles) {
                        roleByEmail[cleanEmail] = StaffRole.TEACHER.name
                        settingsUpdate["roleByEmail"] = roleByEmail
                    }
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(settingsRef.update(settingsUpdate))
            }
        }

        // Keep single source of truth: mirror primary Class Teacher status into class_teacher_assignments
        if (grant.isClassTeacher && grant.classTeacherClass.isNotBlank()) {
            runCatching {
                val cls = grant.classTeacherClass.trim().take(20)
                val sec = grant.classTeacherSection.trim().ifBlank { "A" }.uppercase(Locale.ROOT).take(10)
                val ctDocId = "${grant.ownerId.trim()}_${cls}_${sec}"
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    .take(120)
                val ctRef = db.collection("class_teacher_assignments").document(ctDocId)
                val ctSnap = FirestoreCacheConfigurator.safeGetDocument(ctRef)
                val ctPayload = hashMapOf<String, Any>(
                    "ownerId" to grant.ownerId.trim(),
                    "authorizedUids" to listOf(grant.ownerId.trim(), uid, grant.teacherUid.trim()).distinct(),
                    "className" to cls,
                    "section" to sec,
                    "teacherUserId" to grant.teacherUserId.trim().ifBlank { grant.teacherUid.trim() }.take(64),
                    "teacherAuthUid" to grant.teacherUid.trim().take(128),
                    "teacherName" to grant.teacherName.trim().take(120),
                    "teacherEmail" to cleanEmail.take(150),
                    "teacherMobile" to "",
                    "academicSession" to "2026-27",
                    "assignmentType" to "CLASS_TEACHER",
                    "active" to true,
                    "assignedByUid" to uid,
                    "assignedByName" to actorName.ifBlank { currentUserName() }.take(120),
                    "createdAt" to (ctSnap?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                FirestoreCacheConfigurator.awaitOfflineSafe(ctRef.set(ctPayload))
            }
        }

        // Write immutable audit trail entry for permission change
        appendAuditLog(
            ownerId = grant.ownerId,
            action = AuditLogAction.TEACHER_PERMISSION_GRANTED,
            actorUid = uid,
            actorName = actorName.ifBlank { currentUserName() },
            actorRole = actorRole,
            targetUid = grant.teacherUid,
            targetName = grant.teacherName,
            targetEmail = grant.teacherEmail,
            details = "Updated granular permissions (ClassTeacher=${grant.isClassTeacher} ${grant.classTeacherClass}-${grant.classTeacherSection}, classOverrides=${grant.classSpecificGrants.keys.joinToString(",")})"
        )
    }

    // =========================================================================
    // 1B. UPGRADED WING IN-CHARGE CUSTOM PERMISSION MANAGEMENT
    // =========================================================================

    /**
     * Assigns or updates granular Wing In-charge permissions for an existing user/teacher.
     * - Strictly verifies Super Admin / authorized Principal authority (blocks self-assignment).
     * - Preserves all existing teacher/class/student records without wiping data.
     * - Sanitizes module permissions according to [accessLevel] (Viewer Only / Report Only strip writes).
     * - Appends an immutable [com.example.data.model.WingPermissionChangeEntry] history snapshot.
     * - Immediately syncs `/users/{targetUid}`, `/staff_profiles/{targetUid}`, and `school_settings`.
     * - Writes an immutable audit log and notifies the Wing In-charge user in real time.
     */
    suspend fun saveWingInchargeAssignment(
        ownerId: String,
        targetUid: String,
        targetUserId: String,
        targetName: String,
        targetEmail: String,
        accessLevel: WingAccessLevel,
        accessStatus: WingAccessStatus,
        assignedWings: List<SchoolWing>,
        allowedClassSections: List<String>,
        modulePermissions: Map<WingModuleKey, WingModulePermissionSet>,
        reportScopes: Set<WingReportScope>,
        crossWingReportWings: List<SchoolWing>,
        crossWingReportModules: Set<WingModuleKey>,
        startDateIso: String,
        expiryDateIso: String,
        reason: String,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        val cleanTargetUid = targetUid.trim()
        require(WingPermissionEngine.canActorManageWingPermissions(actorRole, uid, cleanTargetUid)) {
            "केवल सुपर एडमिन या अधिकृत प्राचार्य ही विंग प्रभारी अनुमतियाँ दे या बदल सकते हैं (स्वयं को असाइन नहीं किया जा सकता)।"
        }
        require(cleanOwner.isNotBlank() && cleanTargetUid.isNotBlank()) {
            "अमान्य विद्यालय या उपयोगकर्ता आईडी।"
        }
        require(assignedWings.isNotEmpty() || accessStatus != WingAccessStatus.ACTIVE) {
            "कम से कम एक विंग (Wing) चुनें।"
        }

        val docId = sanitizeId("${cleanOwner}_${cleanTargetUid}")
        val docRef = grantsCol.document(docId)
        val existingSnap = FirestoreCacheConfigurator.safeGetDocument(docRef)
        val previousGrant = if (existingSnap?.exists() == true) {
            existingSnap.toObject(
                TeacherPermissionGrant::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
        } else null

        val nowMillis = System.currentTimeMillis()
        val cleanActor = actorName.ifBlank { currentUserName() }.take(100)
        val cleanEmail = targetEmail.trim().lowercase(Locale.ROOT).take(150)
        val cleanName = targetName.trim().ifBlank { previousGrant?.teacherName.orEmpty().ifBlank { "Staff" } }.take(120)

        val wingNames = assignedWings.map { it.name }.distinct()
        val normalizedClasses = allowedClassSections
            .mapNotNull { CentralizedPermissionService.parseKey(it) }
            .filter { key ->
                assignedWings.isEmpty() || assignedWings.any { w -> w.containsClass(key.normalizedClass) }
            }
            .map { "${it.normalizedClass.uppercase(Locale.ROOT)}_${it.normalizedSection.uppercase(Locale.ROOT)}" }
            .distinct()
            .take(50)

        val sanitizedModules = WingPermissionEngine.sanitizeModulePermissions(accessLevel, modulePermissions)
        val serializedModules: Map<String, Map<String, Boolean>> = sanitizedModules
            .mapKeys { (mod, _) -> mod.name }
            .mapValues { (_, permSet) -> permSet.toFirestoreMap() }

        val cleanScopes = reportScopes.map { it.name }.distinct()
        val cleanCrossWings = crossWingReportWings.map { it.name }.distinct()
        val cleanCrossModules = crossWingReportModules
            .filter { it.isReportModule }
            .map { it.name }
            .distinct()

        val cleanStartIso = startDateIso.trim().take(16)
        val cleanExpiryIso = expiryDateIso.trim().take(16)
        val startMillis = WingPermissionEngine.startOfDayMillisIst(cleanStartIso)
        val expiryMillis = WingPermissionEngine.endOfDayMillisIst(cleanExpiryIso)
        if (startMillis > 0L && expiryMillis > 0L) {
            require(expiryMillis >= startMillis) {
                "समाप्ति तिथि (Expiry Date), प्रारंभ तिथि (Start Date) से पहले नहीं हो सकती।"
            }
        }

        val effectiveEnabled = accessStatus != WingAccessStatus.REVOKED
        val candidateGrant = (previousGrant ?: TeacherPermissionGrant(
            ownerId = cleanOwner,
            teacherUid = cleanTargetUid,
            teacherUserId = targetUserId.trim().take(64),
            teacherName = cleanName,
            teacherEmail = cleanEmail
        )).copy(
            ownerId = cleanOwner,
            teacherUid = cleanTargetUid,
            teacherUserId = targetUserId.trim().ifBlank { previousGrant?.teacherUserId.orEmpty() }.take(64),
            teacherName = cleanName,
            teacherEmail = cleanEmail,
            wingAccessEnabled = effectiveEnabled,
            wingAccessStatus = accessStatus.name,
            wingAccessLevel = accessLevel.name,
            assignedWings = wingNames,
            wingAllowedClassSections = normalizedClasses,
            wingModulePermissions = serializedModules,
            wingReportScopes = cleanScopes,
            wingCrossWingReportWings = cleanCrossWings,
            wingCrossWingReportModules = cleanCrossModules,
            wingStartDateIso = cleanStartIso,
            wingExpiryDateIso = cleanExpiryIso,
            wingStartAtMillis = startMillis,
            wingExpiresAtMillis = expiryMillis
        )

        val changeEntry = WingPermissionEngine.buildChangeHistoryEntry(
            previousGrant = previousGrant,
            newGrant = candidateGrant,
            changedByUid = uid,
            changedByName = cleanActor,
            changedByRole = actorRole,
            reason = reason.ifBlank { "Wing In-charge custom permissions updated" },
            nowMillis = nowMillis
        )
        val updatedHistory: List<Map<String, Any>> = (
            listOf(changeEntry.toFirestoreMap()) +
                (previousGrant?.wingPermissionHistory.orEmpty())
            ).take(50)

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "teacherUid" to cleanTargetUid,
            "teacherUserId" to candidateGrant.teacherUserId,
            "teacherName" to cleanName,
            "teacherEmail" to cleanEmail,
            "wingAccessEnabled" to effectiveEnabled,
            "wingAccessStatus" to accessStatus.name,
            "wingAccessLevel" to accessLevel.name,
            "assignedWings" to wingNames,
            "wingAllowedClassSections" to normalizedClasses,
            "wingModulePermissions" to serializedModules,
            "wingReportScopes" to cleanScopes,
            "wingCrossWingReportWings" to cleanCrossWings,
            "wingCrossWingReportModules" to cleanCrossModules,
            "wingStartDateIso" to cleanStartIso,
            "wingExpiryDateIso" to cleanExpiryIso,
            "wingStartAtMillis" to startMillis,
            "wingExpiresAtMillis" to expiryMillis,
            "wingPermissionHistory" to updatedHistory,
            "updatedByUid" to uid,
            "updatedByName" to cleanActor,
            "updatedAtMillis" to nowMillis,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        if (existingSnap?.exists() != true) {
            payload["isClassTeacher"] = false
            payload["classTeacherClass"] = ""
            payload["classTeacherSection"] = ""
            payload["additionalClassTeacherSections"] = emptyList<String>()
            payload["subjectAssignedClasses"] = emptyList<String>()
            payload["globalViewStudents"] = false
            payload["globalViewAttendance"] = false
            payload["globalMarkAttendance"] = false
            payload["globalEditAttendanceBeforeLock"] = false
            payload["globalEditStudentProfile"] = false
            payload["globalUpdateStudentMobile"] = false
            payload["globalUpdateStudentAddress"] = false
            payload["globalUpdateStudentInfo"] = false
            payload["globalViewReports"] = false
            payload["globalExportReports"] = false
            payload["globalManageAssignedClasses"] = false
            payload["classSpecificGrants"] = emptyMap<String, Any>()
            payload["createdAt"] = FieldValue.serverTimestamp()
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
        } else {
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(payload))
        }
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_TEACHER_GRANTS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)

        val resolvedWing = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = candidateGrant,
            nowMillis = nowMillis
        )
        val targetRole = if (accessStatus == WingAccessStatus.REVOKED) {
            StaffRole.TEACHER
        } else {
            StaffRole.WING_INCHARGE
        }

        // Sync role & strictly authorized class-sections onto /users/{targetUid} & /staff_profiles/{targetUid}
        runCatching {
            authRoleService.assignUserRoleAndAssignments(
                ownerId = cleanOwner,
                targetUid = cleanTargetUid,
                targetEmail = cleanEmail,
                targetDisplayName = cleanName,
                spec = RoleAssignmentSpec(
                    role = targetRole,
                    accountStatus = AccountStatus.APPROVED,
                    isClassTeacher = previousGrant?.isClassTeacher ?: false,
                    classTeacherClass = previousGrant?.classTeacherClass.orEmpty(),
                    classTeacherSection = previousGrant?.classTeacherSection.orEmpty(),
                    assignedClassSections = if (accessStatus == WingAccessStatus.ACTIVE) normalizedClasses else emptyList(),
                    canMarkClassAttendance = resolvedWing.canMarkOrSubmitAttendance,
                    canMarkBusAttendance = false
                )
            )
        }

        // Sync role onto school_settings/{ownerId} so real-time role lookup reflects immediately
        runCatching {
            val settingsRef = db.collection("school_settings").document(cleanOwner)
            val settingsSnap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
            if (settingsSnap?.exists() == true) {
                val adminRoles = setOf("SUPER_ADMIN", "ADMIN", "PRINCIPAL", "VICE_PRINCIPAL")
                val settingsUpdate = mutableMapOf<String, Any>(
                    "authorizedUids" to FieldValue.arrayUnion(cleanTargetUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                @Suppress("UNCHECKED_CAST")
                val roleByUid = ((settingsSnap.get("roleByUid") as? Map<String, Any?>) ?: emptyMap())
                    .mapNotNull { (k, v) -> (v as? String)?.let { k to it } }
                    .toMap()
                    .toMutableMap()
                if (roleByUid[cleanTargetUid] !in adminRoles) {
                    roleByUid[cleanTargetUid] = targetRole.name
                    settingsUpdate["roleByUid"] = roleByUid
                }
                if (cleanEmail.isNotBlank() && cleanEmail.contains("@")) {
                    settingsUpdate["authorizedEmails"] = FieldValue.arrayUnion(cleanEmail)
                    @Suppress("UNCHECKED_CAST")
                    val roleByEmail = ((settingsSnap.get("roleByEmail") as? Map<String, Any?>) ?: emptyMap())
                        .mapNotNull { (k, v) -> (v as? String)?.let { k to it } }
                        .toMap()
                        .toMutableMap()
                    if (roleByEmail[cleanEmail] !in adminRoles) {
                        roleByEmail[cleanEmail] = targetRole.name
                        settingsUpdate["roleByEmail"] = roleByEmail
                    }
                }
                FirestoreCacheConfigurator.awaitOfflineSafe(settingsRef.update(settingsUpdate))
            }
        }

        // Immutable audit trail entry
        appendAuditLog(
            ownerId = cleanOwner,
            action = AuditLogAction.WING_PERMISSION_UPDATED,
            actorUid = uid,
            actorName = cleanActor,
            actorRole = actorRole,
            targetUid = cleanTargetUid,
            targetName = cleanName,
            targetEmail = cleanEmail,
            details = "${changeEntry.previousPermissionsSummary.take(200)} -> ${changeEntry.newPermissionsSummary.take(250)} | Reason: ${changeEntry.reason}".take(600)
        )

        // Real-time user notification
        runCatching {
            val notifId = sanitizeId("wing_perm_${nowMillis}_${cleanTargetUid.take(8)}")
            val notifPayload = hashMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "type" to AppNotificationType.WING_PERMISSION_UPDATED.name,
                "targetAudience" to "USER",
                "targetUid" to cleanTargetUid,
                "title" to "विंग प्रभारी अनुमतियाँ अपडेट हुईं (Wing In-Charge Permissions Updated)".take(160),
                "message" to "स्थिति: ${accessStatus.hindiLabel} | स्तर: ${accessLevel.hindiLabel} | विंग: ${assignedWings.joinToString(", ") { it.englishLabel }} | कक्षाएँ: ${normalizedClasses.joinToString(", ").ifBlank { "कोई नहीं" }}। कारण: ${changeEntry.reason}".take(1200),
                "applicantUid" to cleanTargetUid,
                "applicantName" to cleanName,
                "applicantEmail" to cleanEmail,
                "applicantMobile" to "",
                "applicantDesignation" to targetRole.hindiLabel,
                "applicantSubject" to "",
                "registrationStatus" to accessStatus.name,
                "actorUid" to uid,
                "actorName" to cleanActor,
                "readByUids" to emptyList<String>(),
                "isRead" to false,
                "createdAtMillis" to nowMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(notificationsCol.document(notifId).set(notifPayload))
        }
    }

    /**
     * Quick status/level update (Suspend, Revoke, Reactivate, or Switch Viewer Only <-> Limited Access)
     * that preserves existing selections while updating history, role sync, and audit trail immediately.
     */
    suspend fun updateWingInchargeStatus(
        existingGrant: TeacherPermissionGrant,
        newStatus: WingAccessStatus,
        newLevel: WingAccessLevel = existingGrant.wingLevelEnum,
        reason: String,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val currentModules = WingModuleKey.entries.associateWith { existingGrant.modulePermissionSet(it) }
        val currentCrossModules = existingGrant.wingCrossWingReportModules
            .mapNotNull { WingModuleKey.safeValueOf(it) }
            .toSet()
        return saveWingInchargeAssignment(
            ownerId = existingGrant.ownerId,
            targetUid = existingGrant.teacherUid,
            targetUserId = existingGrant.teacherUserId,
            targetName = existingGrant.teacherName,
            targetEmail = existingGrant.teacherEmail,
            accessLevel = newLevel,
            accessStatus = newStatus,
            assignedWings = existingGrant.assignedWingEnums,
            allowedClassSections = existingGrant.wingAllowedClassSections,
            modulePermissions = currentModules,
            reportScopes = existingGrant.reportScopeEnums,
            crossWingReportWings = existingGrant.crossWingReportWingEnums,
            crossWingReportModules = currentCrossModules,
            startDateIso = existingGrant.wingStartDateIso,
            expiryDateIso = existingGrant.wingExpiryDateIso,
            reason = reason,
            actorName = actorName,
            actorRole = actorRole
        )
    }

    // =========================================================================
    // 2. CLASS ATTENDANCE SUBMISSION, LOCKING & PRINCIPAL/ADMIN EDIT WITH AUDIT
    // =========================================================================

    suspend fun submitAndLockClassAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, String>,
        markedByRole: StaffRole,
        markedByName: String,
        lockImmediately: Boolean
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        val recordId = FirestoreAttendanceRepository.buildRecordId(cleanOwner, dateIso, className, section)
        val docRef = classAttendanceCol.document(recordId)
        val existingSnap = FirestoreCacheConfigurator.safeGetDocument(docRef)
        val previousEntries: Map<String, String> = if (existingSnap?.exists() == true) {
            @Suppress("UNCHECKED_CAST")
            (existingSnap.get("entries") as? Map<*, *>)?.entries
                ?.mapNotNull { (k, v) ->
                    val ks = k as? String
                    val vs = v as? String
                    if (ks != null && vs != null) ks to vs else null
                }?.toMap().orEmpty()
        } else emptyMap()

        if (existingSnap?.exists() == true) {
            val existingLock = AttendanceLockStatus.safeValueOf(existingSnap.getString("lockStatus"))
            if (existingLock.isLockedForNonAdmin && !markedByRole.isAdminOrPrincipal) {
                throw SecurityException(
                    "यह उपस्थिति रिकॉर्ड लॉक हो चुका है। लॉक होने के बाद केवल प्राचार्य या एडमिन ही संशोधन कर सकते हैं।"
                )
            }
        }

        val sanitized = FirestoreAttendanceRepository.sanitizeEntries(entries)
        val counts = FirestoreAttendanceRepository.summarizeCounts(sanitized)
        val safeAuthorized = (authorizedUids + cleanOwner + uid).map { it.trim() }.filter { it.isNotBlank() }.distinct().take(50)
        val safeRole = FirestoreAttendanceRepository.normalizeMarkerRole(markedByRole)
        val marker = markedByName.trim().ifBlank { currentUserName() }.take(100)
        val nowMillis = System.currentTimeMillis()
        val isAutoApproved = com.example.util.AttendanceApprovalEngine.shouldAutoApprove(
            role = markedByRole,
            rawRole = markedByRole.name,
            canApproveAttendance = markedByRole.isAdminOrPrincipal,
            actorUid = uid,
            ownerId = cleanOwner,
            actorEmail = auth.currentUser?.email.orEmpty()
        )
        val effectiveLockNow = lockImmediately || isAutoApproved
        val targetLock = if (effectiveLockNow) AttendanceLockStatus.LOCKED else AttendanceLockStatus.DRAFT
        val targetApprovalStatus = if (isAutoApproved) {
            com.example.util.AttendanceApprovalStatus.APPROVED.name
        } else {
            com.example.util.AttendanceApprovalStatus.PENDING_APPROVAL.name
        }

        if (existingSnap?.exists() == true) {
            val updateMap = mutableMapOf<String, Any>(
                "totalStudents" to counts.totalStudents,
                "presentCount" to counts.presentCount,
                "absentCount" to counts.absentCount,
                "leaveCount" to counts.leaveCount,
                "entries" to sanitized,
                "markedByUid" to uid,
                "markedByName" to marker,
                "markedByRole" to safeRole.name,
                "markedBy" to uid,
                "role" to safeRole.toAttendanceSourceRole(),
                "lockStatus" to targetLock.name,
                "approvalStatus" to targetApprovalStatus,
                "autoApproved" to isAutoApproved,
                "syncStatus" to com.example.util.AttendanceSyncStatus.SYNCED.name,
                "submittedAtMillis" to nowMillis,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isAutoApproved) {
                updateMap["approvedByUid"] = uid
                updateMap["approvedByName"] = marker
                updateMap["approvedByRole"] = safeRole.name
                updateMap["approvedAtMillis"] = nowMillis
                updateMap["approvalRemark"] = "Auto-approved on Admin / Super Admin submission"
            }
            if (effectiveLockNow) {
                updateMap["lockedByUid"] = uid
                updateMap["lockedByName"] = marker
                updateMap["lockedAtMillis"] = nowMillis
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(updateMap))
        } else {
            val createMap = mutableMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "authorizedUids" to safeAuthorized,
                "dateIso" to dateIso.trim(),
                "className" to className.trim().take(20),
                "section" to section.trim().take(10),
                "totalStudents" to counts.totalStudents,
                "presentCount" to counts.presentCount,
                "absentCount" to counts.absentCount,
                "leaveCount" to counts.leaveCount,
                "entries" to sanitized,
                "markedByUid" to uid,
                "markedByName" to marker,
                "markedByRole" to safeRole.name,
                "markedBy" to uid,
                "role" to safeRole.toAttendanceSourceRole(),
                "lockStatus" to targetLock.name,
                "approvalStatus" to targetApprovalStatus,
                "autoApproved" to isAutoApproved,
                "approvedByUid" to if (isAutoApproved) uid else "",
                "approvedByName" to if (isAutoApproved) marker else "",
                "approvedByRole" to if (isAutoApproved) safeRole.name else "",
                "approvedAtMillis" to if (isAutoApproved) nowMillis else 0L,
                "approvalRemark" to if (isAutoApproved) "Auto-approved on Admin / Super Admin submission" else "",
                "syncStatus" to com.example.util.AttendanceSyncStatus.SYNCED.name,
                "submittedAtMillis" to nowMillis,
                "lockedByUid" to if (effectiveLockNow) uid else "",
                "lockedByName" to if (effectiveLockNow) marker else "",
                "lockedAtMillis" to if (effectiveLockNow) nowMillis else 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(createMap))
        }

        FirestoreAttendanceRepository.syncStudentAttendanceMirrorsAndAbsenceAlerts(
            db = db,
            ownerId = cleanOwner,
            dateIso = dateIso.trim(),
            className = className.trim(),
            section = section.trim(),
            previousEntries = previousEntries,
            newEntries = sanitized,
            markedByUid = uid,
            markedByName = marker,
            markedByRole = safeRole,
            nowMillis = nowMillis
        )

        if (lockImmediately) {
            appendAuditLog(
                ownerId = cleanOwner,
                action = AuditLogAction.ATTENDANCE_LOCKED,
                actorUid = uid,
                actorName = marker,
                actorRole = markedByRole,
                targetUid = recordId,
                targetName = "Class $className-$section ($dateIso)",
                details = "Class attendance locked: P=${counts.presentCount}, A=${counts.absentCount}, L=${counts.leaveCount}"
            )
        }

        // Notify BOTH Admin/Principal and the assigned Class Teacher with exact Date & Time
        val classAlert = AttendanceNotificationFormatter.buildClassAttendanceAlert(
            dateIso = dateIso.trim(),
            className = className.trim(),
            section = section.trim(),
            markedByName = marker,
            markedByRole = markedByRole,
            totalStudents = counts.totalStudents,
            presentCount = counts.presentCount,
            absentCount = counts.absentCount,
            leaveCount = counts.leaveCount,
            isLocked = lockImmediately,
            nowMillis = nowMillis
        )
        AttendanceNotificationDispatcher.dispatchToAdminAndClassTeachers(
            db = db,
            ownerId = cleanOwner,
            actorUid = uid,
            actorName = marker,
            alert = classAlert,
            statusTag = targetLock.name,
            idPrefix = "cls_${className}_${section}_$dateIso",
            affectedClasses = setOf(className.trim() to section.trim()),
            broadcastToApprovedStaff = false,
            nowMillis = nowMillis
        )
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_ATTENDANCE_RECORDS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)
    }

    suspend fun adminModifyLockedClassAttendance(
        existingRecord: AttendanceRecord,
        newEntries: Map<String, String>,
        reason: String,
        adminName: String,
        adminRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(adminRole.isAdminOrPrincipal) {
            "लॉक्ड उपस्थिति में संशोधन केवल प्राचार्य या एडमिन द्वारा ही किया जा सकता है।"
        }
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) {
            "संशोधन का कारण (कम से कम 3 अक्षर) दर्ज करना अनिवार्य है।"
        }

        val sanitized = FirestoreAttendanceRepository.sanitizeEntries(newEntries)
        val counts = FirestoreAttendanceRepository.summarizeCounts(sanitized)
        val modifierName = adminName.trim().ifBlank { currentUserName() }.take(100)
        val nowMillis = System.currentTimeMillis()
        val recordId = existingRecord.id.ifBlank {
            FirestoreAttendanceRepository.buildRecordId(
                existingRecord.ownerId,
                existingRecord.dateIso,
                existingRecord.className,
                existingRecord.section
            )
        }

        FirestoreCacheConfigurator.awaitOfflineSafe(
            classAttendanceCol.document(recordId).update(
                mapOf(
                    "totalStudents" to counts.totalStudents,
                    "presentCount" to counts.presentCount,
                    "absentCount" to counts.absentCount,
                    "leaveCount" to counts.leaveCount,
                    "entries" to sanitized,
                    "lockStatus" to AttendanceLockStatus.ADMIN_EDITED.name,
                    "lastEditedByUid" to uid,
                    "lastEditedByName" to modifierName,
                    "lastEditReason" to cleanReason.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        FirestoreAttendanceRepository.syncStudentAttendanceMirrorsAndAbsenceAlerts(
            db = db,
            ownerId = existingRecord.ownerId,
            dateIso = existingRecord.dateIso,
            className = existingRecord.className,
            section = existingRecord.section,
            previousEntries = existingRecord.entries,
            newEntries = sanitized,
            markedByUid = uid,
            markedByName = modifierName,
            markedByRole = adminRole,
            nowMillis = nowMillis
        )

        val prevSummary = "P:${existingRecord.presentCount} A:${existingRecord.absentCount} L:${existingRecord.leaveCount}"
        val newSummary = "P:${counts.presentCount} A:${counts.absentCount} L:${counts.leaveCount}"
        writeModificationAudit(
            ownerId = existingRecord.ownerId,
            attendanceType = "CLASS",
            recordId = recordId,
            dateIso = existingRecord.dateIso,
            className = existingRecord.className,
            section = existingRecord.section,
            busNumber = "",
            routeNo = "",
            attendanceEvent = "CLASS_DAILY",
            previousSummary = prevSummary,
            newSummary = newSummary,
            previousEntries = existingRecord.entries,
            newEntries = sanitized,
            modifiedByUid = uid,
            modifiedByName = modifierName,
            modifiedByRole = adminRole,
            reason = cleanReason,
            modifiedAtMillis = nowMillis
        )
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_ATTENDANCE_RECORDS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_MODIFICATION_LOGS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)
    }

    // =========================================================================
    // 3. TWO-EVENT BUS ATTENDANCE (ARRIVAL & DEPARTURE) + LOCK + NOTIFICATIONS + DELIVERY LOGS
    // =========================================================================

    suspend fun submitAndLockBusAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        route: BusRoute,
        tripType: BusTripType,
        entries: Map<String, String>,
        entryTimestamps: Map<String, String>,
        entryRemarks: Map<String, String>,
        routeStudents: List<Student>,
        markedByRole: StaffRole,
        markedByName: String,
        lockImmediately: Boolean,
        gpsLat: Double = 0.0,
        gpsLng: Double = 0.0,
        templateConfig: NotificationTemplateConfig = NotificationTemplateConfig(ownerId = ownerId)
    ): Result<BusAttendanceSubmitSummary> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        require(dateIso.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "अमान्य दिनांक प्रारूप।" }
        require(route.routeNo.isNotBlank() && route.busNumber.isNotBlank()) { "बस रूट विवरण आवश्यक हैं।" }

        val safeRouteId = route.id.ifBlank { sanitizeId(route.routeNo) }
        // Arrival (MORNING_PICKUP) and Departure (AFTERNOON_DROP) ALWAYS use separate document IDs!
        val recordId = sanitizeId("${cleanOwner}_${dateIso}_${safeRouteId}_${tripType.name}")
        val docRef = transportAttendanceCol.document(recordId)
        val existingSnap = FirestoreCacheConfigurator.safeGetDocument(docRef)

        if (existingSnap?.exists() == true) {
            val existingLock = AttendanceLockStatus.safeValueOf(existingSnap.getString("lockStatus"))
            if (existingLock.isLockedForNonAdmin && !markedByRole.isAdminOrPrincipal) {
                throw SecurityException(
                    "यह बस उपस्थिति रिकॉर्ड लॉक हो चुका है। लॉक होने के बाद चालक/कंडक्टर/शिक्षक इसमें बदलाव नहीं कर सकते।"
                )
            }
        }

        val total = entries.size.toLong()
        val boarded = entries.values.count {
            it == BusBoardingStatus.BOARDED.name || it == BusBoardingStatus.LATE.name
        }.toLong()
        val arrivedDropped = entries.values.count { it == BusBoardingStatus.ARRIVED_DROPPED.name }.toLong()
        val absent = entries.values.count { it == BusBoardingStatus.ABSENT.name }.toLong()
        val parentPickup = entries.values.count { it == BusBoardingStatus.PARENT_PICKUP.name }
        val safeAuthorized = (authorizedUids + route.authorizedUids + cleanOwner + uid)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(50)
        val marker = markedByName.trim().ifBlank { currentUserName() }.take(100)
        val nowMillis = System.currentTimeMillis()
        val targetLock = if (lockImmediately) AttendanceLockStatus.LOCKED else AttendanceLockStatus.DRAFT
        val eventCode = tripType.eventCode

        // Duplicate & unauthorized overwrite prevention across bus routes / staff:
        // Check per-student bus attendance records for this date & trip event before writing.
        val studentBusCol = db.collection("student_bus_attendance_records")
        val studentByIdForBus = routeStudents.associateBy { it.id }
        val conflictMessages = mutableListOf<String>()
        val filteredEntries = linkedMapOf<String, String>()
        entries.forEach { (studentId, rawStatus) ->
            val stuBusDocId = com.example.util.BusCrossRouteAndDuplicateEngine.buildStudentBusDocId(
                ownerId = cleanOwner,
                studentId = studentId,
                dateIso = dateIso,
                eventCode = eventCode
            )
            val existingStuBus = runCatching {
                val snap = FirestoreCacheConfigurator.safeGetDocument(studentBusCol.document(stuBusDocId))
                if (snap?.exists() == true) snap.toObject(com.example.data.model.StudentBusAttendanceRecord::class.java) else null
            }.getOrNull()
            if (existingStuBus != null &&
                !markedByRole.isAdminOrPrincipal &&
                (existingStuBus.busRouteId != safeRouteId || existingStuBus.markedByUid != uid)
            ) {
                val dup = com.example.util.BusCrossRouteAndDuplicateEngine.checkExistingBusAttendanceConflict(
                    existingRecord = existingStuBus,
                    targetRouteId = safeRouteId,
                    targetRouteNo = route.routeNo,
                    actorRole = markedByRole
                )
                conflictMessages.add("${studentByIdForBus[studentId]?.name ?: studentId}: ${dup.provenanceSummary}")
            } else {
                filteredEntries[studentId] = rawStatus
            }
        }
        if (conflictMessages.isNotEmpty() && filteredEntries.isEmpty()) {
            throw SecurityException(conflictMessages.joinToString("\n"))
        }

        if (existingSnap?.exists() == true) {
            val updatePayload = mutableMapOf<String, Any>(
                "routeNo" to route.routeNo.trim().take(40),
                "busNumber" to route.busNumber.trim().take(40),
                "attendanceEvent" to eventCode,
                "totalStudents" to total,
                "boardedCount" to boarded,
                "arrivedDroppedCount" to arrivedDropped,
                "absentCount" to absent,
                "entries" to entries,
                "entryTimestamps" to entryTimestamps,
                "entryRemarks" to entryRemarks,
                "markedByUid" to uid,
                "markedByName" to marker,
                "markedByRole" to markedByRole.name,
                "markedBy" to uid,
                "role" to StaffRole.ATTENDANCE_SOURCE_BUS_STAFF,
                "lockStatus" to targetLock.name,
                "gpsLat" to gpsLat,
                "gpsLng" to gpsLng,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (lockImmediately) {
                updatePayload["lockedByUid"] = uid
                updatePayload["lockedByName"] = marker
                updatePayload["lockedAtMillis"] = nowMillis
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(updatePayload))
        } else {
            val createPayload = hashMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "authorizedUids" to safeAuthorized,
                "dateIso" to dateIso,
                "routeId" to safeRouteId,
                "routeNo" to route.routeNo.trim().take(40),
                "busNumber" to route.busNumber.trim().take(40),
                "tripType" to tripType.name,
                "attendanceEvent" to eventCode,
                "totalStudents" to total,
                "boardedCount" to boarded,
                "arrivedDroppedCount" to arrivedDropped,
                "absentCount" to absent,
                "entries" to entries,
                "entryTimestamps" to entryTimestamps,
                "entryRemarks" to entryRemarks,
                "markedByUid" to uid,
                "markedByName" to marker,
                "markedByRole" to markedByRole.name,
                "markedBy" to uid,
                "role" to StaffRole.ATTENDANCE_SOURCE_BUS_STAFF,
                "lockStatus" to targetLock.name,
                "lockedByUid" to if (lockImmediately) uid else "",
                "lockedByName" to if (lockImmediately) marker else "",
                "lockedAtMillis" to if (lockImmediately) nowMillis else 0L,
                "gpsLat" to gpsLat,
                "gpsLng" to gpsLng,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(createPayload))
        }

        // Mirror per-student bus attendance records (for Parent/Student privacy & cross-route duplicate detection)
        filteredEntries.entries.chunked(120).forEach { chunk ->
            val mirrorBatch = db.batch()
            chunk.forEach { (studentId, rawStatus) ->
                val stu = studentByIdForBus[studentId]
                val stuBusDocId = com.example.util.BusCrossRouteAndDuplicateEngine.buildStudentBusDocId(
                    ownerId = cleanOwner,
                    studentId = studentId,
                    dateIso = dateIso,
                    eventCode = eventCode
                )
                val timeLabel = entryTimestamps[studentId].orEmpty().ifBlank {
                    com.example.util.IstDateTimeHelper.formatTime12HrIst(nowMillis)
                }
                mirrorBatch.set(
                    studentBusCol.document(stuBusDocId),
                    mapOf(
                        "ownerId" to cleanOwner,
                        "studentId" to studentId,
                        "studentName" to (stu?.name ?: "").take(120),
                        "className" to (stu?.className ?: "").take(20),
                        "section" to (stu?.section ?: "").take(10),
                        "dateIso" to dateIso,
                        "tripType" to tripType.name,
                        "eventCode" to eventCode,
                        "status" to rawStatus,
                        "busRouteId" to safeRouteId,
                        "busRouteNo" to route.routeNo.trim().take(40),
                        "busNumber" to route.busNumber.trim().take(40),
                        "markedByUid" to uid,
                        "markedByName" to marker,
                        "markedByRole" to markedByRole.name,
                        "markedAtMillis" to nowMillis,
                        "markedTimeLabel" to timeLabel.take(30),
                        "reason" to entryRemarks[studentId].orEmpty().take(300),
                        "crossRoute" to false,
                        "crossRouteRequestId" to "",
                        "correctedByUid" to if (markedByRole.isAdminOrPrincipal && existingSnap?.exists() == true) uid else "",
                        "correctedByName" to if (markedByRole.isAdminOrPrincipal && existingSnap?.exists() == true) marker else "",
                        "correctionReason" to "",
                        "timezone" to com.example.data.model.SCHOOL_TIMEZONE_ID,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                )
            }
            runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(mirrorBatch.commit()) }
        }

        // 1) Always notify BOTH Admin/Principal AND affected Class Teacher(s) with exact Arrival/Departure Date & Time
        val affectedClasses = routeStudents
            .filter { it.id in entries && it.className.isNotBlank() }
            .map { it.className.trim() to it.section.trim() }
            .toSet()
        val affectedClassesSummary = affectedClasses
            .map { (c, s) -> if (s.isNotBlank()) "$c-$s" else c }
            .sorted()
            .joinToString(", ")

        val busAlert = AttendanceNotificationFormatter.buildBusAttendanceAlert(
            dateIso = dateIso,
            tripType = tripType,
            routeNo = route.routeNo,
            busNumber = route.busNumber,
            markedByName = marker,
            markedByRole = markedByRole,
            totalStudents = total,
            pickedUpOrDroppedCount = boarded + arrivedDropped,
            absentCount = absent,
            parentPickupCount = parentPickup,
            nowMillis = nowMillis,
            affectedClassesSummary = affectedClassesSummary
        )
        AttendanceNotificationDispatcher.dispatchToAdminAndClassTeachers(
            db = db,
            ownerId = cleanOwner,
            actorUid = uid,
            actorName = marker,
            alert = busAlert,
            statusTag = targetLock.name,
            idPrefix = "bus_${eventCode}_${safeRouteId}_$dateIso",
            affectedClasses = affectedClasses,
            broadcastToApprovedStaff = true,
            nowMillis = nowMillis
        )

        var loggedNotifications = 0
        if (lockImmediately) {
            // 2) Queue idempotent parent SMS / WhatsApp delivery logs (NEVER falsely mark as SENT if gateway unconfigured!)
            val studentById = routeStudents.associateBy { it.id }
            val channelsToLog = buildList {
                if (templateConfig.autoQueueSmsOnBusLock) add(NotificationDeliveryChannel.SMS)
                if (templateConfig.autoQueueWhatsAppOnBusLock) add(NotificationDeliveryChannel.WHATSAPP)
            }
            val existingIdemKeys: Set<String> = if (markedByRole.isAdminOrPrincipal) {
                runCatching {
                    FirestoreCacheConfigurator.safeGetQuery(
                        deliveryLogsCol
                            .whereEqualTo("ownerId", cleanOwner)
                            .orderBy("submittedAtMillis", Query.Direction.DESCENDING)
                            .limit(200)
                    )?.documents
                        ?.filter { it.getString("dateIso") == dateIso }
                        ?.map { it.id }
                        ?.toSet()
                        .orEmpty()
                }.getOrDefault(emptySet())
            } else {
                emptySet()
            }
            val adminLogOps = mutableListOf<FirestoreCacheConfigurator.BatchWriteOp>()
            entries.forEach { (studentId, rawStatus) ->
                val student = studentById[studentId] ?: return@forEach
                val boardingStatus = BusBoardingStatus.safeValueOf(rawStatus)
                if (boardingStatus == BusBoardingStatus.NOT_ASSIGNED_TO_BUS) return@forEach
                val timeLabel = entryTimestamps[studentId].orEmpty().ifBlank { "Now" }
                val renderedMsg = AdvancedAttendanceAndPermissionHelper.renderParentAttendanceMessage(
                    config = templateConfig,
                    student = student,
                    dateIso = dateIso,
                    timeLabel = timeLabel,
                    busNumber = route.busNumber,
                    routeNo = route.routeNo,
                    eventCode = eventCode,
                    status = boardingStatus,
                    schoolName = SCHOOL_FULL_NAME_EN
                )

                channelsToLog.forEach { channel ->
                    val idemKey = AdvancedAttendanceAndPermissionHelper.buildNotificationIdempotencyKey(
                        ownerId = cleanOwner,
                        dateIso = dateIso,
                        eventCode = eventCode,
                        routeNo = route.routeNo,
                        studentId = studentId,
                        channel = channel
                    )
                    if (idemKey !in existingIdemKeys) {
                        val logDocRef = deliveryLogsCol.document(idemKey)
                        val isMobileMissing = student.mobileNumber.trim().length < 10
                        val gatewayMode = if (channel == NotificationDeliveryChannel.SMS) {
                            templateConfig.resolvedSmsMode
                        } else {
                            templateConfig.resolvedWhatsAppMode
                        }
                        val providerName = if (channel == NotificationDeliveryChannel.SMS) {
                            templateConfig.smsProviderName
                        } else {
                            templateConfig.whatsappProviderName
                        }
                        // Honest delivery status: NEVER falsely report SENT when external gateway is not configured!
                        val initialStatus = when {
                            isMobileMissing -> NotificationDeliveryStatus.FAILED
                            gatewayMode == NotificationGatewayMode.NOT_CONFIGURED -> NotificationDeliveryStatus.PENDING
                            else -> NotificationDeliveryStatus.PENDING
                        }
                        val errDetails = when {
                            isMobileMissing -> "Parent mobile number missing or invalid"
                            gatewayMode == NotificationGatewayMode.NOT_CONFIGURED ->
                                "${channel.label} gateway not configured — queued as PENDING for Admin dispatch/retry"
                            else -> "Awaiting gateway webhook confirmation / Admin dispatch"
                        }

                        val logPayload = hashMapOf<String, Any>(
                            "idempotencyKey" to idemKey,
                            "ownerId" to cleanOwner,
                            "studentId" to studentId,
                            "studentName" to student.name.take(120),
                            "className" to student.className.take(20),
                            "section" to student.section.take(10),
                            "parentMobile" to student.mobileNumber.trim().take(24),
                            "channel" to channel.name,
                            "attendanceEvent" to eventCode,
                            "attendanceStatus" to boardingStatus.name,
                            "busNumber" to route.busNumber.take(40),
                            "routeNo" to route.routeNo.take(40),
                            "dateIso" to dateIso,
                            "messageContent" to renderedMsg.take(1000),
                            "provider" to providerName.take(80),
                            "deliveryStatus" to initialStatus.name,
                            "providerMessageId" to "",
                            "errorDetails" to errDetails.take(250),
                            "attemptCount" to 1L,
                            "triggeredByUid" to uid,
                            "triggeredByName" to marker.take(100),
                            "submittedAtMillis" to nowMillis,
                            "updatedAtMillis" to nowMillis,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (markedByRole.isAdminOrPrincipal) {
                            adminLogOps.add(FirestoreCacheConfigurator.BatchWriteOp.Set(logDocRef, logPayload))
                        } else {
                            // Non-admin transport crew cannot read notification_delivery_logs per rules; write idempotently per-doc
                            val created = runCatching {
                                FirestoreCacheConfigurator.awaitOfflineSafe(logDocRef.set(logPayload))
                            }.isSuccess
                            if (created) loggedNotifications++
                        }
                    }
                }
            }
            if (adminLogOps.isNotEmpty()) {
                runCatching {
                    loggedNotifications += FirestoreCacheConfigurator.commitBatchedWrites(db, adminLogOps)
                }
            }

            appendAuditLog(
                ownerId = cleanOwner,
                action = AuditLogAction.ATTENDANCE_LOCKED,
                actorUid = uid,
                actorName = marker,
                actorRole = markedByRole,
                targetUid = recordId,
                targetName = "${route.busNumber} (${route.routeNo}) $eventCode",
                details = "Bus $eventCode attendance locked on $dateIso: Total=$total, Boarded=${boarded + arrivedDropped}, Absent=$absent, ParentLogs=$loggedNotifications"
            )
        }

        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_TRANSPORT_ATTENDANCE)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_DELIVERY_LOGS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_APP_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)

        BusAttendanceSubmitSummary(
            recordId = recordId,
            eventCode = eventCode,
            locked = lockImmediately,
            totalStudents = total.toInt(),
            boardedCount = (boarded + arrivedDropped).toInt(),
            absentCount = absent.toInt(),
            parentPickupCount = parentPickup,
            queuedParentLogsCount = loggedNotifications
        )
    }

    suspend fun adminModifyLockedBusAttendance(
        existingRecord: TransportAttendanceRecord,
        newEntries: Map<String, String>,
        newRemarks: Map<String, String>,
        reason: String,
        adminName: String,
        adminRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(adminRole.isAdminOrPrincipal) {
            "लॉक्ड बस उपस्थिति केवल प्राचार्य या एडमिन ही संशोधित कर सकते हैं।"
        }
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) { "संशोधन का कारण दर्ज करना अनिवार्य है।" }

        val total = newEntries.size.toLong()
        val boarded = newEntries.values.count {
            it == BusBoardingStatus.BOARDED.name || it == BusBoardingStatus.LATE.name
        }.toLong()
        val arrivedDropped = newEntries.values.count { it == BusBoardingStatus.ARRIVED_DROPPED.name }.toLong()
        val absent = newEntries.values.count { it == BusBoardingStatus.ABSENT.name }.toLong()
        val modifierName = adminName.trim().ifBlank { currentUserName() }.take(100)
        val nowMillis = System.currentTimeMillis()
        val recordId = existingRecord.id

        FirestoreCacheConfigurator.awaitOfflineSafe(
            transportAttendanceCol.document(recordId).update(
                mapOf(
                    "totalStudents" to total,
                    "boardedCount" to boarded,
                    "arrivedDroppedCount" to arrivedDropped,
                    "absentCount" to absent,
                    "entries" to newEntries,
                    "entryRemarks" to newRemarks,
                    "lockStatus" to AttendanceLockStatus.ADMIN_EDITED.name,
                    "lastEditedByUid" to uid,
                    "lastEditedByName" to modifierName,
                    "lastEditReason" to cleanReason.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        // Sync Principal/Admin correction to per-student bus attendance mirrors with audit metadata
        val studentBusCol = db.collection("student_bus_attendance_records")
        val mirrorOps = newEntries.entries.map { (studentId, rawStatus) ->
            val stuBusDocId = com.example.util.BusCrossRouteAndDuplicateEngine.buildStudentBusDocId(
                ownerId = existingRecord.ownerId,
                studentId = studentId,
                dateIso = existingRecord.dateIso,
                eventCode = existingRecord.resolvedEventCode
            )
            FirestoreCacheConfigurator.BatchWriteOp.Set(
                ref = studentBusCol.document(stuBusDocId),
                data = mapOf(
                    "ownerId" to existingRecord.ownerId,
                    "studentId" to studentId,
                    "dateIso" to existingRecord.dateIso,
                    "tripType" to existingRecord.tripType,
                    "eventCode" to existingRecord.resolvedEventCode,
                    "status" to rawStatus,
                    "busRouteId" to existingRecord.routeId,
                    "busRouteNo" to existingRecord.routeNo,
                    "busNumber" to existingRecord.busNumber,
                    "reason" to newRemarks[studentId].orEmpty().take(300),
                    "correctedByUid" to uid,
                    "correctedByName" to modifierName,
                    "correctionReason" to cleanReason.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                merge = true
            )
        }
        runCatching {
            FirestoreCacheConfigurator.commitBatchedWrites(db, mirrorOps, chunkSize = 120)
        }

        writeModificationAudit(
            ownerId = existingRecord.ownerId,
            attendanceType = "BUS",
            recordId = recordId,
            dateIso = existingRecord.dateIso,
            className = "",
            section = "",
            busNumber = existingRecord.busNumber,
            routeNo = existingRecord.routeNo,
            attendanceEvent = existingRecord.resolvedEventCode,
            previousSummary = "B:${existingRecord.boardedCount} Arr:${existingRecord.arrivedDroppedCount} A:${existingRecord.absentCount}",
            newSummary = "B:$boarded Arr:$arrivedDropped A:$absent",
            previousEntries = existingRecord.entries,
            newEntries = newEntries,
            modifiedByUid = uid,
            modifiedByName = modifierName,
            modifiedByRole = adminRole,
            reason = cleanReason,
            modifiedAtMillis = nowMillis
        )
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_TRANSPORT_ATTENDANCE)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_MODIFICATION_LOGS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)
    }

    // =========================================================================
    // 4. CLASS TEACHER BUS ATTENDANCE REVIEW CONFIRMATIONS
    // =========================================================================

    fun observeClassTeacherConfirmations(ownerId: String): Flow<List<ClassTeacherBusConfirmation>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "ct_confirmations_$cleanOwner",
            collectionGroup = COLLECTION_CONFIRMATIONS,
            queryProvider = { confirmationsCol.whereEqualTo("ownerId", cleanOwner) },
            mapper = { snap ->
                snap.toObjects(
                    ClassTeacherBusConfirmation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.confirmedAtMillis }
            }
        )
    }

    suspend fun confirmBusAttendanceReviewedByClassTeacher(
        ownerId: String,
        authorizedUids: List<String>,
        teacherName: String,
        className: String,
        section: String,
        dateIso: String,
        attendanceEvent: String,
        discrepancyCount: Int,
        remarks: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        val cleanEvent = if (attendanceEvent.equals("DEPARTURE", ignoreCase = true)) "DEPARTURE" else "ARRIVAL"
        val confirmId = sanitizeId("${cleanOwner}_${dateIso}_${className}_${section}_${cleanEvent}_${uid.take(8)}")
        val nowMillis = System.currentTimeMillis()
        val safeAuth = (authorizedUids + cleanOwner + uid).distinct().take(50)
        val status = if (discrepancyCount > 0) "DISCREPANCY_FLAGGED" else "REVIEWED"

        FirestoreCacheConfigurator.awaitOfflineSafe(
            confirmationsCol.document(confirmId).set(
                mapOf(
                    "ownerId" to cleanOwner,
                    "authorizedUids" to safeAuth,
                    "teacherUid" to uid,
                    "teacherName" to teacherName.ifBlank { currentUserName() }.take(120),
                    "className" to className.trim().take(20),
                    "section" to section.trim().take(10),
                    "dateIso" to dateIso.trim(),
                    "attendanceEvent" to cleanEvent,
                    "confirmedAtMillis" to nowMillis,
                    "status" to status,
                    "discrepancyCount" to discrepancyCount.coerceAtLeast(0),
                    "remarks" to remarks.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        )

        appendAuditLog(
            ownerId = cleanOwner,
            action = AuditLogAction.CLASS_TEACHER_CONFIRMED_BUS,
            actorUid = uid,
            actorName = teacherName.ifBlank { currentUserName() },
            actorRole = StaffRole.TEACHER,
            targetUid = confirmId,
            targetName = "Class $className-$section ($cleanEvent)",
            details = "Class Teacher reviewed bus $cleanEvent attendance on $dateIso (status=$status, discrepancies=$discrepancyCount)"
        )
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_CONFIRMATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_AUDIT_LOGS)
    }

    // =========================================================================
    // 5. IMMUTABLE MODIFICATION LOGS, DELIVERY LOGS & TEMPLATE CONFIG
    // =========================================================================

    fun observeAttendanceModificationLogs(ownerId: String): Flow<List<AttendanceModificationAudit>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "att_mod_logs_$cleanOwner",
            collectionGroup = COLLECTION_MODIFICATION_LOGS,
            queryProvider = {
                modLogsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("modifiedAtMillis", Query.Direction.DESCENDING)
                    .limit(50)
            },
            mapper = { snap ->
                snap.toObjects(
                    AttendanceModificationAudit::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.modifiedAtMillis }
            }
        )
    }

    suspend fun loadAttendanceModificationLogsPage(
        ownerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 50
    ): FirestoreCachedQueryStore.FirestorePageResult<AttendanceModificationAudit> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return FirestoreCachedQueryStore.FirestorePageResult(emptyList())
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "att_mod_logs_page_$cleanOwner",
            collectionGroup = COLLECTION_MODIFICATION_LOGS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                modLogsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("modifiedAtMillis", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            AttendanceModificationAudit::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                }
            }
        )
    }

    fun observeNotificationDeliveryLogs(ownerId: String): Flow<List<NotificationDeliveryLog>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "notif_delivery_logs_$cleanOwner",
            collectionGroup = COLLECTION_DELIVERY_LOGS,
            queryProvider = {
                deliveryLogsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("submittedAtMillis", Query.Direction.DESCENDING)
                    .limit(50)
            },
            mapper = { snap ->
                snap.toObjects(
                    NotificationDeliveryLog::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAtMillis }
            }
        )
    }

    suspend fun loadNotificationDeliveryLogsPage(
        ownerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 50
    ): FirestoreCachedQueryStore.FirestorePageResult<NotificationDeliveryLog> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return FirestoreCachedQueryStore.FirestorePageResult(emptyList())
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "notif_delivery_logs_page_$cleanOwner",
            collectionGroup = COLLECTION_DELIVERY_LOGS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                deliveryLogsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("submittedAtMillis", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            NotificationDeliveryLog::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                }
            }
        )
    }

    suspend fun retryOrUpdateNotificationDeliveryLog(
        log: NotificationDeliveryLog,
        newStatus: NotificationDeliveryStatus,
        errorDetails: String,
        providerMessageId: String = ""
    ): Result<Unit> = runCatching {
        requireUserId()
        val docId = log.idempotencyKey.ifBlank { log.id }
        FirestoreCacheConfigurator.awaitOfflineSafe(
            deliveryLogsCol.document(docId).update(
                mapOf(
                    "deliveryStatus" to newStatus.name,
                    "providerMessageId" to providerMessageId.take(120),
                    "errorDetails" to errorDetails.take(250),
                    "attemptCount" to (log.attemptCount + 1L).coerceAtMost(50L),
                    "updatedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_DELIVERY_LOGS)
    }

    fun observeNotificationTemplateConfig(ownerId: String): Flow<NotificationTemplateConfig> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return kotlinx.coroutines.flow.flowOf(NotificationTemplateConfig())
        return FirestoreCachedQueryStore.observeCachedDocument(
            cacheKey = "notif_template_config_$cleanOwner",
            collectionGroup = COLLECTION_NOTIFICATION_CONFIGS,
            docRefProvider = { notifConfigCol.document(cleanOwner) },
            mapper = { snap ->
                if (snap != null && snap.exists()) {
                    snap.toObject(
                        NotificationTemplateConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: NotificationTemplateConfig(ownerId = cleanOwner)
                } else {
                    NotificationTemplateConfig(ownerId = cleanOwner)
                }
            }
        )
    }

    suspend fun saveNotificationTemplateConfig(
        config: NotificationTemplateConfig,
        adminName: String,
        adminRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(adminRole.isAdminOrPrincipal) { "केवल प्राचार्य/एडमिन ही नोटिफिकेशन टेम्पलेट बदल सकते हैं।" }
        val cleanOwner = config.ownerId.trim()
        val docRef = notifConfigCol.document(cleanOwner)
        val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "smsGatewayMode" to config.smsGatewayMode,
            "smsProviderName" to config.smsProviderName.take(80),
            "whatsappGatewayMode" to config.whatsappGatewayMode,
            "whatsappProviderName" to config.whatsappProviderName.take(80),
            "autoQueueSmsOnBusLock" to config.autoQueueSmsOnBusLock,
            "autoQueueWhatsAppOnBusLock" to config.autoQueueWhatsAppOnBusLock,
            "preferredLanguage" to config.preferredLanguage.take(20),
            "arrivalBoardedTemplateEn" to config.arrivalBoardedTemplateEn.take(500),
            "arrivalBoardedTemplateHi" to config.arrivalBoardedTemplateHi.take(500),
            "arrivalAbsentTemplateEn" to config.arrivalAbsentTemplateEn.take(500),
            "arrivalAbsentTemplateHi" to config.arrivalAbsentTemplateHi.take(500),
            "departureBoardedTemplateEn" to config.departureBoardedTemplateEn.take(500),
            "departureBoardedTemplateHi" to config.departureBoardedTemplateHi.take(500),
            "parentPickupTemplateEn" to config.parentPickupTemplateEn.take(500),
            "parentPickupTemplateHi" to config.parentPickupTemplateHi.take(500),
            "adminCorrectionTemplateEn" to config.adminCorrectionTemplateEn.take(500),
            "adminCorrectionTemplateHi" to config.adminCorrectionTemplateHi.take(500),
            "updatedByUid" to uid,
            "updatedByName" to adminName.ifBlank { currentUserName() }.take(100),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing?.exists() != true) {
            payload["createdAt"] = FieldValue.serverTimestamp()
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
        } else {
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(payload))
        }
        FirestoreCachedQueryStore.invalidateCollection(COLLECTION_NOTIFICATION_CONFIGS)
    }

    private suspend fun writeModificationAudit(
        ownerId: String,
        attendanceType: String,
        recordId: String,
        dateIso: String,
        className: String,
        section: String,
        busNumber: String,
        routeNo: String,
        attendanceEvent: String,
        previousSummary: String,
        newSummary: String,
        previousEntries: Map<String, String>,
        newEntries: Map<String, String>,
        modifiedByUid: String,
        modifiedByName: String,
        modifiedByRole: StaffRole,
        reason: String,
        modifiedAtMillis: Long
    ) {
        val logId = sanitizeId("mod_${attendanceType}_${dateIso}_${modifiedAtMillis}_${modifiedByUid.take(6)}")
        val payload = hashMapOf<String, Any>(
            "ownerId" to ownerId.trim(),
            "attendanceType" to attendanceType,
            "recordId" to recordId,
            "dateIso" to dateIso,
            "className" to className.take(20),
            "section" to section.take(10),
            "busNumber" to busNumber.take(40),
            "routeNo" to routeNo.take(40),
            "attendanceEvent" to attendanceEvent,
            "previousStatusSummary" to previousSummary.take(250),
            "newStatusSummary" to newSummary.take(250),
            "previousEntriesSnapshot" to previousEntries,
            "newEntriesSnapshot" to newEntries,
            "modifiedByUid" to modifiedByUid,
            "modifiedByName" to modifiedByName.take(120),
            "modifiedByRole" to modifiedByRole.name,
            "reason" to reason.take(300),
            "modifiedAtMillis" to modifiedAtMillis,
            "createdAt" to FieldValue.serverTimestamp()
        )
        runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(modLogsCol.document(logId).set(payload)) }
        appendAuditLog(
            ownerId = ownerId,
            action = AuditLogAction.ATTENDANCE_ADMIN_EDITED,
            actorUid = modifiedByUid,
            actorName = modifiedByName,
            actorRole = modifiedByRole,
            targetUid = recordId,
            targetName = if (attendanceType == "CLASS") "Class $className-$section ($dateIso)" else "Bus $busNumber $attendanceEvent ($dateIso)",
            details = "Admin edited locked attendance: $previousSummary -> $newSummary | Reason: $reason"
        )
    }

    private suspend fun appendAuditLog(
        ownerId: String,
        action: AuditLogAction,
        actorUid: String,
        actorName: String,
        actorRole: StaffRole,
        targetUid: String,
        targetName: String,
        targetEmail: String = "",
        details: String
    ) {
        val nowMillis = System.currentTimeMillis()
        val logId = sanitizeId("aud_${nowMillis}_${actorUid.take(8)}")
        val payload = hashMapOf<String, Any>(
            "ownerId" to ownerId.trim(),
            "action" to action.name,
            "actorUid" to actorUid,
            "actorName" to actorName.take(120),
            "actorRole" to actorRole.name,
            "targetUid" to targetUid.take(128),
            "targetName" to targetName.take(120),
            "targetEmail" to targetEmail.take(150),
            "details" to details.take(600),
            "timestampMillis" to nowMillis,
            "createdAt" to FieldValue.serverTimestamp()
        )
        try {
            FirestoreCacheConfigurator.awaitOfflineSafe(auditLogsCol.document(logId).set(payload))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$COLLECTION_AUDIT_LOGS/$logId")
        }
    }

    companion object {
        const val COLLECTION_TEACHER_GRANTS = "teacher_permission_grants"
        const val COLLECTION_CONFIRMATIONS = "class_teacher_confirmations"
        const val COLLECTION_MODIFICATION_LOGS = "attendance_modification_logs"
        const val COLLECTION_DELIVERY_LOGS = "notification_delivery_logs"
        const val COLLECTION_NOTIFICATION_CONFIGS = "notification_configs"
        const val COLLECTION_APP_NOTIFICATIONS = "app_notifications"
        const val COLLECTION_AUDIT_LOGS = "audit_logs"
        const val COLLECTION_ATTENDANCE_RECORDS = "attendance_records"
        const val COLLECTION_TRANSPORT_ATTENDANCE = "transport_attendance"
    }
}

data class BusAttendanceSubmitSummary(
    val recordId: String,
    val eventCode: String,
    val locked: Boolean,
    val totalStudents: Int,
    val boardedCount: Int,
    val absentCount: Int,
    val parentPickupCount: Int,
    val queuedParentLogsCount: Int
)
