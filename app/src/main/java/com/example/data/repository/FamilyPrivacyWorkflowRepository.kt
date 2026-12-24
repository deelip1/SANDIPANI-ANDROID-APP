package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.auth.FirebaseAuthRoleService
import com.example.data.model.AppNotificationType
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.AuditLogAction
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusCrossRouteRequest
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.CrossRouteRequestStatus
import com.example.data.model.FamilyNotificationType
import com.example.data.model.LeaveApplicationStatus
import com.example.data.model.PublishedStudentResult
import com.example.data.model.SCHOOL_TIMEZONE_ID
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentBusAttendanceRecord
import com.example.data.model.StudentDailyAttendanceRecord
import com.example.data.model.StudentFamilyNotification
import com.example.data.model.StudentLeaveApplication
import com.example.util.AbsenceNotificationEngine
import com.example.util.BusCrossRouteAndDuplicateEngine
import com.example.util.ClassSectionKey
import com.example.util.IstDateTimeHelper
import com.example.util.LeaveAttendanceIntegrationEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import java.util.UUID

/**
 * Privacy-enforced Firestore repository handling:
 * 1) Parent & Student per-student isolated attendance, bus attendance, published results & notifications
 * 2) Student Leave Applications & automatic conflict-safe `APPROVED_LEAVE` attendance integration
 * 3) Special Bus Cross-Route Single-Trip Approval Requests & duplicate/overwrite protection
 * 4) Admin/Principal verified Parent/Student linking with immutable audit logs
 */
class FamilyPrivacyWorkflowRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val studentDailyCol get() = db.collection(COL_STUDENT_ATTENDANCE)
    private val studentBusCol get() = db.collection(COL_STUDENT_BUS_ATTENDANCE)
    private val publishedResultsCol get() = db.collection(COL_PUBLISHED_RESULTS)
    private val leaveAppsCol get() = db.collection(COL_LEAVE_APPLICATIONS)
    private val familyNotifsCol get() = db.collection(COL_FAMILY_NOTIFICATIONS)
    private val crossRouteCol get() = db.collection(COL_CROSS_ROUTE_REQUESTS)
    private val classAttendanceCol get() = db.collection(FirestoreAttendanceRepository.COLLECTION_ATTENDANCE_RECORDS)
    private val appNotifsCol get() = db.collection("app_notifications")
    private val auditLogsCol get() = db.collection("audit_logs")
    private val authRoleService = FirebaseAuthRoleService(db, auth)

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Google साइन-इन आवश्यक है।")

    private fun currentUserName(): String {
        val user = auth.currentUser
        return (user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")
            ?: "User").take(100)
    }

    // =========================================================================
    // 1. PARENT & STUDENT PRIVACY-ISOLATED SESSION-CACHED OBSERVERS
    // =========================================================================

    fun observeStudentDailyAttendance(
        ownerId: String,
        linkedStudentIds: List<String>
    ): Flow<List<StudentDailyAttendanceRecord>> {
        val cleanOwner = ownerId.trim()
        val ids = linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(15)
        if (cleanOwner.isBlank() || ids.isEmpty()) return flowOf(emptyList())
        val flows = ids.map { sid ->
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "$COL_STUDENT_ATTENDANCE:$cleanOwner:$sid",
                collectionGroup = COL_STUDENT_ATTENDANCE,
                queryProvider = {
                    studentDailyCol
                        .whereEqualTo("ownerId", cleanOwner)
                        .whereEqualTo("studentId", sid)
                        .orderBy("dateIso", Query.Direction.DESCENDING)
                        .limit(90)
                },
                mapper = { snap ->
                    snap.toObjects(
                        StudentDailyAttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            )
        }
        return combine(flows) { lists ->
            lists.flatMap { it }
                .distinctBy { it.id }
                .sortedByDescending { it.dateIso }
        }
    }

    fun observeStudentBusAttendance(
        ownerId: String,
        linkedStudentIds: List<String>
    ): Flow<List<StudentBusAttendanceRecord>> {
        val cleanOwner = ownerId.trim()
        val ids = linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(15)
        if (cleanOwner.isBlank() || ids.isEmpty()) return flowOf(emptyList())
        val flows = ids.map { sid ->
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "$COL_STUDENT_BUS_ATTENDANCE:$cleanOwner:$sid",
                collectionGroup = COL_STUDENT_BUS_ATTENDANCE,
                queryProvider = {
                    studentBusCol
                        .whereEqualTo("ownerId", cleanOwner)
                        .whereEqualTo("studentId", sid)
                        .orderBy("dateIso", Query.Direction.DESCENDING)
                        .limit(90)
                },
                mapper = { snap ->
                    snap.toObjects(
                        StudentBusAttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            )
        }
        return combine(flows) { lists ->
            lists.flatMap { it }
                .distinctBy { it.id }
                .sortedWith(compareByDescending<StudentBusAttendanceRecord> { it.dateIso }.thenByDescending { it.markedAtMillis })
        }
    }

    fun observeBusAttendanceForDate(
        ownerId: String,
        dateIso: String
    ): Flow<List<StudentBusAttendanceRecord>> {
        val cleanOwner = ownerId.trim()
        val cleanDate = dateIso.trim()
        if (cleanOwner.isBlank() || cleanDate.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_STUDENT_BUS_ATTENDANCE:$cleanOwner:date:$cleanDate",
            collectionGroup = COL_STUDENT_BUS_ATTENDANCE,
            ttlMs = FirestoreCachedQueryStore.SHORT_SESSION_TTL_MS,
            queryProvider = {
                studentBusCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .whereEqualTo("dateIso", cleanDate)
            },
            mapper = { snap ->
                snap.toObjects(
                    StudentBusAttendanceRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
        )
    }

    fun observePublishedResultsForLinkedStudents(
        ownerId: String,
        linkedStudentIds: List<String>
    ): Flow<List<PublishedStudentResult>> {
        val cleanOwner = ownerId.trim()
        val ids = linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(15)
        if (cleanOwner.isBlank() || ids.isEmpty()) return flowOf(emptyList())
        val flows = ids.map { sid ->
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "$COL_PUBLISHED_RESULTS:$cleanOwner:$sid",
                collectionGroup = COL_PUBLISHED_RESULTS,
                queryProvider = {
                    publishedResultsCol
                        .whereEqualTo("ownerId", cleanOwner)
                        .whereEqualTo("studentId", sid)
                        .whereEqualTo("published", true)
                        .orderBy("publishedAtMillis", Query.Direction.DESCENDING)
                        .limit(60)
                },
                mapper = { snap ->
                    snap.toObjects(
                        PublishedStudentResult::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.published }
                }
            )
        }
        return combine(flows) { lists ->
            lists.flatMap { it }
                .distinctBy { it.id }
                .sortedWith(compareByDescending<PublishedStudentResult> { it.publishedAtMillis }.thenBy { it.subjectName })
        }
    }

    fun observeFamilyNotifications(
        ownerId: String,
        linkedStudentIds: List<String>
    ): Flow<List<StudentFamilyNotification>> {
        val cleanOwner = ownerId.trim()
        val ids = linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(15)
        if (cleanOwner.isBlank() || ids.isEmpty()) return flowOf(emptyList())
        val flows = ids.map { sid ->
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "$COL_FAMILY_NOTIFICATIONS:$cleanOwner:$sid",
                collectionGroup = COL_FAMILY_NOTIFICATIONS,
                queryProvider = {
                    familyNotifsCol
                        .whereEqualTo("ownerId", cleanOwner)
                        .whereEqualTo("studentId", sid)
                        .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                        .limit(40)
                },
                mapper = { snap ->
                    snap.toObjects(
                        StudentFamilyNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            )
        }
        return combine(flows) { lists ->
            lists.flatMap { it }
                .distinctBy { it.id }
                .sortedByDescending { it.createdAtMillis }
        }
    }

    suspend fun markFamilyNotificationRead(notificationId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(notificationId.isNotBlank())
        FirestoreCacheConfigurator.awaitOfflineSafe(
            familyNotifsCol.document(notificationId).update(
                mapOf(
                    "readByUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )
        FirestoreCachedQueryStore.invalidateCollection(COL_FAMILY_NOTIFICATIONS)
    }

    // =========================================================================
    // 2. STUDENT LEAVE APPLICATIONS & AUTOMATIC APPROVED_LEAVE INTEGRATION
    // =========================================================================

    fun observeLeaveApplications(
        ownerId: String,
        role: StaffRole,
        linkedStudentIds: List<String>,
        teacherClassSections: List<ClassSectionKey>
    ): Flow<List<StudentLeaveApplication>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return when {
            role.isAdminOrPrincipal -> {
                FirestoreCachedQueryStore.observeCachedList(
                    cacheKey = "$COL_LEAVE_APPLICATIONS:$cleanOwner:all",
                    collectionGroup = COL_LEAVE_APPLICATIONS,
                    queryProvider = {
                        leaveAppsCol
                            .whereEqualTo("ownerId", cleanOwner)
                            .orderBy("submittedAtMillis", Query.Direction.DESCENDING)
                            .limit(60)
                    },
                    mapper = { snap ->
                        snap.toObjects(
                            StudentLeaveApplication::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.submittedAtMillis }
                    }
                )
            }
            role.isStudentOrParent -> {
                val ids = linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(15)
                if (ids.isEmpty()) return flowOf(emptyList())
                val flows = ids.map { sid ->
                    FirestoreCachedQueryStore.observeCachedList(
                        cacheKey = "$COL_LEAVE_APPLICATIONS:$cleanOwner:stu:$sid",
                        collectionGroup = COL_LEAVE_APPLICATIONS,
                        queryProvider = {
                            leaveAppsCol
                                .whereEqualTo("ownerId", cleanOwner)
                                .whereEqualTo("studentId", sid)
                                .orderBy("submittedAtMillis", Query.Direction.DESCENDING)
                                .limit(40)
                        },
                        mapper = { snap ->
                            snap.toObjects(
                                StudentLeaveApplication::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                    )
                }
                combine(flows) { lists ->
                    lists.flatMap { it }
                        .distinctBy { it.id }
                        .sortedByDescending { it.submittedAtMillis }
                }
            }
            else -> {
                val scopes = teacherClassSections.distinct().take(20)
                if (scopes.isEmpty()) return flowOf(emptyList())
                val flows = scopes.map { cs ->
                    FirestoreCachedQueryStore.observeCachedList(
                        cacheKey = "$COL_LEAVE_APPLICATIONS:$cleanOwner:sec:${cs.normalizedClass}_${cs.normalizedSection}",
                        collectionGroup = COL_LEAVE_APPLICATIONS,
                        queryProvider = {
                            leaveAppsCol
                                .whereEqualTo("ownerId", cleanOwner)
                                .whereEqualTo("className", cs.normalizedClass)
                                .whereEqualTo("section", cs.normalizedSection)
                                .orderBy("submittedAtMillis", Query.Direction.DESCENDING)
                                .limit(40)
                        },
                        mapper = { snap ->
                            snap.toObjects(
                                StudentLeaveApplication::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                    )
                }
                combine(flows) { lists ->
                    lists.flatMap { it }
                        .distinctBy { it.id }
                        .sortedByDescending { it.submittedAtMillis }
                }
            }
        }
    }

    suspend fun loadLeaveApplicationsPage(
        ownerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 60
    ): FirestoreCachedQueryStore.FirestorePageResult<StudentLeaveApplication> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return FirestoreCachedQueryStore.FirestorePageResult(emptyList())
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "$COL_LEAVE_APPLICATIONS:$cleanOwner:all_page",
            collectionGroup = COL_LEAVE_APPLICATIONS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                leaveAppsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("submittedAtMillis", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            StudentLeaveApplication::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                }
            }
        )
    }

    suspend fun submitLeaveApplication(
        ownerId: String,
        student: Student,
        applicantRole: StaffRole,
        applicantName: String,
        startDateIso: String,
        endDateIso: String,
        reason: String,
        holidayDatesIso: Collection<String>,
        assignedClassTeacherUid: String = "",
        assignedClassTeacherName: String = "",
        attachmentName: String = "",
        attachmentMimeType: String = "",
        attachmentBase64: String = "",
        verifiedLinkedStudentIds: List<String> = emptyList()
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "विद्यालय आईडी आवश्यक है।" }
        require(student.id.isNotBlank()) { "कृपया विद्यार्थी चुनें।" }
        if (applicantRole.isStudentOrParent) {
            require(student.id in verifiedLinkedStudentIds) {
                "अनुमति अस्वीकृत: आप केवल अपने सत्यापित जुड़े विद्यार्थी के लिए अवकाश आवेदन कर सकते हैं।"
            }
        }
        val cleanReason = reason.trim()
        require(cleanReason.length >= 5) { "अवकाश का स्पष्ट कारण दर्ज करना अनिवार्य है (कम से कम 5 अक्षर)।" }

        val breakdown = LeaveAttendanceIntegrationEngine.computeWorkingDays(
            startDateIso = startDateIso,
            endDateIso = endDateIso,
            holidayDatesIso = holidayDatesIso
        )
        require(breakdown.isValid) { breakdown.errorMessage }

        val nowMillis = System.currentTimeMillis()
        val submittedIst = IstDateTimeHelper.formatTimestampIst(nowMillis)
        val leaveId = "lv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val safeAuth = listOf(cleanOwner, uid, assignedClassTeacherUid)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(30)
        val initialAudit = listOf(
            mapOf(
                "action" to "SUBMITTED",
                "actorUid" to uid,
                "actorName" to applicantName.ifBlank { currentUserName() }.take(100),
                "actorRole" to applicantRole.name,
                "remarks" to cleanReason.take(300),
                "timestampMillis" to nowMillis,
                "timestampIst" to submittedIst
            )
        )

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "authorizedUids" to safeAuth,
            "studentId" to student.id,
            "studentName" to student.name.trim().take(120),
            "admissionNo" to student.scholarNo.trim().take(40),
            "className" to student.className.trim().take(20),
            "section" to student.section.trim().ifBlank { "A" }.take(10),
            "applicantUid" to uid,
            "applicantName" to applicantName.ifBlank { currentUserName() }.take(100),
            "applicantRole" to applicantRole.name,
            "startDateIso" to startDateIso.trim(),
            "endDateIso" to endDateIso.trim(),
            "totalCalendarDays" to breakdown.totalCalendarDays,
            "workingDaysList" to breakdown.workingDaysList,
            "totalWorkingDays" to breakdown.totalWorkingDays,
            "reason" to cleanReason.take(600),
            "attachmentName" to attachmentName.trim().take(120),
            "attachmentMimeType" to attachmentMimeType.trim().take(80),
            "attachmentBase64" to attachmentBase64.take(280_000),
            "submittedAtMillis" to nowMillis,
            "submittedDateTimeIst" to submittedIst,
            "status" to LeaveApplicationStatus.PENDING.name,
            "assignedClassTeacherUid" to assignedClassTeacherUid.trim().take(128),
            "assignedClassTeacherName" to assignedClassTeacherName.trim().take(120),
            "reviewedByUid" to "",
            "reviewedByName" to "",
            "reviewedByRole" to "",
            "reviewedAtMillis" to 0L,
            "reviewerRemarks" to "",
            "generatedAttendanceIds" to emptyList<String>(),
            "conflictDates" to emptyList<String>(),
            "conflictDetails" to emptyMap<String, String>(),
            "auditHistory" to initialAudit,
            "timezone" to SCHOOL_TIMEZONE_ID,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(leaveAppsCol.document(leaveId).set(payload))
        FirestoreCachedQueryStore.invalidateCollection(COL_LEAVE_APPLICATIONS)

        // Notify Principal & Assigned Class Teacher using validated AppNotification schema
        val recipients = listOf(cleanOwner, assignedClassTeacherUid)
            .map { it.trim() }
            .filter { it.isNotBlank() && it != uid }
            .distinct()
        val notifOps = recipients.map { targetUid ->
            FirestoreCacheConfigurator.BatchWriteOp.Set(
                ref = appNotifsCol.document("lvreq_${leaveId}_${targetUid.take(10)}"),
                data = mapOf(
                    "ownerId" to cleanOwner,
                    "type" to AppNotificationType.STUDENT_LEAVE_APPLICATION.name,
                    "targetAudience" to if (targetUid == cleanOwner) "ADMIN_PRINCIPAL" else "USER",
                    "targetUid" to targetUid,
                    "title" to "नया अवकाश आवेदन • ${student.name} (${student.className}-${student.section})".take(160),
                    "message" to "${student.name} के लिए ${IstDateTimeHelper.formatDateDdMmYyyyIst(startDateIso)} से ${IstDateTimeHelper.formatDateDdMmYyyyIst(endDateIso)} (${breakdown.totalWorkingDays} कार्यदिवस) का अवकाश आवेदन प्राप्त हुआ। कारण: ${cleanReason.take(140)}".take(1200),
                    "applicantUid" to uid,
                    "applicantName" to student.name.take(120),
                    "applicantEmail" to "",
                    "applicantMobile" to student.mobileNumber.take(20),
                    "applicantDesignation" to "${student.className}-${student.section}".take(80),
                    "applicantSubject" to "",
                    "registrationStatus" to LeaveApplicationStatus.PENDING.name,
                    "actorUid" to uid,
                    "actorName" to applicantName.ifBlank { currentUserName() }.take(120),
                    "readByUids" to emptyList<String>(),
                    "isRead" to false,
                    "createdAtMillis" to nowMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        if (notifOps.isNotEmpty()) {
            runCatching { FirestoreCacheConfigurator.commitBatchedWrites(db, notifOps) }
            FirestoreCachedQueryStore.invalidateCollection("app_notifications")
        }
        leaveId
    }

    /**
     * Approves a student leave application and automatically creates distinct `APPROVED_LEAVE`
     * attendance records for every conflict-free school working day in the range (excluding
     * Sundays & holidays). NEVER silently overwrites pre-existing attendance — flags conflicts
     * for explicit teacher/principal resolution!
     */
    suspend fun approveLeaveApplication(
        leave: StudentLeaveApplication,
        reviewerName: String,
        reviewerRole: StaffRole,
        remarks: String,
        holidayDatesIso: Collection<String>
    ): Result<LeaveApprovalSummary> = runCatching {
        val uid = requireUserId()
        require(!reviewerRole.isStudentOrParent && !reviewerRole.isTransportStaff) {
            "अनुमति अस्वीकृत: केवल कक्षा शिक्षक, प्राचार्य या एडमिन ही अवकाश स्वीकृत कर सकते हैं।"
        }
        require(leave.id.isNotBlank() && leave.ownerId.isNotBlank()) { "अमान्य अवकाश आवेदन।" }

        val targetDays = if (leave.workingDaysList.isNotEmpty()) {
            leave.workingDaysList
        } else {
            LeaveAttendanceIntegrationEngine.computeWorkingDays(
                leave.startDateIso,
                leave.endDateIso,
                holidayDatesIso
            ).workingDaysList
        }

        // Load existing class attendance & per-student mirrors for each working day to detect conflicts
        val existingClassByDate = mutableMapOf<String, AttendanceRecord>()
        val existingDailyByDate = mutableMapOf<String, StudentDailyAttendanceRecord>()
        targetDays.forEach { dateIso ->
            val recId = FirestoreAttendanceRepository.buildRecordId(
                leave.ownerId, dateIso, leave.className, leave.section
            )
            runCatching {
                val snap = FirestoreCacheConfigurator.safeGetDocument(classAttendanceCol.document(recId))
                if (snap != null && snap.exists()) {
                    snap.toObject(AttendanceRecord::class.java)?.let { existingClassByDate[dateIso] = it }
                }
            }
            val dailyId = LeaveAttendanceIntegrationEngine.buildStudentDailyDocId(
                leave.ownerId, leave.studentId, dateIso
            )
            runCatching {
                val snap = FirestoreCacheConfigurator.safeGetDocument(studentDailyCol.document(dailyId))
                if (snap != null && snap.exists()) {
                    snap.toObject(StudentDailyAttendanceRecord::class.java)?.let { existingDailyByDate[dateIso] = it }
                }
            }
        }

        val plan = LeaveAttendanceIntegrationEngine.evaluateLeaveApprovalPlan(
            leave = leave,
            existingClassRecordsByDate = existingClassByDate,
            existingStudentDailyByDate = existingDailyByDate,
            holidayDatesIso = holidayDatesIso
        )

        val nowMillis = System.currentTimeMillis()
        val nowIst = IstDateTimeHelper.formatTimestampIst(nowMillis)
        val cleanReviewer = reviewerName.trim().ifBlank { currentUserName() }.take(100)
        val generatedIds = mutableListOf<String>()

        // Apply APPROVED_LEAVE ONLY on conflict-free working days in batched writes!
        val approvalOps = mutableListOf<FirestoreCacheConfigurator.BatchWriteOp>()
        plan.datesToMarkApprovedLeave.forEach { dateIso ->
            val recId = FirestoreAttendanceRepository.buildRecordId(
                leave.ownerId, dateIso, leave.className, leave.section
            )
            val existingRec = existingClassByDate[dateIso]
            val mergedEntries = LeaveAttendanceIntegrationEngine.applyApprovedLeaveToEntries(
                existingEntries = existingRec?.entries.orEmpty(),
                studentId = leave.studentId
            )
            val counts = FirestoreAttendanceRepository.summarizeCounts(mergedEntries)
            val docRef = classAttendanceCol.document(recId)
            if (existingRec != null) {
                approvalOps.add(
                    FirestoreCacheConfigurator.BatchWriteOp.Update(
                        ref = docRef,
                        fields = mapOf(
                            "totalStudents" to counts.totalStudents,
                            "presentCount" to counts.presentCount,
                            "absentCount" to counts.absentCount,
                            "leaveCount" to counts.leaveCount,
                            "entries" to mergedEntries,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                approvalOps.add(
                    FirestoreCacheConfigurator.BatchWriteOp.Set(
                        ref = docRef,
                        data = FirestoreAttendanceRepository.buildCreatePayload(
                            ownerId = leave.ownerId,
                            authorizedUids = listOf(leave.ownerId, uid).distinct(),
                            dateIso = dateIso,
                            className = leave.className,
                            section = leave.section,
                            counts = counts,
                            entries = mergedEntries,
                            markedByUid = uid,
                            markedByName = cleanReviewer,
                            markedByRole = FirestoreAttendanceRepository.normalizeMarkerRole(reviewerRole)
                        )
                    )
                )
            }

            // Mirror per-student record linked explicitly to leaveApplicationId (NEVER emits absence alert!)
            val dailyId = LeaveAttendanceIntegrationEngine.buildStudentDailyDocId(
                leave.ownerId, leave.studentId, dateIso
            )
            approvalOps.add(
                FirestoreCacheConfigurator.BatchWriteOp.Set(
                    ref = studentDailyCol.document(dailyId),
                    data = mapOf(
                        "ownerId" to leave.ownerId,
                        "studentId" to leave.studentId,
                        "studentName" to leave.studentName,
                        "className" to leave.className,
                        "section" to leave.section,
                        "dateIso" to dateIso,
                        "status" to AttendanceStatus.APPROVED_LEAVE.name,
                        "leaveApplicationId" to leave.id,
                        "markedByUid" to uid,
                        "markedByName" to cleanReviewer,
                        "markedByRole" to reviewerRole.name,
                        "markedAtMillis" to nowMillis,
                        "remark" to "Approved Leave (${leave.reason.take(120)})",
                        "timezone" to SCHOOL_TIMEZONE_ID,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    merge = true
                )
            )
            generatedIds.add(dailyId)
        }
        if (approvalOps.isNotEmpty()) {
            FirestoreCacheConfigurator.commitBatchedWrites(db, approvalOps)
        }

        val allGeneratedIds = (leave.generatedAttendanceIds + generatedIds).distinct()
        val auditEntry = mapOf(
            "action" to "APPROVED",
            "actorUid" to uid,
            "actorName" to cleanReviewer,
            "actorRole" to reviewerRole.name,
            "remarks" to remarks.trim().take(300),
            "markedDatesCount" to plan.datesToMarkApprovedLeave.size,
            "conflictDatesCount" to plan.conflictDates.size,
            "timestampMillis" to nowMillis,
            "timestampIst" to nowIst
        )
        val updatedAudit = (leave.auditHistory + auditEntry).takeLast(50)

        FirestoreCacheConfigurator.awaitOfflineSafe(
            leaveAppsCol.document(leave.id).update(
                mapOf(
                    "status" to LeaveApplicationStatus.APPROVED.name,
                    "reviewedByUid" to uid,
                    "reviewedByName" to cleanReviewer,
                    "reviewedByRole" to reviewerRole.name,
                    "reviewedAtMillis" to nowMillis,
                    "reviewerRemarks" to remarks.trim().take(400),
                    "generatedAttendanceIds" to allGeneratedIds,
                    "conflictDates" to plan.conflictDates,
                    "conflictDetails" to plan.conflictDetailsByDate,
                    "auditHistory" to updatedAudit,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        // Notify student & linked parents
        emitFamilyLeaveNotification(
            leave = leave,
            type = FamilyNotificationType.LEAVE_APPROVED,
            title = "अवकाश स्वीकृत (Leave Approved)",
            message = "${leave.studentName} (${leave.className}-${leave.section}) का ${IstDateTimeHelper.formatDateDdMmYyyyIst(leave.startDateIso)} से ${IstDateTimeHelper.formatDateDdMmYyyyIst(leave.endDateIso)} का अवकाश आवेदन $cleanReviewer द्वारा स्वीकृत किया गया। (${plan.datesToMarkApprovedLeave.size} कार्यदिवस 'स्वीकृत अवकाश' दर्ज।${if (plan.hasConflicts) " ${plan.conflictDates.size} तिथि पर पूर्व उपस्थिति संघर्ष समीक्षा हेतु चिह्नित।" else ""})",
            nowMillis = nowMillis
        )

        appendAuditLog(
            ownerId = leave.ownerId,
            action = AuditLogAction.LEAVE_APPLICATION_DECISION,
            actorUid = uid,
            actorName = cleanReviewer,
            actorRole = reviewerRole,
            targetUid = leave.id,
            targetName = "${leave.studentName} (${leave.className}-${leave.section})",
            details = "Approved leave ${leave.startDateIso}..${leave.endDateIso}: marked=${plan.datesToMarkApprovedLeave.size}, conflicts=${plan.conflictDates.size}"
        )
        FirestoreCachedQueryStore.invalidateCollection(COL_LEAVE_APPLICATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COL_STUDENT_ATTENDANCE)
        FirestoreCachedQueryStore.invalidateCollection(FirestoreAttendanceRepository.COLLECTION_ATTENDANCE_RECORDS)
        FirestoreCachedQueryStore.invalidateCollection(COL_FAMILY_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection("audit_logs")

        LeaveApprovalSummary(
            markedDates = plan.datesToMarkApprovedLeave,
            alreadyLinkedDates = plan.alreadyLinkedDates,
            conflictDates = plan.conflictDates
        )
    }

    suspend fun rejectLeaveApplication(
        leave: StudentLeaveApplication,
        reviewerName: String,
        reviewerRole: StaffRole,
        remarks: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(!reviewerRole.isStudentOrParent && !reviewerRole.isTransportStaff) {
            "अनुमति अस्वीकृत: केवल कक्षा शिक्षक, प्राचार्य या एडमिन ही अवकाश अस्वीकृत कर सकते हैं।"
        }
        val cleanRemarks = remarks.trim()
        require(cleanRemarks.length >= 3) { "अस्वीकृति का कारण दर्ज करना अनिवार्य है।" }

        val nowMillis = System.currentTimeMillis()
        val cleanReviewer = reviewerName.trim().ifBlank { currentUserName() }.take(100)
        val auditEntry = mapOf(
            "action" to "REJECTED",
            "actorUid" to uid,
            "actorName" to cleanReviewer,
            "actorRole" to reviewerRole.name,
            "remarks" to cleanRemarks.take(300),
            "timestampMillis" to nowMillis,
            "timestampIst" to IstDateTimeHelper.formatTimestampIst(nowMillis)
        )

        FirestoreCacheConfigurator.awaitOfflineSafe(
            leaveAppsCol.document(leave.id).update(
                mapOf(
                    "status" to LeaveApplicationStatus.REJECTED.name,
                    "reviewedByUid" to uid,
                    "reviewedByName" to cleanReviewer,
                    "reviewedByRole" to reviewerRole.name,
                    "reviewedAtMillis" to nowMillis,
                    "reviewerRemarks" to cleanRemarks.take(400),
                    "auditHistory" to (leave.auditHistory + auditEntry).takeLast(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        emitFamilyLeaveNotification(
            leave = leave,
            type = FamilyNotificationType.LEAVE_REJECTED,
            title = "अवकाश अस्वीकृत (Leave Rejected)",
            message = "${leave.studentName} का ${IstDateTimeHelper.formatDateDdMmYyyyIst(leave.startDateIso)} से ${IstDateTimeHelper.formatDateDdMmYyyyIst(leave.endDateIso)} का अवकाश आवेदन अस्वीकृत किया गया। टिप्पणी: $cleanRemarks",
            nowMillis = nowMillis
        )

        appendAuditLog(
            ownerId = leave.ownerId,
            action = AuditLogAction.LEAVE_APPLICATION_DECISION,
            actorUid = uid,
            actorName = cleanReviewer,
            actorRole = reviewerRole,
            targetUid = leave.id,
            targetName = "${leave.studentName} (${leave.className}-${leave.section})",
            details = "Rejected leave ${leave.startDateIso}..${leave.endDateIso}: $cleanRemarks"
        )
        FirestoreCachedQueryStore.invalidateCollection(COL_LEAVE_APPLICATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COL_FAMILY_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection("audit_logs")
    }

    /**
     * Explicit conflict resolution for a date where attendance already existed before leave approval.
     * Supports keeping existing attendance OR explicitly replacing it with `APPROVED_LEAVE`
     * (superseding any prior `ABSENT` alert and recording full audit history).
     */
    suspend fun resolveLeaveConflictDate(
        leave: StudentLeaveApplication,
        dateIso: String,
        replaceWithApprovedLeave: Boolean,
        reason: String,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(!actorRole.isStudentOrParent && !actorRole.isTransportStaff) {
            "केवल प्राधिकृत शिक्षक/प्राचार्य ही संघर्ष समाधान कर सकते हैं।"
        }
        val cleanReason = reason.trim().ifBlank {
            if (replaceWithApprovedLeave) "Authorized replacement with Approved Leave" else "Kept existing attendance"
        }
        val nowMillis = System.currentTimeMillis()
        val cleanActor = actorName.trim().ifBlank { currentUserName() }.take(100)
        val updatedGeneratedIds = leave.generatedAttendanceIds.toMutableList()

        if (replaceWithApprovedLeave) {
            val recId = FirestoreAttendanceRepository.buildRecordId(
                leave.ownerId, dateIso, leave.className, leave.section
            )
            val snap = FirestoreCacheConfigurator.safeGetDocument(classAttendanceCol.document(recId))
            val existingRec = if (snap != null && snap.exists()) snap.toObject(AttendanceRecord::class.java) else null
            val previousEntries = existingRec?.entries.orEmpty()
            val merged = LeaveAttendanceIntegrationEngine.applyApprovedLeaveToEntries(previousEntries, leave.studentId)
            val counts = FirestoreAttendanceRepository.summarizeCounts(merged)
            if (existingRec != null) {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    classAttendanceCol.document(recId).update(
                        mapOf(
                            "totalStudents" to counts.totalStudents,
                            "presentCount" to counts.presentCount,
                            "absentCount" to counts.absentCount,
                            "leaveCount" to counts.leaveCount,
                            "entries" to merged,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            // Mirror + supersede any prior ABSENT notification automatically
            FirestoreAttendanceRepository.syncStudentAttendanceMirrorsAndAbsenceAlerts(
                db = db,
                ownerId = leave.ownerId,
                dateIso = dateIso,
                className = leave.className,
                section = leave.section,
                previousEntries = previousEntries,
                newEntries = mapOf(leave.studentId to AttendanceStatus.APPROVED_LEAVE.name),
                markedByUid = uid,
                markedByName = cleanActor,
                markedByRole = actorRole,
                nowMillis = nowMillis,
                leaveApplicationIdByStudent = mapOf(leave.studentId to leave.id),
                remarkByStudent = mapOf(leave.studentId to "Conflict resolved to Approved Leave: $cleanReason")
            )
            val dailyId = LeaveAttendanceIntegrationEngine.buildStudentDailyDocId(leave.ownerId, leave.studentId, dateIso)
            if (dailyId !in updatedGeneratedIds) updatedGeneratedIds.add(dailyId)
        }

        val remainingConflicts = leave.conflictDates.filterNot { it == dateIso }
        val remainingDetails = leave.conflictDetails.filterKeys { it != dateIso }
        val auditEntry = mapOf(
            "action" to if (replaceWithApprovedLeave) "CONFLICT_REPLACED_WITH_APPROVED_LEAVE" else "CONFLICT_KEPT_EXISTING",
            "dateIso" to dateIso,
            "actorUid" to uid,
            "actorName" to cleanActor,
            "actorRole" to actorRole.name,
            "remarks" to cleanReason.take(300),
            "timestampMillis" to nowMillis,
            "timestampIst" to IstDateTimeHelper.formatTimestampIst(nowMillis)
        )

        FirestoreCacheConfigurator.awaitOfflineSafe(
            leaveAppsCol.document(leave.id).update(
                mapOf(
                    "generatedAttendanceIds" to updatedGeneratedIds,
                    "conflictDates" to remainingConflicts,
                    "conflictDetails" to remainingDetails,
                    "auditHistory" to (leave.auditHistory + auditEntry).takeLast(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        appendAuditLog(
            ownerId = leave.ownerId,
            action = AuditLogAction.LEAVE_ATTENDANCE_UPDATED,
            actorUid = uid,
            actorName = cleanActor,
            actorRole = actorRole,
            targetUid = leave.id,
            targetName = "${leave.studentName} ($dateIso)",
            details = "Resolved conflict on $dateIso (replace=$replaceWithApprovedLeave): $cleanReason"
        )
        FirestoreCachedQueryStore.invalidateCollection(COL_LEAVE_APPLICATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COL_STUDENT_ATTENDANCE)
        FirestoreCachedQueryStore.invalidateCollection(FirestoreAttendanceRepository.COLLECTION_ATTENDANCE_RECORDS)
        FirestoreCachedQueryStore.invalidateCollection(COL_FAMILY_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection("audit_logs")
    }

    /**
     * Cancels an approved leave through an authorized workflow, reverting ONLY linked
     * `APPROVED_LEAVE` attendance entries (preserving any `PRESENT`/`ABSENT` days) with audit log.
     */
    suspend fun cancelApprovedLeave(
        leave: StudentLeaveApplication,
        reason: String,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(!actorRole.isStudentOrParent && !actorRole.isTransportStaff) {
            "स्वीकृत अवकाश केवल प्राधिकृत कक्षा शिक्षक या प्राचार्य/एडमिन द्वारा रद्द किया जा सकता है।"
        }
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) { "रद्द करने का कारण दर्ज करना अनिवार्य है।" }

        val nowMillis = System.currentTimeMillis()
        val cleanActor = actorName.trim().ifBlank { currentUserName() }.take(100)

        // Revert linked APPROVED_LEAVE entries only via batched write
        val revertOps = mutableListOf<FirestoreCacheConfigurator.BatchWriteOp>()
        leave.workingDaysList.forEach { dateIso ->
            val dailyId = LeaveAttendanceIntegrationEngine.buildStudentDailyDocId(
                leave.ownerId, leave.studentId, dateIso
            )
            val dailySnap = FirestoreCacheConfigurator.safeGetDocument(studentDailyCol.document(dailyId))
            val linkedLeaveId = dailySnap?.getString("leaveApplicationId").orEmpty()
            val dailyStatus = dailySnap?.getString("status").orEmpty()
            if (dailySnap != null && dailySnap.exists() &&
                linkedLeaveId == leave.id &&
                dailyStatus == AttendanceStatus.APPROVED_LEAVE.name
            ) {
                revertOps.add(FirestoreCacheConfigurator.BatchWriteOp.Delete(studentDailyCol.document(dailyId)))
                val recId = FirestoreAttendanceRepository.buildRecordId(
                    leave.ownerId, dateIso, leave.className, leave.section
                )
                runCatching {
                    val recSnap = FirestoreCacheConfigurator.safeGetDocument(classAttendanceCol.document(recId))
                    val rec = if (recSnap != null && recSnap.exists()) recSnap.toObject(AttendanceRecord::class.java) else null
                    if (rec != null) {
                        val reverted = LeaveAttendanceIntegrationEngine.revertApprovedLeaveFromEntries(
                            rec.entries, leave.studentId
                        )
                        val counts = FirestoreAttendanceRepository.summarizeCounts(reverted)
                        revertOps.add(
                            FirestoreCacheConfigurator.BatchWriteOp.Update(
                                ref = classAttendanceCol.document(recId),
                                fields = mapOf(
                                    "totalStudents" to counts.totalStudents,
                                    "presentCount" to counts.presentCount,
                                    "absentCount" to counts.absentCount,
                                    "leaveCount" to counts.leaveCount,
                                    "entries" to reverted,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                    }
                }
            }
        }
        if (revertOps.isNotEmpty()) {
            runCatching { FirestoreCacheConfigurator.commitBatchedWrites(db, revertOps) }
        }

        val auditEntry = mapOf(
            "action" to "CANCELLED",
            "actorUid" to uid,
            "actorName" to cleanActor,
            "actorRole" to actorRole.name,
            "remarks" to cleanReason.take(300),
            "timestampMillis" to nowMillis,
            "timestampIst" to IstDateTimeHelper.formatTimestampIst(nowMillis)
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(
            leaveAppsCol.document(leave.id).update(
                mapOf(
                    "status" to LeaveApplicationStatus.CANCELLED.name,
                    "reviewerRemarks" to cleanReason.take(400),
                    "conflictDates" to emptyList<String>(),
                    "conflictDetails" to emptyMap<String, String>(),
                    "auditHistory" to (leave.auditHistory + auditEntry).takeLast(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        emitFamilyLeaveNotification(
            leave = leave,
            type = FamilyNotificationType.LEAVE_CANCELLED,
            title = "स्वीकृत अवकाश रद्द (Approved Leave Cancelled)",
            message = "${leave.studentName} का ${IstDateTimeHelper.formatDateDdMmYyyyIst(leave.startDateIso)} से ${IstDateTimeHelper.formatDateDdMmYyyyIst(leave.endDateIso)} का स्वीकृत अवकाश रद्द किया गया। कारण: $cleanReason",
            nowMillis = nowMillis
        )

        appendAuditLog(
            ownerId = leave.ownerId,
            action = AuditLogAction.LEAVE_ATTENDANCE_UPDATED,
            actorUid = uid,
            actorName = cleanActor,
            actorRole = actorRole,
            targetUid = leave.id,
            targetName = "${leave.studentName} (${leave.className}-${leave.section})",
            details = "Cancelled approved leave & reverted linked APPROVED_LEAVE attendance: $cleanReason"
        )
        FirestoreCachedQueryStore.invalidateCollection(COL_LEAVE_APPLICATIONS)
        FirestoreCachedQueryStore.invalidateCollection(COL_STUDENT_ATTENDANCE)
        FirestoreCachedQueryStore.invalidateCollection(FirestoreAttendanceRepository.COLLECTION_ATTENDANCE_RECORDS)
        FirestoreCachedQueryStore.invalidateCollection(COL_FAMILY_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection("audit_logs")
    }

    private suspend fun emitFamilyLeaveNotification(
        leave: StudentLeaveApplication,
        type: FamilyNotificationType,
        title: String,
        message: String,
        nowMillis: Long
    ) {
        val studentSnap = FirestoreCacheConfigurator.safeGetDocument(db.collection("students").document(leave.studentId))
        val stu = studentSnap?.toObject(Student::class.java)
        val recipients = buildList {
            if (leave.applicantUid.isNotBlank()) add(leave.applicantUid)
            stu?.linkedParentUids?.forEach { if (it.isNotBlank()) add(it.trim()) }
            stu?.linkedStudentUid?.takeIf { it.isNotBlank() }?.let { add(it.trim()) }
        }.distinct().take(20)
        val docId = "lvnotif_${leave.id}_${type.name.lowercase()}".take(120)
        runCatching {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                familyNotifsCol.document(docId).set(
                    mapOf(
                        "ownerId" to leave.ownerId,
                        "studentId" to leave.studentId,
                        "studentName" to leave.studentName,
                        "className" to leave.className,
                        "section" to leave.section,
                        "dateIso" to leave.startDateIso,
                        "eventType" to type.name,
                        "title" to title.take(180),
                        "message" to message.take(800),
                        "attendanceStatus" to if (type == FamilyNotificationType.LEAVE_APPROVED) AttendanceStatus.APPROVED_LEAVE.name else "",
                        "supersededStatus" to "",
                        "recipientUids" to recipients,
                        "readByUids" to emptyList<String>(),
                        "timezone" to SCHOOL_TIMEZONE_ID,
                        "dateTimeIst" to IstDateTimeHelper.formatTimestampIst(nowMillis),
                        "createdAtMillis" to nowMillis,
                        "updatedAtMillis" to nowMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
            )
        }
    }

    // =========================================================================
    // 3. SPECIAL BUS CROSS-ROUTE REQUESTS & SINGLE-TRIP ATTENDANCE MARKING
    // =========================================================================

    fun observeCrossRouteRequests(
        ownerId: String,
        role: StaffRole,
        currentUid: String,
        assignedRouteIds: List<String>,
        linkedStudentIds: List<String>
    ): Flow<List<BusCrossRouteRequest>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return when {
            role.isAdminOrPrincipal -> {
                FirestoreCachedQueryStore.observeCachedList(
                    cacheKey = "$COL_CROSS_ROUTE_REQUESTS:$cleanOwner:all",
                    collectionGroup = COL_CROSS_ROUTE_REQUESTS,
                    queryProvider = {
                        crossRouteCol
                            .whereEqualTo("ownerId", cleanOwner)
                            .orderBy("dateIso", Query.Direction.DESCENDING)
                            .limit(60)
                    },
                    mapper = { snap ->
                        snap.toObjects(
                            BusCrossRouteRequest::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.requestedAtMillis }
                    }
                )
            }
            role.isStudentOrParent -> {
                val ids = linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(15)
                if (ids.isEmpty()) return flowOf(emptyList())
                val flows = ids.map { sid ->
                    FirestoreCachedQueryStore.observeCachedList(
                        cacheKey = "$COL_CROSS_ROUTE_REQUESTS:$cleanOwner:stu:$sid",
                        collectionGroup = COL_CROSS_ROUTE_REQUESTS,
                        queryProvider = {
                            crossRouteCol
                                .whereEqualTo("ownerId", cleanOwner)
                                .whereEqualTo("studentId", sid)
                        },
                        mapper = { snap ->
                            snap.toObjects(
                                BusCrossRouteRequest::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                    )
                }
                combine(flows) { lists ->
                    lists.flatMap { it }.distinctBy { it.id }.sortedByDescending { it.requestedAtMillis }
                }
            }
            role.isTransportStaff -> {
                val routeFlows = assignedRouteIds.filter { it.isNotBlank() }.distinct().take(10).map { rid ->
                    FirestoreCachedQueryStore.observeCachedList(
                        cacheKey = "$COL_CROSS_ROUTE_REQUESTS:$cleanOwner:route:$rid",
                        collectionGroup = COL_CROSS_ROUTE_REQUESTS,
                        queryProvider = {
                            crossRouteCol
                                .whereEqualTo("ownerId", cleanOwner)
                                .whereEqualTo("requestedBusRouteId", rid)
                        },
                        mapper = { snap ->
                            snap.toObjects(
                                BusCrossRouteRequest::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                    )
                }
                val ownFlow = FirestoreCachedQueryStore.observeCachedList(
                    cacheKey = "$COL_CROSS_ROUTE_REQUESTS:$cleanOwner:reqBy:${currentUid.trim()}",
                    collectionGroup = COL_CROSS_ROUTE_REQUESTS,
                    queryProvider = {
                        crossRouteCol
                            .whereEqualTo("ownerId", cleanOwner)
                            .whereEqualTo("requestedByUid", currentUid)
                    },
                    mapper = { snap ->
                        snap.toObjects(
                            BusCrossRouteRequest::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                )

                combine(routeFlows + ownFlow) { lists ->
                    lists.flatMap { it }.distinctBy { it.id }.sortedByDescending { it.requestedAtMillis }
                }
            }
            else -> flowOf(emptyList())
        }
    }

    suspend fun submitCrossRouteRequest(
        ownerId: String,
        student: Student,
        requestedRoute: BusRoute,
        tripType: BusTripType,
        dateIso: String,
        reason: String,
        requesterName: String,
        requesterRole: StaffRole
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        val validationError = BusCrossRouteAndDuplicateEngine.validateCrossRouteRequestInput(
            student = student,
            requestedRoute = requestedRoute,
            dateIso = dateIso,
            reason = reason
        )
        require(validationError == null) { validationError ?: "अमान्य अनुरोध विवरण।" }

        val nowMillis = System.currentTimeMillis()
        val reqId = "cr_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val safeAuth = listOf(cleanOwner, uid).distinct()
        val cleanRequester = requesterName.trim().ifBlank { currentUserName() }.take(100)

        FirestoreCacheConfigurator.awaitOfflineSafe(
            crossRouteCol.document(reqId).set(
                mapOf(
                    "ownerId" to cleanOwner,
                    "authorizedUids" to safeAuth,
                    "studentId" to student.id,
                    "studentName" to student.name.trim().take(120),
                    "admissionNo" to student.scholarNo.trim().take(40),
                    "className" to student.className.trim().take(20),
                    "section" to student.section.trim().ifBlank { "A" }.take(10),
                    "assignedBusRouteNo" to student.busRouteNo.trim().take(40),
                    "requestedBusRouteId" to requestedRoute.id.trim().take(120),
                    "requestedBusRouteNo" to requestedRoute.routeNo.trim().take(40),
                    "requestedBusNumber" to requestedRoute.busNumber.trim().take(40),
                    "tripType" to tripType.name,
                    "dateIso" to dateIso.trim(),
                    "reason" to reason.trim().take(400),
                    "requestedByUid" to uid,
                    "requestedByName" to cleanRequester,
                    "requestedByRole" to requesterRole.name,
                    "requestedAtMillis" to nowMillis,
                    "status" to CrossRouteRequestStatus.PENDING.name,
                    "reviewedByUid" to "",
                    "reviewedByName" to "",
                    "reviewedAtMillis" to 0L,
                    "reviewerRemarks" to "",
                    "usedAtMillis" to 0L,
                    "usedAttendanceDocId" to "",
                    "timezone" to SCHOOL_TIMEZONE_ID,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        // Alert Principal/Admin immediately for approval using validated AppNotification schema
        runCatching {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                appNotifsCol.document("crreq_${reqId}_${cleanOwner.take(10)}").set(
                    mapOf(
                        "ownerId" to cleanOwner,
                        "type" to AppNotificationType.BUS_CROSS_ROUTE_REQUEST.name,
                        "targetAudience" to "ADMIN_PRINCIPAL",
                        "targetUid" to cleanOwner,
                        "title" to "विशेष अन्य-रूट बस अनुरोध • ${student.name}".take(160),
                        "message" to "$cleanRequester (${requesterRole.hindiLabel}) ने ${student.name} (${student.className}-${student.section}) हेतु बस ${requestedRoute.busNumber} (${requestedRoute.routeNo}) पर ${tripType.hindiLabel} के लिए अनुमति मांगी है। कारण: ${reason.trim().take(160)}".take(1200),
                        "applicantUid" to uid,
                        "applicantName" to student.name.take(120),
                        "applicantEmail" to "",
                        "applicantMobile" to student.mobileNumber.take(20),
                        "applicantDesignation" to requestedRoute.routeNo.take(80),
                        "applicantSubject" to tripType.name.take(80),
                        "registrationStatus" to CrossRouteRequestStatus.PENDING.name,
                        "actorUid" to uid,
                        "actorName" to cleanRequester.take(120),
                        "readByUids" to emptyList<String>(),
                        "isRead" to false,
                        "createdAtMillis" to nowMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
        }
        FirestoreCachedQueryStore.invalidateCollection(COL_CROSS_ROUTE_REQUESTS)
        FirestoreCachedQueryStore.invalidateCollection("app_notifications")

        reqId
    }

    suspend fun reviewCrossRouteRequest(
        request: BusCrossRouteRequest,
        approve: Boolean,
        remarks: String,
        reviewerName: String,
        reviewerRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(reviewerRole.isAdminOrPrincipal) {
            "अन्य रूट बस अनुमति केवल प्राचार्य या एडमिन द्वारा ही स्वीकृत/अस्वीकृत की जा सकती है।"
        }
        val cleanRemarks = remarks.trim()
        if (!approve) {
            require(cleanRemarks.length >= 3) { "अस्वीकृति का कारण दर्ज करना अनिवार्य है।" }
        }
        val nowMillis = System.currentTimeMillis()
        val cleanReviewer = reviewerName.trim().ifBlank { currentUserName() }.take(100)
        val newStatus = if (approve) CrossRouteRequestStatus.APPROVED else CrossRouteRequestStatus.REJECTED

        FirestoreCacheConfigurator.awaitOfflineSafe(
            crossRouteCol.document(request.id).update(
                mapOf(
                    "status" to newStatus.name,
                    "reviewedByUid" to uid,
                    "reviewedByName" to cleanReviewer,
                    "reviewedAtMillis" to nowMillis,
                    "reviewerRemarks" to cleanRemarks.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        // Notify requesting driver/conductor using validated AppNotification schema
        if (request.requestedByUid.isNotBlank()) {
            runCatching {
                FirestoreCacheConfigurator.awaitOfflineSafe(
                    appNotifsCol.document("crdec_${request.id}_${newStatus.name.lowercase()}").set(
                        mapOf(
                            "ownerId" to request.ownerId,
                            "type" to AppNotificationType.BUS_CROSS_ROUTE_REQUEST.name,
                            "targetAudience" to "USER",
                            "targetUid" to request.requestedByUid,
                            "title" to (if (approve) "विशेष बस अनुमति स्वीकृत (एकल यात्रा)" else "विशेष बस अनुरोध अस्वीकृत").take(160),
                            "message" to "${request.studentName} (${request.requestedBusRouteNo} • ${request.tripTypeEnum.hindiLabel}) हेतु आपका अनुरोध $cleanReviewer द्वारा ${newStatus.hindiLabel} किया गया। ${if (cleanRemarks.isNotBlank()) "टिप्पणी: $cleanRemarks" else ""}".take(1200),
                            "applicantUid" to request.requestedByUid,
                            "applicantName" to request.studentName.take(120),
                            "applicantEmail" to "",
                            "applicantMobile" to "",
                            "applicantDesignation" to request.requestedBusRouteNo.take(80),
                            "applicantSubject" to request.tripType.take(80),
                            "registrationStatus" to newStatus.name,
                            "actorUid" to uid,
                            "actorName" to cleanReviewer.take(120),
                            "readByUids" to emptyList<String>(),
                            "isRead" to false,
                            "createdAtMillis" to nowMillis,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
        }

        appendAuditLog(
            ownerId = request.ownerId,
            action = AuditLogAction.BUS_CROSS_ROUTE_DECISION,
            actorUid = uid,
            actorName = cleanReviewer,
            actorRole = reviewerRole,
            targetUid = request.id,
            targetName = "${request.studentName} -> ${request.requestedBusRouteNo}",
            details = "${newStatus.name} cross-route request for ${request.dateIso} (${request.tripType}): reason='${request.reason}', remarks='$cleanRemarks'"
        )
        FirestoreCachedQueryStore.invalidateCollection(COL_CROSS_ROUTE_REQUESTS)
        FirestoreCachedQueryStore.invalidateCollection("app_notifications")
        FirestoreCachedQueryStore.invalidateCollection("audit_logs")
    }

    /**
     * Marks attendance for a Principal-approved cross-route single trip.
     * - Enforces request is APPROVED, matches date/trip/route, and has NOT already been USED.
     * - Enforces duplicate prevention (blocks overwriting if student already marked by another bus/user).
     * - Atomically writes per-student bus attendance record AND transitions request to `USED`
     *   so temporary authorization expires immediately after that single trip!
     */
    suspend fun markApprovedCrossRouteAttendance(
        request: BusCrossRouteRequest,
        boardingStatus: BusBoardingStatus,
        markerName: String,
        markerRole: StaffRole
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val todayIst = IstDateTimeHelper.todayIsoIst()
        require(request.statusEnum == CrossRouteRequestStatus.APPROVED && request.usedAtMillis == 0L) {
            "यह विशेष अनुमति अभी स्वीकृत नहीं है या पहले ही उपयोग/समाप्त हो चुकी है।"
        }
        require(request.dateIso >= todayIst || markerRole.isAdminOrPrincipal) {
            "इस विशेष अनुमति की तिथि (${request.dateIso}) समाप्त हो चुकी है।"
        }

        val eventCode = request.tripTypeEnum.eventCode
        val stuBusDocId = BusCrossRouteAndDuplicateEngine.buildStudentBusDocId(
            ownerId = request.ownerId,
            studentId = request.studentId,
            dateIso = request.dateIso,
            eventCode = eventCode
        )
        val existingSnap = FirestoreCacheConfigurator.safeGetDocument(studentBusCol.document(stuBusDocId))
        if (existingSnap != null && existingSnap.exists()) {
            val existingRec = existingSnap.toObject(StudentBusAttendanceRecord::class.java)
            val dupCheck = BusCrossRouteAndDuplicateEngine.checkExistingBusAttendanceConflict(
                existingRecord = existingRec,
                targetRouteId = request.requestedBusRouteId,
                targetRouteNo = request.requestedBusRouteNo,
                actorRole = markerRole
            )
            if (dupCheck.hasConflict && !markerRole.isAdminOrPrincipal) {
                throw SecurityException(dupCheck.provenanceSummary)
            }
        }

        val nowMillis = System.currentTimeMillis()
        val cleanMarker = markerName.trim().ifBlank { currentUserName() }.take(100)
        val timeLabel = IstDateTimeHelper.formatTime12HrIst(nowMillis)

        val batch = db.batch()
        batch.set(
            studentBusCol.document(stuBusDocId),
            mapOf(
                "ownerId" to request.ownerId,
                "studentId" to request.studentId,
                "studentName" to request.studentName,
                "className" to request.className,
                "section" to request.section,
                "dateIso" to request.dateIso,
                "tripType" to request.tripType,
                "eventCode" to eventCode,
                "status" to boardingStatus.name,
                "busRouteId" to request.requestedBusRouteId,
                "busRouteNo" to request.requestedBusRouteNo,
                "busNumber" to request.requestedBusNumber,
                "markedByUid" to uid,
                "markedByName" to cleanMarker,
                "markedByRole" to markerRole.name,
                "markedAtMillis" to nowMillis,
                "markedTimeLabel" to timeLabel,
                "reason" to "Cross-Route Approved: ${request.reason}".take(300),
                "crossRoute" to true,
                "crossRouteRequestId" to request.id,
                "correctedByUid" to "",
                "correctedByName" to "",
                "correctionReason" to "",
                "timezone" to SCHOOL_TIMEZONE_ID,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        batch.update(
            crossRouteCol.document(request.id),
            mapOf(
                "status" to CrossRouteRequestStatus.USED.name,
                "usedAtMillis" to nowMillis,
                "usedAttendanceDocId" to stuBusDocId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(batch.commit())

        appendAuditLog(
            ownerId = request.ownerId,
            action = AuditLogAction.BUS_CROSS_ROUTE_DECISION,
            actorUid = uid,
            actorName = cleanMarker,
            actorRole = markerRole,
            targetUid = stuBusDocId,
            targetName = "${request.studentName} (${request.requestedBusRouteNo})",
            details = "Marked approved cross-route attendance (${boardingStatus.name}) and expired single-trip permission ${request.id}"
        )
        FirestoreCachedQueryStore.invalidateCollection(COL_STUDENT_BUS_ATTENDANCE)
        FirestoreCachedQueryStore.invalidateCollection(COL_CROSS_ROUTE_REQUESTS)
        FirestoreCachedQueryStore.invalidateCollection("audit_logs")

        stuBusDocId
    }

    // =========================================================================
    // 4. VERIFIED PARENT / STUDENT LINKING (PRINCIPAL / ADMIN ONLY)
    // =========================================================================

    suspend fun updateVerifiedParentStudentLinks(
        ownerId: String,
        targetUid: String,
        targetName: String,
        targetEmail: String,
        targetRole: StaffRole,
        linkedStudentIds: List<String>,
        previousLinkedStudentIds: List<String>,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(actorRole.isAdminOrPrincipal) {
            "माता-पिता/विद्यार्थी लिंकिंग केवल प्राचार्य या एडमिन ही कर सकते हैं।"
        }
        val cleanIds = if (targetRole == StaffRole.STUDENT) {
            linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(1)
        } else {
            linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(15)
        }
        authRoleService.updateVerifiedLinkedStudents(
            ownerId = ownerId,
            targetUid = targetUid,
            targetEmail = targetEmail,
            targetDisplayName = targetName,
            targetRole = targetRole,
            linkedStudentIds = cleanIds,
            previousStudentIds = previousLinkedStudentIds,
            actorName = actorName.ifBlank { currentUserName() }
        ).getOrThrow()

        appendAuditLog(
            ownerId = ownerId,
            action = AuditLogAction.PARENT_STUDENT_LINKED,
            actorUid = uid,
            actorName = actorName.ifBlank { currentUserName() },
            actorRole = actorRole,
            targetUid = targetUid,
            targetName = targetName.ifBlank { targetEmail },
            details = "Updated verified linkedStudentIds for ${targetRole.name}: ${cleanIds.joinToString(",")}"
        )
        FirestoreCachedQueryStore.invalidateCollection("students")
        FirestoreCachedQueryStore.invalidateCollection("audit_logs")
    }

    private suspend fun appendAuditLog(
        ownerId: String,
        action: AuditLogAction,
        actorUid: String,
        actorName: String,
        actorRole: StaffRole,
        targetUid: String,
        targetName: String,
        details: String
    ) {
        val logId = "aud_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        runCatching {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                auditLogsCol.document(logId).set(
                    mapOf(
                        "ownerId" to ownerId.trim(),
                        "action" to action.name,
                        "actorUid" to actorUid.trim(),
                        "actorName" to actorName.trim().take(120),
                        "actorRole" to actorRole.name,
                        "targetUid" to targetUid.trim().take(128),
                        "targetName" to targetName.trim().take(120),
                        "targetEmail" to "",
                        "details" to details.trim().take(500),
                        "timestampMillis" to System.currentTimeMillis(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            )
        }
    }

    companion object {
        const val COL_STUDENT_ATTENDANCE = "student_attendance_records"
        const val COL_STUDENT_BUS_ATTENDANCE = "student_bus_attendance_records"
        const val COL_PUBLISHED_RESULTS = "published_student_results"
        const val COL_LEAVE_APPLICATIONS = "student_leave_applications"
        const val COL_FAMILY_NOTIFICATIONS = "student_family_notifications"
        const val COL_CROSS_ROUTE_REQUESTS = "bus_cross_route_requests"
    }
}

data class LeaveApprovalSummary(
    val markedDates: List<String>,
    val alreadyLinkedDates: List<String>,
    val conflictDates: List<String>
)
