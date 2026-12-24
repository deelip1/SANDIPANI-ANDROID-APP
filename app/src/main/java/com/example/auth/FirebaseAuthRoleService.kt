package com.example.auth

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AccountStatus
import com.example.data.model.StaffRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.util.Locale

/**
 * Authoritative Firebase Authentication user role & assignment record stored in
 * Cloud Firestore at `/users/{uid}`.
 *
 * Read by backend Firestore Security Rules to enforce role-based and assignment-scoped access
 * for:
 *  - Principal (`PRINCIPAL`) / Admin (`ADMIN`)
 *  - Teacher (`TEACHER`) — scoped to `classTeacherClass`/`classTeacherSection`, `assignedClassSections`,
 *    and `assignedClasses`/`assignedSections`
 *  - Bus In-Charge (`BUS_INCHARGE`), Driver (`DRIVER`), Conductor (`CONDUCTOR`) — scoped strictly
 *    to `assignedBusRouteIds` and `assignedBusRouteNos`
 *
 * Security invariant: non-admin users can NEVER self-escalate `role`, `accountStatus`,
 * `assignedClassSections`, `assignedBusRouteIds`, `canMarkClassAttendance`, or `canMarkBusAttendance`.
 */
@Keep
@IgnoreExtraProperties
data class UserAuthRoleProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val ownerId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = StaffRole.TEACHER.name,
    val accountStatus: String = AccountStatus.PENDING_APPROVAL.name,
    val isClassTeacher: Boolean = false,
    val classTeacherClass: String = "",
    val classTeacherSection: String = "",
    val assignedClasses: List<String> = emptyList(),
    val assignedSections: List<String> = emptyList(),
    val assignedClassSections: List<String> = emptyList(),
    val assignedBusRouteIds: List<String> = emptyList(),
    val assignedBusRouteNos: List<String> = emptyList(),
    val canMarkClassAttendance: Boolean = false,
    val canMarkBusAttendance: Boolean = false,
    val linkedStudentIds: List<String> = emptyList(),
    val preferredTheme: String = "",
    val preferredZoomScale: Double? = null,
    val photoBase64: String = "",
    val photoThumbnailBase64: String = "",
    val photoURL: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val staffRole: StaffRole
        get() = StaffRole.safeValueOf(role)

    val statusEnum: AccountStatus
        get() = AccountStatus.safeValueOf(accountStatus)

    fun isAssignedToClassSection(className: String, section: String): Boolean {
        if (staffRole.isAdminOrPrincipal) return true
        if (statusEnum != AccountStatus.APPROVED) return false
        val targetKey = FirebaseAuthRoleService.normalizeClassSectionKey(className, section)
        val ctKey = if (isClassTeacher && classTeacherClass.isNotBlank()) {
            FirebaseAuthRoleService.normalizeClassSectionKey(classTeacherClass, classTeacherSection)
        } else ""
        if (ctKey.isNotBlank() && ctKey == targetKey) return true
        if (!canMarkClassAttendance) return false
        if (assignedClassSections.any { it.equals(targetKey, ignoreCase = true) }) return true
        val normCls = className.trim().uppercase(Locale.ROOT)
        val normSec = section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        return assignedClasses.any { it.trim().equals(normCls, ignoreCase = true) } &&
            (assignedSections.isEmpty() || assignedSections.any { it.trim().equals(normSec, ignoreCase = true) })
    }

    fun isAssignedToBusRoute(routeId: String, routeNo: String): Boolean {
        if (staffRole.isAdminOrPrincipal) return true
        if (statusEnum != AccountStatus.APPROVED || !canMarkBusAttendance) return false
        val cleanId = routeId.trim()
        val cleanNo = routeNo.trim()
        return (cleanId.isNotBlank() && assignedBusRouteIds.any { it.trim() == cleanId }) ||
            (cleanNo.isNotBlank() && assignedBusRouteNos.any { it.trim().equals(cleanNo, ignoreCase = true) })
    }
}

/**
 * Assignment bundle managed exclusively by Principal / Admin when configuring a user's
 * role and class/bus scope in `/users/{uid}`.
 */
