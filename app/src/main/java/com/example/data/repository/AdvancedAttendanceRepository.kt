package com.example.data.repository

import android.content.Context
import java.util.Locale
import com.example.R
import com.example.auth.FirebaseAuthRoleService
import com.example.auth.RoleAssignmentSpec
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
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TransportAttendanceRecord
import com.example.util.AdvancedAttendanceAndPermissionHelper
import com.example.util.AttendanceNotificationFormatter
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

    fun observeAllTeacherPermissionGrants(ownerId: String): Flow<List<TeacherPermissionGrant>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            grantsCol.whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TeacherPermissionGrant::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.teacherName.lowercase() }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeOwnTeacherPermissionGrant(ownerId: String, teacherUid: String): Flow<TeacherPermissionGrant?> = flow {
        val cleanOwner = ownerId.trim()
        val cleanUid = teacherUid.trim()
        if (cleanOwner.isBlank() || cleanUid.isBlank()) {
            emit(null)
            return@flow
        }
        val docId = sanitizeId("${cleanOwner}_${cleanUid}")
        emitAll(
            grantsCol.document(docId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            TeacherPermissionGrant::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { emit(null) }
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
        val existing = docRef.get().await()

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
        if (!existing.exists()) {
            payload["createdAt"] = FieldValue.serverTimestamp()
            docRef.set(payload).await()
        } else {
            docRef.update(payload).await()
        }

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
            val settingsSnap = settingsRef.get().await()
            if (settingsSnap.exists()) {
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
                settingsRef.update(settingsUpdate).await()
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
                val ctSnap = ctRef.get().await()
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
                    "createdAt" to (ctSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ctRef.set(ctPayload).await()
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
        val existingSnap = docRef.get().await()

        if (existingSnap.exists()) {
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
        val targetLock = if (lockImmediately) AttendanceLockStatus.LOCKED else AttendanceLockStatus.DRAFT

        if (existingSnap.exists()) {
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
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (lockImmediately) {
                updateMap["lockedByUid"] = uid
                updateMap["lockedByName"] = marker
                updateMap["lockedAtMillis"] = nowMillis
            }
            docRef.update(updateMap).await()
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
                "lockedByUid" to if (lockImmediately) uid else "",
                "lockedByName" to if (lockImmediately) marker else "",
                "lockedAtMillis" to if (lockImmediately) nowMillis else 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(createMap).await()
        }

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
        ).await()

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
        val existingSnap = docRef.get().await()

        if (existingSnap.exists()) {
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

        if (existingSnap.exists()) {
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
            docRef.update(updatePayload).await()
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
            docRef.set(createPayload).await()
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
                    val logDocRef = deliveryLogsCol.document(idemKey)
                    val alreadyLogged = runCatching { logDocRef.get().await().exists() }.getOrDefault(false)
                    if (!alreadyLogged) {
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
                        val created = runCatching { logDocRef.set(logPayload).await() }.isSuccess
                        if (created) loggedNotifications++
                    }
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
        ).await()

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
    }

    // =========================================================================
    // 4. CLASS TEACHER BUS ATTENDANCE REVIEW CONFIRMATIONS
    // =========================================================================

    fun observeClassTeacherConfirmations(ownerId: String): Flow<List<ClassTeacherBusConfirmation>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            confirmationsCol.whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ClassTeacherBusConfirmation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.confirmedAtMillis }
                }
                .catch { emit(emptyList()) }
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
        ).await()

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
    }

    // =========================================================================
    // 5. IMMUTABLE MODIFICATION LOGS, DELIVERY LOGS & TEMPLATE CONFIG
    // =========================================================================

    fun observeAttendanceModificationLogs(ownerId: String): Flow<List<AttendanceModificationAudit>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            modLogsCol.whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AttendanceModificationAudit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.modifiedAtMillis }
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeNotificationDeliveryLogs(ownerId: String): Flow<List<NotificationDeliveryLog>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            deliveryLogsCol.whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        NotificationDeliveryLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAtMillis }
                }
                .catch { emit(emptyList()) }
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
        deliveryLogsCol.document(docId).update(
            mapOf(
                "deliveryStatus" to newStatus.name,
                "providerMessageId" to providerMessageId.take(120),
                "errorDetails" to errorDetails.take(250),
                "attemptCount" to (log.attemptCount + 1L).coerceAtMost(50L),
                "updatedAtMillis" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    fun observeNotificationTemplateConfig(ownerId: String): Flow<NotificationTemplateConfig> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(NotificationTemplateConfig())
            return@flow
        }
        emitAll(
            notifConfigCol.document(cleanOwner)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            NotificationTemplateConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: NotificationTemplateConfig(ownerId = cleanOwner)
                    } else {
                        NotificationTemplateConfig(ownerId = cleanOwner)
                    }
                }
                .catch { emit(NotificationTemplateConfig(ownerId = cleanOwner)) }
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
        val existing = docRef.get().await()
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
        if (!existing.exists()) {
            payload["createdAt"] = FieldValue.serverTimestamp()
            docRef.set(payload).await()
        } else {
            docRef.update(payload).await()
        }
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
        runCatching { modLogsCol.document(logId).set(payload).await() }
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
            auditLogsCol.document(logId).set(payload).await()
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
