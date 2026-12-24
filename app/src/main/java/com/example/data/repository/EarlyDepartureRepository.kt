package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.model.AttendanceStatus
import com.example.data.model.AuditLogAction
import com.example.data.model.CollectorRelationship
import com.example.data.model.EarlyDepartureReason
import com.example.data.model.EarlyDepartureStatus
import com.example.data.model.FamilyNotificationType
import com.example.data.model.HandoverVerificationStatus
import com.example.data.model.SCHOOL_TIMEZONE_ID
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentEarlyDepartureRecord
import com.example.util.ClassSectionKey
import com.example.util.DailyAttendanceRegisterEngine
import com.example.util.EarlyDepartureEngine
import com.example.util.IstDateTimeHelper
import com.google.firebase.auth.FirebaseAuth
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
 * Firestore repository for Student Early Departure & Return Tracking (`student_early_departures`).
 *
 * CRITICAL GUARANTEES:
 * 1. NEVER modifies or overwrites the student's `PRESENT` attendance status in
 *    `attendance_records` or `student_attendance_records`.
 * 2. Enforces strict role-scoped Firestore queries (Parent/Student per verified linked child,
 *    Class Teacher per assigned class-section, Wing In-Charge per assigned class-sections,
 *    Principal/Admin/VP school-wide, Bus Crew empty).
 * 3. Every handover, Principal approval, return, and audited Admin correction records an
 *    immutable entry in `auditTrail` AND `audit_logs`.
 * 4. Sends real in-app parent notifications in `student_family_notifications` upon completed
 *    departure and return (never fabricates SMS/WhatsApp delivery).
 */
class EarlyDepartureRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private val departuresCol get() = db.collection(COL_EARLY_DEPARTURES)
    private val familyNotifsCol get() = db.collection(FamilyPrivacyWorkflowRepository.COL_FAMILY_NOTIFICATIONS)
    private val auditLogsCol get() = db.collection("audit_logs")

    private fun currentUid(): String = auth.currentUser?.uid.orEmpty()
    private fun currentUserName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email?.substringBefore("@")
            ?: "School Staff"

    private fun isExecutiveAdmin(role: StaffRole): Boolean =
        role == StaffRole.SUPER_ADMIN || role == StaffRole.ADMIN || role == StaffRole.PRINCIPAL

    /**
     * Real-time, role-scoped observer of `student_early_departures`.
     * Matches every Firestore security rule predicate so no query fails with PERMISSION_DENIED.
     */
    fun observeEarlyDepartures(
        ownerId: String,
        role: StaffRole,
        linkedStudentIds: List<String>,
        teacherClassSections: List<ClassSectionKey>,
        wingClassSections: List<ClassSectionKey>,
        wingHasSchoolWideReports: Boolean
    ): Flow<List<StudentEarlyDepartureRecord>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())

        return when {
            role.isTransportCrew -> flowOf(emptyList())

            role.isAdminOrPrincipal || (role == StaffRole.WING_INCHARGE && wingHasSchoolWideReports) -> {
                FirestoreCachedQueryStore.observeCachedList(
                    cacheKey = "$COL_EARLY_DEPARTURES:$cleanOwner:all",
                    collectionGroup = COL_EARLY_DEPARTURES,
                    queryProvider = {
                        departuresCol
                            .whereEqualTo("ownerId", cleanOwner)
                            .orderBy("dateIso", Query.Direction.DESCENDING)
                            .orderBy("departureTimeMillis", Query.Direction.DESCENDING)
                            .limit(60)
                    },
                    mapper = { snap ->
                        snap.toObjects(
                            StudentEarlyDepartureRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedWith(
                            compareByDescending<StudentEarlyDepartureRecord> { it.dateIso }
                                .thenByDescending { it.departureTimeMillis }
                        )
                    }
                )
            }

            role.isStudentOrParent -> {
                val ids = linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
                if (ids.isEmpty()) return flowOf(emptyList())
                val perChildFlows = ids.map { sid ->
                    FirestoreCachedQueryStore.observeCachedList(
                        cacheKey = "$COL_EARLY_DEPARTURES:$cleanOwner:stu:$sid",
                        collectionGroup = COL_EARLY_DEPARTURES,
                        queryProvider = {
                            departuresCol
                                .whereEqualTo("ownerId", cleanOwner)
                                .whereEqualTo("studentId", sid)
                                .orderBy("dateIso", Query.Direction.DESCENDING)
                                .orderBy("departureTimeMillis", Query.Direction.DESCENDING)
                                .limit(40)
                        },
                        mapper = { snap ->
                            snap.toObjects(
                                StudentEarlyDepartureRecord::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                    )
                }
                combine(perChildFlows) { lists ->
                    lists.flatMap { it }
                        .distinctBy { it.id }
                        .sortedWith(
                            compareByDescending<StudentEarlyDepartureRecord> { it.dateIso }
                                .thenByDescending { it.departureTimeMillis }
                        )
                }
            }

            role == StaffRole.WING_INCHARGE -> {
                val sections = wingClassSections.distinct().take(25)
                if (sections.isEmpty()) flowOf(emptyList()) else observeByClassSections(cleanOwner, sections)
            }

            else -> {
                val sections = teacherClassSections.distinct().take(25)
                if (sections.isEmpty()) flowOf(emptyList()) else observeByClassSections(cleanOwner, sections)
            }
        }
    }

    suspend fun loadEarlyDeparturesPage(
        ownerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 50
    ): FirestoreCachedQueryStore.FirestorePageResult<StudentEarlyDepartureRecord> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return FirestoreCachedQueryStore.FirestorePageResult(emptyList())
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "$COL_EARLY_DEPARTURES:$cleanOwner:all",
            collectionGroup = COL_EARLY_DEPARTURES,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                departuresCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("dateIso", Query.Direction.DESCENDING)
                    .orderBy("departureTimeMillis", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(StudentEarlyDepartureRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.getOrNull()
                }
            }
        )
    }

    private fun observeByClassSections(
        ownerId: String,
        sections: List<ClassSectionKey>
    ): Flow<List<StudentEarlyDepartureRecord>> {
        val flows = sections.map { key ->
            FirestoreCachedQueryStore.observeCachedList(
                cacheKey = "$COL_EARLY_DEPARTURES:$ownerId:sec:${key.className}_${key.section}",
                collectionGroup = COL_EARLY_DEPARTURES,
                queryProvider = {
                    departuresCol
                        .whereEqualTo("ownerId", ownerId)
                        .whereEqualTo("className", key.className)
                        .whereEqualTo("section", key.section)
                        .orderBy("dateIso", Query.Direction.DESCENDING)
                        .orderBy("departureTimeMillis", Query.Direction.DESCENDING)
                        .limit(40)
                },
                mapper = { snap ->
                    snap.toObjects(
                        StudentEarlyDepartureRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            )
        }
        return combine(flows) { lists ->
            lists.flatMap { it }
                .distinctBy { it.id }
                .sortedWith(
                    compareByDescending<StudentEarlyDepartureRecord> { it.dateIso }
                        .thenByDescending { it.departureTimeMillis }
                )
        }
    }

    /**
     * Records a new Early Departure event while strictly preserving the student's `PRESENT`
     * attendance record.
     */
    suspend fun recordEarlyDeparture(
        ownerId: String,
        student: Student,
        dateIso: String,
        attendanceRecordId: String,
        currentAttendanceStatus: AttendanceStatus?,
        originalAttendanceTimeLabel: String,
        existingForStudentOnDate: List<StudentEarlyDepartureRecord>,
        departureTimeMillis: Long,
        departureTimeLabel: String,
        reason: EarlyDepartureReason,
        reasonDetail: String,
        parentGuardianName: String,
        collectorRelation: CollectorRelationship,
        collectorName: String,
        collectorMobile: String,
        remarks: String,
        teacherConfirmedHandover: Boolean,
        actorName: String,
        actorRole: StaffRole
    ): Result<StudentEarlyDepartureRecord> = runCatching {
        val uid = currentUid().ifBlank { error("Sign-in required to record early departure.") }
        require(actorRole != StaffRole.VICE_PRINCIPAL && !actorRole.isStudentOrParent && !actorRole.isTransportCrew) {
            "Your role (${actorRole.englishLabel}) does not have permission to record early departures."
        }

        val isExec = isExecutiveAdmin(actorRole)
        val validation = EarlyDepartureEngine.validateNewDeparture(
            student = student,
            dateIso = dateIso,
            currentAttendanceStatus = currentAttendanceStatus,
            existingDeparturesForStudentOnDate = existingForStudentOnDate,
            reason = reason,
            reasonDetail = reasonDetail,
            relation = collectorRelation,
            collectorName = collectorName,
            collectorMobile = collectorMobile,
            teacherConfirmedHandover = teacherConfirmedHandover,
            isExecutiveAdminOverride = isExec
        )
        require(validation.isValid && validation.verification != null) {
            validation.errorMessage
        }
        val verification = validation.verification
        val nowMillis = System.currentTimeMillis()
        val effectiveDepMillis = if (isExec && departureTimeMillis > 0L) departureTimeMillis else nowMillis
        val effectiveDepLabel = if (isExec && departureTimeLabel.isNotBlank()) {
            departureTimeLabel.trim()
        } else {
            IstDateTimeHelper.formatTime12HrIst(effectiveDepMillis)
        }
        val seq = EarlyDepartureEngine.nextEventSequence(existingForStudentOnDate)
        val docId = "ed_${ownerId.take(12)}_${student.id.take(24)}_${dateIso.replace("-", "")}_${seq}_${UUID.randomUUID().toString().take(6)}"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)

        val cleanActor = actorName.trim().ifBlank { currentUserName() }
        val auditEntry = mapOf<String, Any>(
            "action" to if (verification.requiresPrincipalApproval) "EARLY_DEPARTURE_APPROVAL_REQUESTED" else "EARLY_DEPARTURE_RECORDED",
            "actorUid" to uid,
            "actorName" to cleanActor,
            "actorRole" to actorRole.name,
            "timestampMillis" to nowMillis,
            "timestampIst" to IstDateTimeHelper.formatTimestampIst(nowMillis),
            "note" to "Collector: ${collectorName.trim()} (${collectorRelation.englishLabel}), Reason: ${reason.englishLabel}. ${verification.verificationNote}"
        )

        val payload = hashMapOf<String, Any>(
            "ownerId" to ownerId.trim(),
            "studentId" to student.id,
            "attendanceRecordId" to attendanceRecordId.trim(),
            "studentName" to student.name.trim(),
            "admissionNo" to student.scholarNo.trim(),
            "rollNo" to student.rollNo.trim(),
            "className" to student.className.trim(),
            "section" to student.section.trim().uppercase(),
            "dateIso" to dateIso.trim(),
            "eventSequence" to seq,
            "originalAttendanceStatus" to AttendanceStatus.PRESENT.name,
            "originalAttendanceTimeLabel" to originalAttendanceTimeLabel.trim(),
            "status" to verification.initialStatus.name,
            "departureTimeLabel" to effectiveDepLabel,
            "departureTimeMillis" to effectiveDepMillis,
            "reasonCode" to reason.name,
            "reasonDetail" to reasonDetail.trim().take(300),
            "parentGuardianName" to parentGuardianName.trim().ifBlank { student.fatherName.ifBlank { collectorName.trim() } }.take(120),
            "collectorRelation" to collectorRelation.name,
            "collectorName" to collectorName.trim().take(120),
            "collectorMobile" to collectorMobile.trim().take(20),
            "remarks" to remarks.trim().take(400),
            "verificationStatus" to verification.verificationStatus.name,
            "verifiedOnAuthorizedList" to verification.verifiedOnAuthorizedList,
            "teacherConfirmedHandover" to true,
            "verificationNote" to verification.verificationNote.take(300),
            "requiresPrincipalApproval" to verification.requiresPrincipalApproval,
            "approvedByUid" to if (isExec && !verification.verifiedOnAuthorizedList) uid else "",
            "approvedByName" to if (isExec && !verification.verifiedOnAuthorizedList) cleanActor else "",
            "approvedAtMillis" to if (isExec && !verification.verifiedOnAuthorizedList) nowMillis else 0L,
            "approvalRemarks" to "",
            "returned" to false,
            "returnDateIso" to "",
            "returnTimeLabel" to "",
            "returnTimeMillis" to 0L,
            "returnedByPersonName" to "",
            "returnedByRelation" to "",
            "returnRecordedByUid" to "",
            "returnRecordedByName" to "",
            "returnRemarks" to "",
            "recordedByUid" to uid,
            "recordedByName" to cleanActor,
            "recordedByRole" to actorRole.name,
            "lastModifiedByUid" to "",
            "lastModifiedByName" to "",
            "lastModificationReason" to "",
            "auditTrail" to listOf(auditEntry),
            "timezone" to SCHOOL_TIMEZONE_ID,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        FirestoreCacheConfigurator.awaitOfflineSafe(departuresCol.document(docId).set(payload))

        val savedRecord = StudentEarlyDepartureRecord(
            id = docId,
            ownerId = ownerId.trim(),
            studentId = student.id,
            attendanceRecordId = attendanceRecordId.trim(),
            studentName = student.name.trim(),
            admissionNo = student.scholarNo.trim(),
            rollNo = student.rollNo.trim(),
            className = student.className.trim(),
            section = student.section.trim().uppercase(),
            dateIso = dateIso.trim(),
            eventSequence = seq,
            originalAttendanceStatus = AttendanceStatus.PRESENT.name,
            originalAttendanceTimeLabel = originalAttendanceTimeLabel.trim(),
            status = verification.initialStatus.name,
            departureTimeLabel = effectiveDepLabel,
            departureTimeMillis = effectiveDepMillis,
            reasonCode = reason.name,
            reasonDetail = reasonDetail.trim(),
            parentGuardianName = parentGuardianName.trim().ifBlank { student.fatherName.ifBlank { collectorName.trim() } },
            collectorRelation = collectorRelation.name,
            collectorName = collectorName.trim(),
            collectorMobile = collectorMobile.trim(),
            remarks = remarks.trim(),
            verificationStatus = verification.verificationStatus.name,
            verifiedOnAuthorizedList = verification.verifiedOnAuthorizedList,
            teacherConfirmedHandover = true,
            verificationNote = verification.verificationNote,
            requiresPrincipalApproval = verification.requiresPrincipalApproval,
            recordedByUid = uid,
            recordedByName = cleanActor,
            recordedByRole = actorRole.name,
            auditTrail = listOf(auditEntry)
        )

        if (verification.initialStatus == EarlyDepartureStatus.LEFT_SCHOOL) {
            emitFamilyEarlyDepartureNotification(
                record = savedRecord,
                student = student,
                type = FamilyNotificationType.EARLY_DEPARTURE,
                title = "अभिभावक के साथ प्रस्थान (Early Departure Recorded)",
                message = "${student.name} (कक्षा ${student.className}-${student.section}) दिनांक ${DailyAttendanceRegisterEngine.formatDateDdMmYyyy(dateIso)} को $effectiveDepLabel बजे ${collectorName.trim()} (${collectorRelation.englishLabel}) के साथ विद्यालय से प्रस्थान किए। कारण: ${savedRecord.displayReason}। दैनिक उपस्थिति 'उपस्थित (Present)' सुरक्षित है।",
                nowMillis = nowMillis
            )
        }

        appendAuditLog(
            ownerId = ownerId,
            actorUid = uid,
            actorName = cleanActor,
            actorRole = actorRole,
            targetUid = docId,
            targetName = "${student.name} (${student.className}-${student.section})",
            details = "${verification.initialStatus.name} at $effectiveDepLabel by ${collectorName.trim()} (${collectorRelation.englishLabel}). ${verification.verificationNote}"
        )
        FirestoreCachedQueryStore.invalidateCollection(COL_EARLY_DEPARTURES)
        if (verification.initialStatus == EarlyDepartureStatus.LEFT_SCHOOL) {
            FirestoreCachedQueryStore.invalidateCollection(FamilyPrivacyWorkflowRepository.COL_FAMILY_NOTIFICATIONS)
        }
        FirestoreCachedQueryStore.invalidateCollection("audit_logs")

        savedRecord
    }

    /**
     * Records a student's Return to School on an active `LEFT_SCHOOL` record.
     * Strictly updates ONLY the return fields so Class Teachers can record return without
     * modifying or overwriting original departure fields.
     */
    suspend fun recordStudentReturn(
        record: StudentEarlyDepartureRecord,
        student: Student?,
        returnDateIso: String,
        returnTimeMillis: Long,
        returnTimeLabel: String,
        returnedByPersonName: String,
        returnedByRelation: String,
        returnRemarks: String,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = currentUid().ifBlank { error("Sign-in required to mark student return.") }
        require(actorRole != StaffRole.VICE_PRINCIPAL && !actorRole.isStudentOrParent && !actorRole.isTransportCrew) {
            "Your role (${actorRole.englishLabel}) cannot record student return."
        }
        val nowMillis = System.currentTimeMillis()
        val effectiveMillis = if (isExecutiveAdmin(actorRole) && returnTimeMillis > 0L) returnTimeMillis else nowMillis
        val effectiveLabel = if (isExecutiveAdmin(actorRole) && returnTimeLabel.isNotBlank()) {
            returnTimeLabel.trim()
        } else {
            IstDateTimeHelper.formatTime12HrIst(effectiveMillis)
        }

        val validation = EarlyDepartureEngine.validateReturn(
            departure = record,
            returnTimeMillis = effectiveMillis,
            returnedByPersonName = returnedByPersonName
        )
        require(validation.isValid) { validation.errorMessage }

        val cleanActor = actorName.trim().ifBlank { currentUserName() }
        val auditEntry = mapOf<String, Any>(
            "action" to "STUDENT_RETURNED_TO_SCHOOL",
            "actorUid" to uid,
            "actorName" to cleanActor,
            "actorRole" to actorRole.name,
            "timestampMillis" to nowMillis,
            "timestampIst" to IstDateTimeHelper.formatTimestampIst(nowMillis),
            "note" to "Returned at $effectiveLabel brought by ${returnedByPersonName.trim()} (${returnedByRelation.trim().ifBlank { "Parent/Guardian" }})"
        )

        val updateMap = hashMapOf<String, Any>(
            "status" to EarlyDepartureStatus.RETURNED_TO_SCHOOL.name,
            "returned" to true,
            "returnDateIso" to returnDateIso.ifBlank { record.dateIso },
            "returnTimeLabel" to effectiveLabel,
            "returnTimeMillis" to effectiveMillis,
            "returnedByPersonName" to returnedByPersonName.trim().take(120),
            "returnedByRelation" to returnedByRelation.trim().take(60),
            "returnRecordedByUid" to uid,
            "returnRecordedByName" to cleanActor,
            "returnRemarks" to returnRemarks.trim().take(400),
            "auditTrail" to (record.auditTrail + auditEntry).takeLast(30),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        FirestoreCacheConfigurator.awaitOfflineSafe(departuresCol.document(record.id).update(updateMap))

        emitFamilyEarlyDepartureNotification(
            record = record,
            student = student,
            type = FamilyNotificationType.EARLY_RETURN,
            title = "विद्यालय वापसी दर्ज (Student Returned to School)",
            message = "${record.studentName} (कक्षा ${record.className}-${record.section}) दिनांक ${DailyAttendanceRegisterEngine.formatDateDdMmYyyy(returnDateIso.ifBlank { record.dateIso })} को $effectiveLabel बजे ${returnedByPersonName.trim()} के साथ सुरक्षित विद्यालय वापस लौट आए।",
            nowMillis = nowMillis
        )

        appendAuditLog(
            ownerId = record.ownerId,
            actorUid = uid,
            actorName = cleanActor,
            actorRole = actorRole,
            targetUid = record.id,
            targetName = "${record.studentName} (${record.className}-${record.section})",
            details = "Student returned to school at $effectiveLabel brought by ${returnedByPersonName.trim()}"
        )
        FirestoreCachedQueryStore.invalidateCollection(COL_EARLY_DEPARTURES)
        FirestoreCachedQueryStore.invalidateCollection(FamilyPrivacyWorkflowRepository.COL_FAMILY_NOTIFICATIONS)
        FirestoreCachedQueryStore.invalidateCollection("audit_logs")
    }

    /**
     * Principal / Admin / Super Admin approval or rejection for exceptional (unlisted / Other) handover.
     */
    suspend fun reviewExceptionalHandover(
        record: StudentEarlyDepartureRecord,
        student: Student?,
        approve: Boolean,
        approvalRemarks: String,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = currentUid().ifBlank { error("Sign-in required.") }
        require(isExecutiveAdmin(actorRole)) {
            "Only Principal, Admin, or Super Admin may authorize exceptional student handovers."
        }
        val nowMillis = System.currentTimeMillis()
        val cleanActor = actorName.trim().ifBlank { currentUserName() }
        val newStatus = if (approve) EarlyDepartureStatus.LEFT_SCHOOL else EarlyDepartureStatus.REJECTED
        val newVerification = if (approve) HandoverVerificationStatus.PRINCIPAL_APPROVED else HandoverVerificationStatus.PRINCIPAL_REJECTED

        val auditEntry = mapOf<String, Any>(
            "action" to if (approve) "EXCEPTIONAL_HANDOVER_APPROVED" else "EXCEPTIONAL_HANDOVER_REJECTED",
            "actorUid" to uid,
            "actorName" to cleanActor,
            "actorRole" to actorRole.name,
            "timestampMillis" to nowMillis,
            "timestampIst" to IstDateTimeHelper.formatTimestampIst(nowMillis),
            "note" to approvalRemarks.trim().ifBlank { if (approve) "Approved by Principal" else "Rejected by Principal" }
        )

        FirestoreCacheConfigurator.awaitOfflineSafe(
            departuresCol.document(record.id).update(
                mapOf(
                    "status" to newStatus.name,
                    "verificationStatus" to newVerification.name,
                    "approvedByUid" to uid,
                    "approvedByName" to cleanActor,
                    "approvedAtMillis" to nowMillis,
                    "approvalRemarks" to approvalRemarks.trim().take(300),
                    "auditTrail" to (record.auditTrail + auditEntry).takeLast(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        if (approve) {
            emitFamilyEarlyDepartureNotification(
                record = record,
                student = student,
                type = FamilyNotificationType.EARLY_DEPARTURE,
                title = "प्राचार्य अनुमोदित प्रस्थान (Approved Early Departure)",
                message = "${record.studentName} को प्राचार्य अनुमोदन (${cleanActor}) के पश्चात ${record.departureTimeLabel} बजे ${record.collectorName} के साथ विद्यालय से प्रस्थान की अनुमति दी गई।",
                nowMillis = nowMillis
            )
        }

        appendAuditLog(
            ownerId = record.ownerId,
            actorUid = uid,
            actorName = cleanActor,
            actorRole = actorRole,
            targetUid = record.id,
            targetName = "${record.studentName} (${record.className}-${record.section})",
            details = "${if (approve) "Approved" else "Rejected"} exceptional handover for ${record.collectorName}: ${approvalRemarks.trim()}"
        )
        FirestoreCachedQueryStore.invalidateCollection(COL_EARLY_DEPARTURES)
        if (approve) {
            FirestoreCachedQueryStore.invalidateCollection(FamilyPrivacyWorkflowRepository.COL_FAMILY_NOTIFICATIONS)
        }
        FirestoreCachedQueryStore.invalidateCollection("audit_logs")
    }

    /**
     * Audited correction by Principal / Admin / Super Admin with mandatory correction reason.
     */
    suspend fun adminCorrectEarlyDeparture(
        record: StudentEarlyDepartureRecord,
        newDepartureTimeLabel: String,
        newReason: EarlyDepartureReason,
        newReasonDetail: String,
        newCollectorName: String,
        newCollectorMobile: String,
        newRemarks: String,
        correctionReason: String,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> = runCatching {
        val uid = currentUid().ifBlank { error("Sign-in required.") }
        require(isExecutiveAdmin(actorRole)) {
            "Only Principal, Admin, or Super Admin can perform audited corrections on saved early departure records."
        }
        require(correctionReason.trim().length >= 4) {
            "Please enter a mandatory correction reason (at least 4 characters) for the audit log."
        }
        val nowMillis = System.currentTimeMillis()
        val cleanActor = actorName.trim().ifBlank { currentUserName() }
        val auditEntry = mapOf<String, Any>(
            "action" to "ADMIN_AUDITED_CORRECTION",
            "actorUid" to uid,
            "actorName" to cleanActor,
            "actorRole" to actorRole.name,
            "timestampMillis" to nowMillis,
            "timestampIst" to IstDateTimeHelper.formatTimestampIst(nowMillis),
            "note" to "Correction reason: ${correctionReason.trim()} (Time: ${record.departureTimeLabel} -> ${newDepartureTimeLabel.trim()})"
        )

        FirestoreCacheConfigurator.awaitOfflineSafe(
            departuresCol.document(record.id).update(
                mapOf(
                    "departureTimeLabel" to newDepartureTimeLabel.trim().ifBlank { record.departureTimeLabel },
                    "reasonCode" to newReason.name,
                    "reasonDetail" to newReasonDetail.trim().take(300),
                    "collectorName" to newCollectorName.trim().ifBlank { record.collectorName }.take(120),
                    "collectorMobile" to newCollectorMobile.trim().ifBlank { record.collectorMobile }.take(20),
                    "remarks" to newRemarks.trim().take(400),
                    "lastModifiedByUid" to uid,
                    "lastModifiedByName" to cleanActor,
                    "lastModificationReason" to correctionReason.trim().take(300),
                    "auditTrail" to (record.auditTrail + auditEntry).takeLast(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        appendAuditLog(
            ownerId = record.ownerId,
            actorUid = uid,
            actorName = cleanActor,
            actorRole = actorRole,
            targetUid = record.id,
            targetName = "${record.studentName} (${record.className}-${record.section})",
            details = "Admin correction on early departure: ${correctionReason.trim()}"
        )
        FirestoreCachedQueryStore.invalidateCollection(COL_EARLY_DEPARTURES)
        FirestoreCachedQueryStore.invalidateCollection("audit_logs")
    }

    private suspend fun emitFamilyEarlyDepartureNotification(
        record: StudentEarlyDepartureRecord,
        student: Student?,
        type: FamilyNotificationType,
        title: String,
        message: String,
        nowMillis: Long
    ) {
        val stu = student ?: runCatching {
            FirestoreCacheConfigurator.safeGetDocument(db.collection("students").document(record.studentId))
                ?.toObject(Student::class.java)
        }.getOrNull()

        val recipients = buildList {
            stu?.linkedParentUids?.forEach { if (it.isNotBlank()) add(it.trim()) }
            stu?.linkedStudentUid?.takeIf { it.isNotBlank() }?.let { add(it.trim()) }
        }.distinct().take(20)

        val docId = "ednotif_${record.id}_${type.name.lowercase()}".take(120)
        runCatching {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                familyNotifsCol.document(docId).set(
                    mapOf(
                        "ownerId" to record.ownerId,
                        "studentId" to record.studentId,
                        "studentName" to record.studentName,
                        "className" to record.className,
                        "section" to record.section,
                        "dateIso" to record.dateIso,
                        "eventType" to type.name,
                        "title" to title.take(180),
                        "message" to message.take(800),
                        "attendanceStatus" to AttendanceStatus.PRESENT.name,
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

    private suspend fun appendAuditLog(
        ownerId: String,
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
                        "action" to AuditLogAction.LEAVE_ATTENDANCE_UPDATED.name,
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
        const val COL_EARLY_DEPARTURES = "student_early_departures"
    }
}