data class RoleAssignmentSpec(
    val role: StaffRole,
    val accountStatus: AccountStatus = AccountStatus.APPROVED,
    val isClassTeacher: Boolean = false,
    val classTeacherClass: String = "",
    val classTeacherSection: String = "",
    val assignedClasses: List<String> = emptyList(),
    val assignedSections: List<String> = emptyList(),
    val assignedClassSections: List<String> = emptyList(),
    val assignedBusRouteIds: List<String> = emptyList(),
    val assignedBusRouteNos: List<String> = emptyList(),
    val canMarkClassAttendance: Boolean = role.isAdminOrPrincipal || isClassTeacher,
    val canMarkBusAttendance: Boolean = role.isAdminOrPrincipal || role.isTransportCrew,
    val linkedStudentIds: List<String> = emptyList()
)

/**
 * Extended Firebase Authentication & Role Management service backed by Cloud Firestore `/users/{uid}`.
 *
 * Bridges Firebase Auth sessions (Google Sign-In via Jetpack Credential Manager) with
 * database-driven RBAC roles (`PRINCIPAL`, `ADMIN`, `TEACHER`, `BUS_INCHARGE`, `DRIVER`, `CONDUCTOR`)
 * and explicit class/bus assignments enforced by backend Firestore Security Rules.
 */
class FirebaseAuthRoleService(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val usersCol get() = db.collection(COLLECTION_USERS)
    private val staffProfilesCol get() = db.collection("staff_profiles")
    private val schoolSettingsCol get() = db.collection("school_settings")

    private fun requireActorUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("लॉगिन आवश्यक है। (Firebase Authentication required.)")

    fun currentAuthUid(): String? = auth.currentUser?.uid

    fun currentAuthEmail(): String = auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT).orEmpty()

    /**
     * Loads the signed-in Firebase Auth user's authoritative role & assignment document from `/users/{uid}`.
     */
    suspend fun getUserRoleProfile(uid: String? = auth.currentUser?.uid): Result<UserAuthRoleProfile?> {
        val targetUid = uid?.trim().orEmpty()
        if (targetUid.isBlank()) return Result.success(null)
        return try {
            val snap = FirestoreCacheConfigurator.safeGetDocument(usersCol.document(targetUid))
            val profile = if (snap != null && snap.exists()) {
                snap.toObject(UserAuthRoleProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "$COLLECTION_USERS/$targetUid")
            Result.failure(e)
        }
    }

    /**
     * Streams the signed-in Firebase Auth user's `/users/{uid}` role & assignment document in real time.
     */
    fun observeCurrentUserRoleProfile(): Flow<UserAuthRoleProfile?> = flow {
        val uid = auth.currentUser?.uid?.trim().orEmpty()
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        emitAll(
            usersCol.document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserAuthRoleProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { emit(null) }
        )
    }

    /**
     * Ensures the authenticated user has a `/users/{uid}` record synchronized with their
     * server-verified role. Non-admins can only initialize their own record with zero self-granted
     * assignments; Principal/Admin initializes with full privileges.
     */
    suspend fun ensureOwnUserRoleRecord(
        ownerId: String,
        resolvedRole: StaffRole,
        displayName: String,
        email: String
    ): Result<Unit> = runCatching {
        val uid = requireActorUid()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "ownerId required" }

        val docRef = usersCol.document(uid)
        val existingSnap = FirestoreCacheConfigurator.safeGetDocument(docRef)
        val cleanName = displayName.trim().ifBlank {
            auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "School User"
        }.take(120)
        val cleanEmail = email.trim().lowercase(Locale.ROOT).ifBlank { currentAuthEmail() }.take(150)

        if (existingSnap != null && existingSnap.exists()) {
            // Only update displayName for non-admin self-sync; never touch privileged fields.
            val currentName = existingSnap.getString("displayName").orEmpty()
            if (currentName != cleanName) {
                runCatching {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        docRef.update(
                            mapOf(
                                "displayName" to cleanName,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }
            return@runCatching
        }

        val isPriv = resolvedRole.isAdminOrPrincipal
        val payload = hashMapOf<String, Any>(
            "uid" to uid,
            "ownerId" to cleanOwner,
            "email" to cleanEmail,
            "displayName" to cleanName,
            "role" to resolvedRole.name,
            "accountStatus" to AccountStatus.APPROVED.name,
            "isClassTeacher" to false,
            "classTeacherClass" to "",
            "classTeacherSection" to "",
            "assignedClasses" to emptyList<String>(),
            "assignedSections" to emptyList<String>(),
            "assignedClassSections" to emptyList<String>(),
            "assignedBusRouteIds" to emptyList<String>(),
            "assignedBusRouteNos" to emptyList<String>(),
            "canMarkClassAttendance" to isPriv,
            "canMarkBusAttendance" to (isPriv || resolvedRole.isTransportCrew),
            "linkedStudentIds" to emptyList<String>(),
            "updatedByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
    }

    /**
     * Principal / Admin-only operation that atomically writes a user's authoritative role and
     * class/bus assignments to `/users/{targetUid}` (and mirrors relevant fields to `staff_profiles`
     * & `school_settings.roleByUid` when [syncSettingsAndStaffProfile] is true).
     */
    suspend fun assignUserRoleAndAssignments(
        ownerId: String,
        targetUid: String,
        targetEmail: String,
        targetDisplayName: String,
        spec: RoleAssignmentSpec,
        syncSettingsAndStaffProfile: Boolean = false
    ): Result<Unit> = runCatching {
        val actorUid = requireActorUid()
        val cleanOwner = ownerId.trim()
        val cleanTarget = targetUid.trim()
        require(cleanOwner.isNotBlank() && cleanTarget.isNotBlank()) { "ownerId and targetUid required" }

        val cleanClasses = spec.assignedClasses.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(30)
        val cleanSections = spec.assignedSections.map { it.trim().uppercase(Locale.ROOT) }.filter { it.isNotBlank() }.distinct().take(20)
        val cleanCtClass = if (spec.isClassTeacher) spec.classTeacherClass.trim().take(20) else ""
        val cleanCtSection = if (spec.isClassTeacher) spec.classTeacherSection.trim().uppercase(Locale.ROOT).take(10) else ""

        val computedClassSections = buildClassSectionKeys(
            explicitKeys = spec.assignedClassSections,
            assignedClasses = cleanClasses,
            assignedSections = cleanSections,
            classTeacherClass = cleanCtClass,
            classTeacherSection = cleanCtSection
        )
        val cleanRouteIds = spec.assignedBusRouteIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
        val cleanRouteNos = spec.assignedBusRouteNos.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)

        val cleanEmail = targetEmail.trim().lowercase(Locale.ROOT).take(150)
        val cleanName = targetDisplayName.trim().ifBlank { "School Member" }.take(120)

        val docRef = usersCol.document(cleanTarget)
        val existingSnap = FirestoreCacheConfigurator.safeGetDocument(docRef)

        val cleanLinkedStudents = spec.linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(20)
        val payload = hashMapOf<String, Any>(
            "uid" to cleanTarget,
            "ownerId" to cleanOwner,
            "email" to cleanEmail,
            "displayName" to cleanName,
            "role" to spec.role.name,
            "accountStatus" to spec.accountStatus.name,
            "isClassTeacher" to spec.isClassTeacher,
            "classTeacherClass" to cleanCtClass,
            "classTeacherSection" to cleanCtSection,
            "assignedClasses" to cleanClasses,
            "assignedSections" to cleanSections,
            "assignedClassSections" to computedClassSections,
            "assignedBusRouteIds" to cleanRouteIds,
            "assignedBusRouteNos" to cleanRouteNos,
            "canMarkClassAttendance" to (if (spec.role.isStudentOrParent) false else (spec.role.isAdminOrPrincipal || spec.isClassTeacher || spec.canMarkClassAttendance)),
            "canMarkBusAttendance" to (if (spec.role.isStudentOrParent) false else (spec.role.isAdminOrPrincipal || spec.role.isTransportCrew || spec.canMarkBusAttendance || cleanRouteIds.isNotEmpty() || cleanRouteNos.isNotEmpty())),
            "linkedStudentIds" to cleanLinkedStudents,
            "updatedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existingSnap != null && existingSnap.exists()) {
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(payload))
        } else {
            payload["createdAt"] = FieldValue.serverTimestamp()
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
        }

        if (syncSettingsAndStaffProfile) {
            runCatching {
                val staffRef = staffProfilesCol.document(cleanTarget)
                val staffSnap = FirestoreCacheConfigurator.safeGetDocument(staffRef)
                if (staffSnap != null && staffSnap.exists()) {
                    FirestoreCacheConfigurator.awaitOfflineSafe(
                        staffRef.update(
                            mapOf(
                                "ownerId" to cleanOwner,
                                "role" to spec.role.name,
                                "accountStatus" to spec.accountStatus.name,
                                "classTeacherClass" to cleanCtClass,
                                "classTeacherSection" to cleanCtSection,
                                "assignedClasses" to cleanClasses,
                                "assignedSections" to cleanSections,
                                "assignedBusRoutes" to (cleanRouteIds + cleanRouteNos).distinct().take(30),
                                "canMarkAttendance" to (if (spec.role.isStudentOrParent) false else (spec.role.isAdminOrPrincipal || spec.isClassTeacher || spec.canMarkClassAttendance)),
                                "linkedStudentIds" to cleanLinkedStudents,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                }
            }
            if (cleanTarget != cleanOwner) {
                runCatching {
                    val settingsRef = schoolSettingsCol.document(cleanOwner)
                    val settingsSnap = FirestoreCacheConfigurator.safeGetDocument(settingsRef)
                    if (settingsSnap != null && settingsSnap.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val roles = (settingsSnap.get("roleByUid") as? Map<String, String>).orEmpty().toMutableMap()
                        roles[cleanTarget] = spec.role.name
                        FirestoreCacheConfigurator.awaitOfflineSafe(
                            settingsRef.update(
                                mapOf(
                                    "authorizedUids" to FieldValue.arrayUnion(cleanTarget),
                                    "roleByUid" to roles,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
            }
        }
    }

    /**
     * Synchronizes a bus route's assigned crew (`driverUid`, `conductorUid`, `inchargeTeacherUid`,
     * `inchargeTeacher2Uid`) into their respective `/users/{uid}` and `/staff_profiles/{uid}` docs
     * so backend Firestore Security Rules immediately authorize them for that exact bus route.
     */
    suspend fun syncBusRouteAssignmentForMember(
        ownerId: String,
        memberUid: String,
        routeId: String,
        routeNo: String,
        fallbackRole: StaffRole,
        memberName: String
    ) {
        val cleanOwner = ownerId.trim()
        val cleanUid = memberUid.trim()
        val cleanRouteId = routeId.trim()
        val cleanRouteNo = routeNo.trim()
        if (cleanOwner.isBlank() || cleanUid.isBlank() || (cleanRouteId.isBlank() && cleanRouteNo.isBlank())) return

        val actorUid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return
        runCatching {
            val userRef = usersCol.document(cleanUid)
            val snap = FirestoreCacheConfigurator.safeGetDocument(userRef)
            if (snap != null && snap.exists()) {
                @Suppress("UNCHECKED_CAST")
                val existingIds = (snap.get("assignedBusRouteIds") as? List<String>).orEmpty()
                @Suppress("UNCHECKED_CAST")
                val existingNos = (snap.get("assignedBusRouteNos") as? List<String>).orEmpty()
                val newIds = (existingIds + listOfNotNull(cleanRouteId.takeIf { it.isNotBlank() })).distinct().take(20)
                val newNos = (existingNos + listOfNotNull(cleanRouteNo.takeIf { it.isNotBlank() })).distinct().take(20)
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    userRef.update(
                        mapOf(
                            "assignedBusRouteIds" to newIds,
                            "assignedBusRouteNos" to newNos,
                            "canMarkBusAttendance" to true,
                            "updatedByUid" to actorUid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                val payload = hashMapOf<String, Any>(
                    "uid" to cleanUid,
                    "ownerId" to cleanOwner,
                    "email" to "",
                    "displayName" to memberName.trim().ifBlank { fallbackRole.englishLabel }.take(120),
                    "role" to fallbackRole.name,
                    "accountStatus" to AccountStatus.APPROVED.name,
                    "isClassTeacher" to false,
                    "classTeacherClass" to "",
                    "classTeacherSection" to "",
                    "assignedClasses" to emptyList<String>(),
                    "assignedSections" to emptyList<String>(),
                    "assignedClassSections" to emptyList<String>(),
                    "assignedBusRouteIds" to listOfNotNull(cleanRouteId.takeIf { it.isNotBlank() }),
                    "assignedBusRouteNos" to listOfNotNull(cleanRouteNo.takeIf { it.isNotBlank() }),
                    "canMarkClassAttendance" to false,
                    "canMarkBusAttendance" to true,
                    "updatedByUid" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                FirestoreCacheConfigurator.awaitOfflineSafe(userRef.set(payload))
            }
        }
        runCatching {
            val staffRef = staffProfilesCol.document(cleanUid)
            val staffSnap = FirestoreCacheConfigurator.safeGetDocument(staffRef)
            if (staffSnap != null && staffSnap.exists()) {
                @Suppress("UNCHECKED_CAST")
                val existingRoutes = (staffSnap.get("assignedBusRoutes") as? List<String>).orEmpty()
                val updatedRoutes = (existingRoutes + listOfNotNull(
                    cleanRouteId.takeIf { it.isNotBlank() },
                    cleanRouteNo.takeIf { it.isNotBlank() }
                )).distinct().take(30)
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    staffRef.update(
                        mapOf(
                            "assignedBusRoutes" to updatedRoutes,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }
    }

    /**
     * Marks a user's `/users/{uid}` status as `REJECTED` or `INACTIVE` and clears active attendance flags.
     */
    suspend fun updateUserAccountStatus(
        ownerId: String,
        targetUid: String,
        newStatus: AccountStatus
    ) {
        val actorUid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return
        val cleanTarget = targetUid.trim()
        if (cleanTarget.isBlank()) return
        runCatching {
            val docRef = usersCol.document(cleanTarget)
            val snap = FirestoreCacheConfigurator.safeGetDocument(docRef)
            if (snap != null && snap.exists() && snap.getString("ownerId") == ownerId.trim()) {
                val isApproved = newStatus == AccountStatus.APPROVED
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    docRef.update(
                        mapOf(
                            "accountStatus" to newStatus.name,
                            "canMarkClassAttendance" to if (isApproved) (snap.getBoolean("canMarkClassAttendance") ?: false) else false,
                            "canMarkBusAttendance" to if (isApproved) (snap.getBoolean("canMarkBusAttendance") ?: false) else false,
                            "updatedByUid" to actorUid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }
    }

    /**
     * Principal / Admin-only operation that links verified student ID(s) to a Parent or Student
     * account across `/users/{uid}`, `/staff_profiles/{uid}`, and `/students/{studentId}` so
     * database-level Firestore Security Rules strictly isolate Parent/Student access.
     */
    suspend fun updateVerifiedLinkedStudents(
        ownerId: String,
        targetUid: String,
        targetEmail: String,
        targetDisplayName: String,
        targetRole: StaffRole,
        linkedStudentIds: List<String>,
        previousStudentIds: List<String> = emptyList(),
        actorName: String = "Principal"
    ): Result<Unit> = runCatching {
        val actorUid = requireActorUid()
        require(targetRole.isStudentOrParent) { "केवल Student या Parent खाते से ही विद्यार्थी लिंक किए जा सकते हैं।" }
        val cleanOwner = ownerId.trim()
        val cleanTarget = targetUid.trim()
        require(cleanOwner.isNotBlank() && cleanTarget.isNotBlank()) { "ownerId और targetUid आवश्यक हैं।" }
        val cleanIds = linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().let {
            if (targetRole == StaffRole.STUDENT) it.take(1) else it.take(20)
        }

        val userRef = usersCol.document(cleanTarget)
        val userSnap = FirestoreCacheConfigurator.safeGetDocument(userRef)
        if (userSnap != null && userSnap.exists()) {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                userRef.update(
                    mapOf(
                        "role" to targetRole.name,
                        "accountStatus" to AccountStatus.APPROVED.name,
                        "linkedStudentIds" to cleanIds,
                        "canMarkClassAttendance" to false,
                        "canMarkBusAttendance" to false,
                        "updatedByUid" to actorUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
        } else {
            val payload = hashMapOf<String, Any>(
                "uid" to cleanTarget,
                "ownerId" to cleanOwner,
                "email" to targetEmail.trim().lowercase(Locale.ROOT).take(150),
                "displayName" to targetDisplayName.trim().ifBlank { targetRole.englishLabel }.take(120),
                "role" to targetRole.name,
                "accountStatus" to AccountStatus.APPROVED.name,
                "isClassTeacher" to false,
                "classTeacherClass" to "",
                "classTeacherSection" to "",
                "assignedClasses" to emptyList<String>(),
                "assignedSections" to emptyList<String>(),
                "assignedClassSections" to emptyList<String>(),
                "assignedBusRouteIds" to emptyList<String>(),
                "assignedBusRouteNos" to emptyList<String>(),
                "canMarkClassAttendance" to false,
                "canMarkBusAttendance" to false,
                "linkedStudentIds" to cleanIds,
                "updatedByUid" to actorUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(userRef.set(payload))
        }

        // Mirror to staff_profiles/{targetUid} if present
        runCatching {
            val staffRef = staffProfilesCol.document(cleanTarget)
            val staffSnap = FirestoreCacheConfigurator.safeGetDocument(staffRef)
            if (staffSnap != null && staffSnap.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    staffRef.update(
                        mapOf(
                            "role" to targetRole.name,
                            "linkedStudentIds" to cleanIds,
                            "canMarkAttendance" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }

        // Sync back-references onto each linked & unlinked student document in one atomic batch
        val studentsCol = db.collection("students")
        val studentOps = mutableListOf<FirestoreCacheConfigurator.BatchWriteOp>()
        val removedIds = previousStudentIds.map { it.trim() }.filter { it.isNotBlank() && it !in cleanIds }.distinct()
        removedIds.forEach { oldStuId ->
            runCatching {
                val stuRef = studentsCol.document(oldStuId)
                val stuSnap = FirestoreCacheConfigurator.safeGetDocument(stuRef)
                if (stuSnap != null && stuSnap.exists()) {
                    if (targetRole == StaffRole.PARENT) {
                        studentOps.add(
                            FirestoreCacheConfigurator.BatchWriteOp.Update(
                                ref = stuRef,
                                fields = mapOf(
                                    "linkedParentUids" to FieldValue.arrayRemove(cleanTarget),
                                    "updatedByUid" to actorUid,
                                    "updatedByName" to actorName.take(100),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    } else if (stuSnap.getString("linkedStudentUid") == cleanTarget) {
                        studentOps.add(
                            FirestoreCacheConfigurator.BatchWriteOp.Update(
                                ref = stuRef,
                                fields = mapOf(
                                    "linkedStudentUid" to "",
                                    "updatedByUid" to actorUid,
                                    "updatedByName" to actorName.take(100),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
            }
        }
        cleanIds.forEach { stuId ->
            runCatching {
                val stuRef = studentsCol.document(stuId)
                val stuSnap = FirestoreCacheConfigurator.safeGetDocument(stuRef)
                if (stuSnap != null && stuSnap.exists()) {
                    val updateMap = if (targetRole == StaffRole.PARENT) {
                        mapOf(
                            "linkedParentUids" to FieldValue.arrayUnion(cleanTarget),
                            "updatedByUid" to actorUid,
                            "updatedByName" to actorName.take(100),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    } else {
                        mapOf(
                            "linkedStudentUid" to cleanTarget,
                            "updatedByUid" to actorUid,
                            "updatedByName" to actorName.take(100),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    }
                    studentOps.add(FirestoreCacheConfigurator.BatchWriteOp.Update(stuRef, updateMap))
                }
            }
        }
        if (studentOps.isNotEmpty()) {
            runCatching { FirestoreCacheConfigurator.commitBatchedWrites(db, studentOps) }
        }
    }

    companion object {
        const val COLLECTION_USERS = "users"

        /**
         * Core attendance RBAC roles explicitly supported by the Firebase Auth + Firestore Security Rules layer.
         */
        val CORE_ATTENDANCE_ROLES: List<StaffRole> = listOf(
            StaffRole.PRINCIPAL,
            StaffRole.ADMIN,
            StaffRole.TEACHER,
            StaffRole.BUS_STAFF,
            StaffRole.BUS_INCHARGE,
            StaffRole.DRIVER,
            StaffRole.CONDUCTOR
        )

        fun normalizeClassSectionKey(className: String, section: String): String {
            val cls = className.trim().uppercase(Locale.ROOT)
            val sec = section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
            return "${cls}_${sec}"
        }

        fun buildClassSectionKeys(
            explicitKeys: List<String>,
            assignedClasses: List<String>,
            assignedSections: List<String>,
            classTeacherClass: String,
            classTeacherSection: String
        ): List<String> {
            val out = LinkedHashSet<String>()
            explicitKeys.forEach { raw ->
                val trimmed = raw.trim().uppercase(Locale.ROOT).replace("-", "_")
                if (trimmed.contains("_") && trimmed.length in 3..32) {
                    out.add(trimmed)
                }
            }
            if (classTeacherClass.isNotBlank()) {
                out.add(normalizeClassSectionKey(classTeacherClass, classTeacherSection))
            }
            // Only expand separate class/section arrays when no explicit pair keys were provided
            // and the combination is unambiguous (avoids Cartesian product cross-class leakage).
            if (out.isEmpty()) {
                val cleanClasses = assignedClasses.map { it.trim() }.filter { it.isNotBlank() }
                val cleanSecs = assignedSections.map { it.trim() }.filter { it.isNotBlank() }
                when {
                    cleanClasses.size == 1 -> {
                        val secs = cleanSecs.ifEmpty { listOf("A") }
                        secs.forEach { sec -> out.add(normalizeClassSectionKey(cleanClasses.first(), sec)) }
                    }
                    cleanClasses.isNotEmpty() && cleanSecs.size == 1 -> {
                        cleanClasses.forEach { cls -> out.add(normalizeClassSectionKey(cls, cleanSecs.first())) }
                    }
                }
            }
            return out.toList().take(60)
        }
    }
}
