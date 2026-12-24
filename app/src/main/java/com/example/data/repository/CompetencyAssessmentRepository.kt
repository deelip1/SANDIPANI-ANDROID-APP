package com.example.data.repository

import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.model.CompetencyAssessmentSchedule
import com.example.data.model.CompetencyAuditEntry
import com.example.data.model.CompetencyMasterItem
import com.example.data.model.CompetencyRemedialPlan
import com.example.data.model.CompetencyRubricEntry
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.DefaultCompetencyFramework
import com.example.data.model.StudentCompetencyAssessment
import com.example.data.model.WrittenTestQuestionDef
import com.example.data.model.WrittenTestStudentScore
import com.example.data.model.buildStableCompetencyDocId
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.util.UUID

class CompetencyAssessmentRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val masterCol = db.collection("competency_master_items")
    private val schedulesCol = db.collection("competency_assessment_schedules")
    private val assessmentsCol = db.collection("competency_assessments")
    private val writtenTestsCol = db.collection("competency_written_tests")
    private val remedialCol = db.collection("competency_remedial_plans")

    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to save competency assessments.")

    fun observeMasterItems(ownerId: String): Flow<List<CompetencyMasterItem>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "competency_master_items:$cleanOwner",
            collectionGroup = "competency_master_items",
            queryProvider = { masterCol.whereEqualTo("ownerId", cleanOwner) },
            mapper = { snap ->
                snap.documents.mapNotNull { parseMasterItem(it) }
                    .sortedWith(compareBy<CompetencyMasterItem> { it.subjectName }.thenBy { it.sortOrder })
            }
        )
    }

    fun observeSchedules(ownerId: String): Flow<List<CompetencyAssessmentSchedule>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "competency_assessment_schedules:$cleanOwner",
            collectionGroup = "competency_assessment_schedules",
            queryProvider = { schedulesCol.whereEqualTo("ownerId", cleanOwner) },
            mapper = { snap ->
                snap.documents.mapNotNull { parseSchedule(it) }
                    .sortedByDescending { it.dueDateIso }
            }
        )
    }

    fun observeAssessments(ownerId: String): Flow<List<StudentCompetencyAssessment>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "competency_assessments:$cleanOwner",
            collectionGroup = "competency_assessments",
            queryProvider = {
                assessmentsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("assessmentDateIso", Query.Direction.DESCENDING)
                    .limit(150)
            },
            mapper = { snap ->
                snap.documents.mapNotNull { parseAssessment(it) }
                    .sortedByDescending { it.assessmentDateIso }
            }
        )
    }

    suspend fun loadAssessmentsPage(
        ownerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 80
    ): FirestoreCachedQueryStore.FirestorePageResult<StudentCompetencyAssessment> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            return FirestoreCachedQueryStore.FirestorePageResult(emptyList(), null, false)
        }
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "competency_assessments_page:$cleanOwner",
            collectionGroup = "competency_assessments",
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                assessmentsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("assessmentDateIso", Query.Direction.DESCENDING)
            },
            docListMapper = { docs -> docs.mapNotNull { parseAssessment(it) } }
        )
    }

    fun observeWrittenTests(ownerId: String): Flow<List<CompetencyWrittenTest>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "competency_written_tests:$cleanOwner",
            collectionGroup = "competency_written_tests",
            queryProvider = {
                writtenTestsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("assessmentDateIso", Query.Direction.DESCENDING)
                    .limit(100)
            },
            mapper = { snap ->
                snap.documents.mapNotNull { parseWrittenTest(it) }
                    .sortedByDescending { it.assessmentDateIso }
            }
        )
    }

    fun observeRemedialPlans(ownerId: String): Flow<List<CompetencyRemedialPlan>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "competency_remedial_plans:$cleanOwner",
            collectionGroup = "competency_remedial_plans",
            queryProvider = {
                remedialCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .limit(100)
            },
            mapper = { snap ->
                snap.documents.mapNotNull { parseRemedialPlan(it) }
                    .sortedByDescending { it.startDateIso }
            }
        )
    }

    suspend fun seedDefaultCompetencyMaster(ownerId: String, existingIds: Set<String>): Result<Int> = runCatching {
        val uid = requireUid()
        val seedList = DefaultCompetencyFramework.buildSeedCatalog(ownerId, uid)
            .filter { it.id !in existingIds }
        if (seedList.isEmpty()) return@runCatching 0
        val seedOps = seedList.map { item ->
            FirestoreCacheConfigurator.BatchWriteOp.Set(
                ref = masterCol.document(item.id),
                data = masterItemToMap(item, uid, existingCreatedAt = null, existingCreatedBy = null)
            )
        }
        FirestoreCacheConfigurator.commitBatchedWrites(db, seedOps, chunkSize = 40)
        FirestoreCachedQueryStore.invalidateCollection("competency_master_items")
        seedList.size
    }

    suspend fun saveMasterItem(ownerId: String, item: CompetencyMasterItem): Result<String> = runCatching {
        val uid = requireUid()
        val docId = item.id.ifBlank {
            buildStableCompetencyDocId("cm", ownerId, item.subjectName, UUID.randomUUID().toString().take(8))
        }
        val ref = masterCol.document(docId)
        val snap = FirestoreCacheConfigurator.safeGetDocument(ref)
        val payload = masterItemToMap(
            item = item.copy(id = docId, ownerId = ownerId),
            uid = uid,
            existingCreatedAt = snap?.getTimestamp("createdAt"),
            existingCreatedBy = snap?.getString("createdByUid")
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
        FirestoreCachedQueryStore.invalidateCollection("competency_master_items")
        docId
    }

    suspend fun archiveMasterItem(
        ownerId: String,
        itemId: String,
        title: String,
        actorName: String,
        actorRole: String,
        reason: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(
            masterCol.document(itemId).update(ExamArchiveAuditHelper.buildSoftArchivePayload(uid, actorName, reason))
        )
        FirestoreCachedQueryStore.invalidateCollection("competency_master_items")
        ExamArchiveAuditHelper.logExamLifecycleAudit(
            db = db,
            ownerId = ownerId,
            action = com.example.data.model.AuditLogAction.EXAM_ARCHIVED,
            actorUid = uid,
            actorName = actorName,
            actorRole = actorRole,
            targetId = itemId,
            targetTitle = title,
            details = "Module=COMPETENCY_MASTER; Mode=SOFT_ARCHIVE; Reason=${reason.trim().ifBlank { "Archived by authorized staff" }}"
        )
    }

    suspend fun restoreMasterItem(
        ownerId: String,
        itemId: String,
        title: String,
        actorName: String,
        actorRole: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(
            masterCol.document(itemId).update(ExamArchiveAuditHelper.buildRestorePayload(uid))
        )
        FirestoreCachedQueryStore.invalidateCollection("competency_master_items")
        ExamArchiveAuditHelper.logExamLifecycleAudit(
            db = db,
            ownerId = ownerId,
            action = com.example.data.model.AuditLogAction.EXAM_RESTORED,
            actorUid = uid,
            actorName = actorName,
            actorRole = actorRole,
            targetId = itemId,
            targetTitle = title,
            details = "Module=COMPETENCY_MASTER; Mode=RESTORED"
        )
    }

    suspend fun permanentDeleteMasterItem(
        ownerId: String,
        itemId: String,
        title: String,
        actorName: String,
        actorRole: String,
        reason: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(masterCol.document(itemId).delete())
        FirestoreCachedQueryStore.invalidateCollection("competency_master_items")
        ExamArchiveAuditHelper.logExamLifecycleAudit(
            db = db,
            ownerId = ownerId,
            action = com.example.data.model.AuditLogAction.EXAM_PERMANENTLY_DELETED,
            actorUid = uid,
            actorName = actorName,
            actorRole = actorRole,
            targetId = itemId,
            targetTitle = title,
            details = "Module=COMPETENCY_MASTER; Mode=PERMANENT_DELETE; Reason=${reason.trim().ifBlank { "Super Admin confirmed DELETE" }}"
        )
    }

    suspend fun deleteMasterItem(itemId: String): Result<Unit> = runCatching {
        requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(masterCol.document(itemId).delete())
        FirestoreCachedQueryStore.invalidateCollection("competency_master_items")
    }

    suspend fun saveSchedule(ownerId: String, schedule: CompetencyAssessmentSchedule): Result<String> = runCatching {
        val uid = requireUid()
        val docId = schedule.id.ifBlank {
            buildStableCompetencyDocId("cs", ownerId, schedule.subjectName, schedule.startDateIso, UUID.randomUUID().toString().take(6))
        }
        val ref = schedulesCol.document(docId)
        val snap = FirestoreCacheConfigurator.safeGetDocument(ref)
        val payload = mapOf(
            "ownerId" to ownerId,
            "academicSession" to schedule.academicSession.ifBlank { "2026-27" },
            "title" to schedule.title.trim(),
            "frequency" to schedule.frequency,
            "targetClasses" to schedule.targetClasses.ifEmpty { listOf("1", "2", "3", "4", "5", "6", "7", "8") },
            "subjectName" to schedule.subjectName.ifBlank { "ALL" },
            "assessmentMode" to schedule.assessmentMode,
            "startDateIso" to schedule.startDateIso.trim(),
            "dueDateIso" to schedule.dueDateIso.trim(),
            "guidanceNote" to schedule.guidanceNote.trim(),
            "active" to schedule.active,
            "isDeleted" to schedule.isDeleted,
            "createdByUid" to (snap?.getString("createdByUid")?.takeIf { it.isNotBlank() } ?: uid),
            "updatedByUid" to uid,
            "createdAt" to (snap?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
        FirestoreCachedQueryStore.invalidateCollection("competency_assessment_schedules")
        docId
    }

    suspend fun archiveSchedule(
        ownerId: String,
        scheduleId: String,
        title: String,
        actorName: String,
        actorRole: String,
        reason: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(
            schedulesCol.document(scheduleId).update(ExamArchiveAuditHelper.buildSoftArchivePayload(uid, actorName, reason))
        )
        FirestoreCachedQueryStore.invalidateCollection("competency_assessment_schedules")
        ExamArchiveAuditHelper.logExamLifecycleAudit(
            db = db,
            ownerId = ownerId,
            action = com.example.data.model.AuditLogAction.EXAM_ARCHIVED,
            actorUid = uid,
            actorName = actorName,
            actorRole = actorRole,
            targetId = scheduleId,
            targetTitle = title,
            details = "Module=COMPETENCY_SCHEDULE; Mode=SOFT_ARCHIVE; Reason=${reason.trim().ifBlank { "Archived by authorized staff" }}"
        )
    }

    suspend fun restoreSchedule(
        ownerId: String,
        scheduleId: String,
        title: String,
        actorName: String,
        actorRole: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(
            schedulesCol.document(scheduleId).update(ExamArchiveAuditHelper.buildRestorePayload(uid))
        )
        FirestoreCachedQueryStore.invalidateCollection("competency_assessment_schedules")
        ExamArchiveAuditHelper.logExamLifecycleAudit(
            db = db,
            ownerId = ownerId,
            action = com.example.data.model.AuditLogAction.EXAM_RESTORED,
            actorUid = uid,
            actorName = actorName,
            actorRole = actorRole,
            targetId = scheduleId,
            targetTitle = title,
            details = "Module=COMPETENCY_SCHEDULE; Mode=RESTORED"
        )
    }

    suspend fun permanentDeleteSchedule(
        ownerId: String,
        scheduleId: String,
        title: String,
        actorName: String,
        actorRole: String,
        reason: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(schedulesCol.document(scheduleId).delete())
        FirestoreCachedQueryStore.invalidateCollection("competency_assessment_schedules")
        ExamArchiveAuditHelper.logExamLifecycleAudit(
            db = db,
            ownerId = ownerId,
            action = com.example.data.model.AuditLogAction.EXAM_PERMANENTLY_DELETED,
            actorUid = uid,
            actorName = actorName,
            actorRole = actorRole,
            targetId = scheduleId,
            targetTitle = title,
            details = "Module=COMPETENCY_SCHEDULE; Mode=PERMANENT_DELETE; Reason=${reason.trim().ifBlank { "Super Admin confirmed DELETE" }}"
        )
    }

    suspend fun deleteSchedule(scheduleId: String): Result<Unit> = runCatching {
        requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(schedulesCol.document(scheduleId).delete())
        FirestoreCachedQueryStore.invalidateCollection("competency_assessment_schedules")
    }

    suspend fun saveAssessment(
        ownerId: String,
        assessment: StudentCompetencyAssessment,
        auditEntry: CompetencyAuditEntry
    ): Result<String> = runCatching {
        val uid = requireUid()
        // Never overwrite earlier assessments on a different date/mode — stable unique ID per session/date/student/mode
        val docId = assessment.id.ifBlank {
            buildStableCompetencyDocId(
                "ca",
                ownerId,
                assessment.academicSession,
                assessment.className,
                assessment.section,
                assessment.subjectName,
                assessment.studentId,
                assessment.assessmentMode,
                assessment.assessmentDateIso,
                UUID.randomUUID().toString().take(5)
            )
        }
        val ref = assessmentsCol.document(docId)
        val snap = FirestoreCacheConfigurator.safeGetDocument(ref)
        val existingLogs = parseAuditLogs(snap?.get("auditLogs"))
        val mergedLogs = (existingLogs + auditEntry).takeLast(180)
        val payload = mapOf(
            "ownerId" to ownerId,
            "academicSession" to assessment.academicSession.ifBlank { "2026-27" },
            "assessmentPeriod" to assessment.assessmentPeriod.ifBlank { "Monthly" },
            "assessmentDateIso" to assessment.assessmentDateIso.trim(),
            "className" to assessment.className.trim(),
            "section" to assessment.section.trim(),
            "subjectName" to assessment.subjectName.trim(),
            "studentId" to assessment.studentId.trim(),
            "studentName" to assessment.studentName.trim(),
            "rollNo" to assessment.rollNo.trim(),
            "scholarNo" to assessment.scholarNo.trim(),
            "teacherUid" to assessment.teacherUid.ifBlank { uid },
            "teacherName" to assessment.teacherName.ifBlank { "Teacher" },
            "assessmentMode" to assessment.assessmentMode,
            "subType" to assessment.subType.trim(),
            "activityOrPassageTitle" to assessment.activityOrPassageTitle.trim(),
            "promptQuestion" to assessment.promptQuestion.trim(),
            "isGroupActivity" to assessment.isGroupActivity,
            "participationNote" to assessment.participationNote.trim(),
            "attachmentReference" to assessment.attachmentReference.trim(),
            "competencyScores" to assessment.competencyScores.map { c ->
                mapOf(
                    "competencyId" to c.competencyId,
                    "competencyTitle" to c.competencyTitle,
                    "domainColumn" to c.domainColumn,
                    "level" to c.level,
                    "score" to c.score,
                    "observation" to c.observation
                )
            },
            "languageMetricLevels" to assessment.languageMetricLevels,
            "overallLevel" to assessment.overallLevel,
            "obtainedMarks" to assessment.obtainedMarks,
            "maxMarks" to assessment.maxMarks,
            "teacherObservation" to assessment.teacherObservation.trim(),
            "recommendations" to assessment.recommendations.filter { it.isNotBlank() }.take(20),
            "remarks" to assessment.remarks.trim(),
            "reviewStatus" to assessment.reviewStatus,
            "reviewedByUid" to assessment.reviewedByUid,
            "reviewedByName" to assessment.reviewedByName,
            "reviewRemarks" to assessment.reviewRemarks.trim(),
            "auditLogs" to mergedLogs.map { auditToMap(it) },
            "createdByUid" to (snap?.getString("createdByUid")?.takeIf { it.isNotBlank() } ?: uid),
            "updatedByUid" to uid,
            "createdAt" to (snap?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
        FirestoreCachedQueryStore.invalidateCollection("competency_assessments")
        docId
    }

    suspend fun deleteAssessment(assessmentId: String): Result<Unit> = runCatching {
        requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(assessmentsCol.document(assessmentId).delete())
        FirestoreCachedQueryStore.invalidateCollection("competency_assessments")
    }

    suspend fun saveWrittenTest(
        ownerId: String,
        test: CompetencyWrittenTest,
        auditEntry: CompetencyAuditEntry
    ): Result<String> = runCatching {
        val uid = requireUid()
        val docId = test.id.ifBlank {
            buildStableCompetencyDocId(
                "wt",
                ownerId,
                test.academicSession,
                test.className,
                test.section,
                test.subjectName,
                test.assessmentDateIso,
                UUID.randomUUID().toString().take(5)
            )
        }
        val ref = writtenTestsCol.document(docId)
        val snap = FirestoreCacheConfigurator.safeGetDocument(ref)
        val existingLogs = parseAuditLogs(snap?.get("auditLogs"))
        val mergedLogs = (existingLogs + auditEntry).takeLast(180)
        val scoresMap = test.studentScores.mapValues { (_, sc) ->
            mapOf(
                "studentId" to sc.studentId,
                "studentName" to sc.studentName,
                "rollNo" to sc.rollNo,
                "absent" to sc.absent,
                "questionMarks" to sc.questionMarks,
                "totalObtained" to sc.totalObtained,
                "percentage" to sc.percentage,
                "achievementLevel" to sc.achievementLevel,
                "observation" to sc.observation,
                "updatedAtMillis" to sc.updatedAtMillis
            )
        }
        val payload = mapOf(
            "ownerId" to ownerId,
            "academicSession" to test.academicSession.ifBlank { "2026-27" },
            "assessmentPeriod" to test.assessmentPeriod.ifBlank { "Unit Test" },
            "testName" to test.testName.trim(),
            "writtenType" to test.writtenType,
            "className" to test.className.trim(),
            "section" to test.section.trim(),
            "subjectName" to test.subjectName.trim(),
            "assessmentDateIso" to test.assessmentDateIso.trim(),
            "maxMarks" to test.maxMarks,
            "timeAllowedMinutes" to test.timeAllowedMinutes.coerceIn(5, 300),
            "teacherUid" to test.teacherUid.ifBlank { uid },
            "teacherName" to test.teacherName.ifBlank { "Teacher" },
            "questions" to test.questions.map { q ->
                mapOf(
                    "questionNumber" to q.questionNumber,
                    "maxMarks" to q.maxMarks,
                    "competencyId" to q.competencyId,
                    "competencyTitle" to q.competencyTitle,
                    "domainColumn" to q.domainColumn
                )
            },
            "studentScores" to scoresMap,
            "reviewStatus" to test.reviewStatus,
            "reviewedByUid" to test.reviewedByUid,
            "reviewedByName" to test.reviewedByName,
            "reviewRemarks" to test.reviewRemarks.trim(),
            "auditLogs" to mergedLogs.map { auditToMap(it) },
            "isDeleted" to test.isDeleted,
            "createdByUid" to (snap?.getString("createdByUid")?.takeIf { it.isNotBlank() } ?: uid),
            "updatedByUid" to uid,
            "createdAt" to (snap?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
        FirestoreCachedQueryStore.invalidateCollection("competency_written_tests")
        docId
    }

    suspend fun countMarksForWrittenTest(
        ownerId: String,
        test: CompetencyWrittenTest
    ): Pair<Int, Boolean> {
        val localCount = test.studentScores.values.count { sc ->
            sc.absent || sc.questionMarks.isNotEmpty() || sc.totalObtained > 0.0
        }
        val cleanOwner = ownerId.trim()
        val serverAssessmentsCount = if (cleanOwner.isNotBlank() && test.className.isNotBlank()) {
            FirestoreCacheConfigurator.safeCountFromServer(
                assessmentsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .whereEqualTo("className", test.className)
                    .whereEqualTo("section", test.section)
            )
        } else null
        return localCount to (serverAssessmentsCount != null)
    }

    suspend fun countAssessmentsForMasterOrSchedule(ownerId: String): Pair<Int, Boolean> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return 0 to false
        val serverCount = FirestoreCacheConfigurator.safeCountFromServer(
            assessmentsCol.whereEqualTo("ownerId", cleanOwner)
        )
        return (serverCount?.toInt() ?: 0) to (serverCount != null)
    }

    suspend fun archiveWrittenTest(
        ownerId: String,
        testId: String,
        title: String,
        actorName: String,
        actorRole: String,
        reason: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(
            writtenTestsCol.document(testId).update(ExamArchiveAuditHelper.buildSoftArchivePayload(uid, actorName, reason))
        )
        FirestoreCachedQueryStore.invalidateCollection("competency_written_tests")
        ExamArchiveAuditHelper.logExamLifecycleAudit(
            db = db,
            ownerId = ownerId,
            action = com.example.data.model.AuditLogAction.EXAM_ARCHIVED,
            actorUid = uid,
            actorName = actorName,
            actorRole = actorRole,
            targetId = testId,
            targetTitle = title,
            details = "Module=COMPETENCY_WRITTEN_TEST; Mode=SOFT_ARCHIVE; Reason=${reason.trim().ifBlank { "Archived by authorized staff" }}"
        )
    }

    suspend fun restoreWrittenTest(
        ownerId: String,
        testId: String,
        title: String,
        actorName: String,
        actorRole: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(
            writtenTestsCol.document(testId).update(ExamArchiveAuditHelper.buildRestorePayload(uid))
        )
        FirestoreCachedQueryStore.invalidateCollection("competency_written_tests")
        ExamArchiveAuditHelper.logExamLifecycleAudit(
            db = db,
            ownerId = ownerId,
            action = com.example.data.model.AuditLogAction.EXAM_RESTORED,
            actorUid = uid,
            actorName = actorName,
            actorRole = actorRole,
            targetId = testId,
            targetTitle = title,
            details = "Module=COMPETENCY_WRITTEN_TEST; Mode=RESTORED"
        )
    }

    suspend fun permanentDeleteWrittenTest(
        ownerId: String,
        testId: String,
        title: String,
        actorName: String,
        actorRole: String,
        reason: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(writtenTestsCol.document(testId).delete())
        FirestoreCachedQueryStore.invalidateCollection("competency_written_tests")
        ExamArchiveAuditHelper.logExamLifecycleAudit(
            db = db,
            ownerId = ownerId,
            action = com.example.data.model.AuditLogAction.EXAM_PERMANENTLY_DELETED,
            actorUid = uid,
            actorName = actorName,
            actorRole = actorRole,
            targetId = testId,
            targetTitle = title,
            details = "Module=COMPETENCY_WRITTEN_TEST; Mode=PERMANENT_DELETE; Reason=${reason.trim().ifBlank { "Super Admin confirmed DELETE" }}"
        )
    }

    suspend fun deleteWrittenTest(testId: String): Result<Unit> = runCatching {
        requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(writtenTestsCol.document(testId).delete())
        FirestoreCachedQueryStore.invalidateCollection("competency_written_tests")
    }

    suspend fun copyWrittenTestSetupToTargetsBatch(
        ownerId: String,
        targetTests: List<CompetencyWrittenTest>,
        existingTargetIds: Set<String>,
        copiedFromSectionId: String,
        actorName: String
    ): Result<Int> = runCatching {
        val uid = requireUid()
        if (targetTests.isEmpty()) return@runCatching 0
        val copyOps = targetTests.map { test ->
            val docId = test.id.ifBlank {
                com.example.util.ExamSectionCopyEngine.buildDeterministicWrittenTestId(
                    ownerId = ownerId,
                    academicSession = test.academicSession,
                    assessmentPeriod = test.assessmentPeriod,
                    className = test.className,
                    section = test.section,
                    subjectName = test.subjectName
                )
            }
            val isExisting = docId in existingTargetIds
            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "academicSession" to test.academicSession.ifBlank { "2026-27" },
                "assessmentPeriod" to test.assessmentPeriod.ifBlank { "Unit Test" },
                "testName" to test.testName.trim(),
                "writtenType" to test.writtenType,
                "className" to test.className.trim(),
                "section" to test.section.trim(),
                "subjectName" to test.subjectName.trim(),
                "assessmentDateIso" to test.assessmentDateIso.trim(),
                "maxMarks" to test.maxMarks,
                "timeAllowedMinutes" to test.timeAllowedMinutes.coerceIn(5, 300),
                "teacherUid" to test.teacherUid.ifBlank { uid },
                "teacherName" to test.teacherName.ifBlank { actorName }.take(120),
                "questions" to test.questions.map { q ->
                    mapOf(
                        "questionNumber" to q.questionNumber,
                        "maxMarks" to q.maxMarks,
                        "competencyId" to q.competencyId,
                        "competencyTitle" to q.competencyTitle,
                        "domainColumn" to q.domainColumn
                    )
                },
                "copiedFromSectionId" to copiedFromSectionId.take(120),
                "copiedByUid" to uid,
                "copiedByName" to actorName.trim().take(120),
                "copiedAt" to FieldValue.serverTimestamp(),
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!isExisting) {
                payload["studentScores"] = emptyMap<String, Any>()
                payload["reviewStatus"] = "DRAFT"
                payload["createdByUid"] = test.createdByUid.ifBlank { uid }
                payload["createdAt"] = FieldValue.serverTimestamp()
            }
            FirestoreCacheConfigurator.BatchWriteOp.Set(
                ref = writtenTestsCol.document(docId),
                data = payload,
                merge = true
            )
        }
        val count = FirestoreCacheConfigurator.commitBatchedWrites(db, copyOps, chunkSize = 380)
        FirestoreCachedQueryStore.invalidateCollection("competency_written_tests")
        count
    }

    suspend fun saveRemedialPlan(
        ownerId: String,
        plan: CompetencyRemedialPlan,
        auditEntry: CompetencyAuditEntry
    ): Result<String> = runCatching {
        val uid = requireUid()
        val docId = plan.id.ifBlank {
            buildStableCompetencyDocId(
                "cr",
                ownerId,
                plan.className,
                plan.section,
                plan.studentId,
                plan.subjectName,
                UUID.randomUUID().toString().take(6)
            )
        }
        val ref = remedialCol.document(docId)
        val snap = FirestoreCacheConfigurator.safeGetDocument(ref)
        val existingLogs = parseAuditLogs(snap?.get("auditLogs"))
        val mergedLogs = (existingLogs + auditEntry).takeLast(120)
        val payload = mapOf(
            "ownerId" to ownerId,
            "academicSession" to plan.academicSession.ifBlank { "2026-27" },
            "studentId" to plan.studentId.trim(),
            "studentName" to plan.studentName.trim(),
            "rollNo" to plan.rollNo.trim(),
            "className" to plan.className.trim(),
            "section" to plan.section.trim(),
            "subjectName" to plan.subjectName.trim(),
            "competencyId" to plan.competencyId.trim(),
            "competencyTitle" to plan.competencyTitle.trim(),
            "identifiedLearningGap" to plan.identifiedLearningGap.trim(),
            "proposedActivity" to plan.proposedActivity.trim(),
            "remedialStrategy" to plan.remedialStrategy.trim(),
            "responsibleTeacherUid" to plan.responsibleTeacherUid.ifBlank { uid },
            "responsibleTeacherName" to plan.responsibleTeacherName.ifBlank { "Teacher" },
            "startDateIso" to plan.startDateIso.trim(),
            "targetDateIso" to plan.targetDateIso.trim(),
            "reassessmentDateIso" to plan.reassessmentDateIso.trim(),
            "baselineLevel" to plan.baselineLevel,
            "reassessedLevel" to plan.reassessedLevel,
            "baselineScorePct" to plan.baselineScorePct.coerceIn(0.0, 100.0),
            "reassessedScorePct" to plan.reassessedScorePct.coerceIn(0.0, 100.0),
            "status" to plan.status,
            "finalObservation" to plan.finalObservation.trim(),
            "auditLogs" to mergedLogs.map { auditToMap(it) },
            "createdByUid" to (snap?.getString("createdByUid")?.takeIf { it.isNotBlank() } ?: uid),
            "updatedByUid" to uid,
            "createdAt" to (snap?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
        FirestoreCachedQueryStore.invalidateCollection("competency_remedial_plans")
        docId
    }

    suspend fun deleteRemedialPlan(planId: String): Result<Unit> = runCatching {
        requireUid()
        FirestoreCacheConfigurator.awaitOfflineSafe(remedialCol.document(planId).delete())
        FirestoreCachedQueryStore.invalidateCollection("competency_remedial_plans")
    }

    private fun masterItemToMap(
        item: CompetencyMasterItem,
        uid: String,
        existingCreatedAt: Timestamp?,
        existingCreatedBy: String?
    ): Map<String, Any> = mapOf(
        "ownerId" to item.ownerId,
        "subjectName" to item.subjectName.trim(),
        "classRange" to item.classRange.ifEmpty { listOf("1", "2", "3", "4", "5", "6", "7", "8") },
        "domainColumn" to item.domainColumn,
        "subSkillGroup" to item.subSkillGroup.trim(),
        "titleHi" to item.titleHi.trim(),
        "titleEn" to item.titleEn.trim(),
        "description" to item.description.trim(),
        "schoolConfiguredTag" to item.schoolConfiguredTag.ifBlank { "SCHOOL_CONFIGURED" },
        "active" to item.active,
        "isDeleted" to item.isDeleted,
        "sortOrder" to item.sortOrder.coerceIn(0, 5000),
        "createdByUid" to (existingCreatedBy?.takeIf { it.isNotBlank() } ?: uid),
        "updatedByUid" to uid,
        "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun auditToMap(entry: CompetencyAuditEntry): Map<String, Any> = mapOf(
        "action" to entry.action,
        "actorUid" to entry.actorUid,
        "actorName" to entry.actorName,
        "actorRole" to entry.actorRole,
        "summary" to entry.summary,
        "timestampMillis" to entry.timestampMillis
    )

    private fun parseAuditLogs(raw: Any?): List<CompetencyAuditEntry> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            CompetencyAuditEntry(
                action = m["action"]?.toString().orEmpty(),
                actorUid = m["actorUid"]?.toString().orEmpty(),
                actorName = m["actorName"]?.toString().orEmpty(),
                actorRole = m["actorRole"]?.toString().orEmpty(),
                summary = m["summary"]?.toString().orEmpty(),
                timestampMillis = (m["timestampMillis"] as? Number)?.toLong() ?: 0L
            )
        }
    }

    private fun parseMasterItem(doc: DocumentSnapshot): CompetencyMasterItem? {
        val ownerId = doc.getString("ownerId") ?: return null
        val classes = (doc.get("classRange") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
        return CompetencyMasterItem(
            id = doc.id,
            ownerId = ownerId,
            subjectName = doc.getString("subjectName").orEmpty(),
            classRange = classes,
            domainColumn = doc.getString("domainColumn").orEmpty(),
            subSkillGroup = doc.getString("subSkillGroup").orEmpty(),
            titleHi = doc.getString("titleHi").orEmpty(),
            titleEn = doc.getString("titleEn").orEmpty(),
            description = doc.getString("description").orEmpty(),
            schoolConfiguredTag = doc.getString("schoolConfiguredTag") ?: "SCHOOL_CONFIGURED",
            active = doc.getBoolean("active") ?: true,
            sortOrder = (doc.get("sortOrder") as? Number)?.toInt() ?: 0,
            createdByUid = doc.getString("createdByUid").orEmpty(),
            updatedByUid = doc.getString("updatedByUid").orEmpty(),
            isDeleted = doc.getBoolean("isDeleted") ?: false,
            deletedAt = (doc.get("deletedAt") as? Number)?.toLong() ?: 0L,
            deletedByUid = doc.getString("deletedByUid").orEmpty(),
            deletedByName = doc.getString("deletedByName").orEmpty(),
            deleteReason = doc.getString("deleteReason").orEmpty(),
            restoredAt = (doc.get("restoredAt") as? Number)?.toLong() ?: 0L,
            restoredByUid = doc.getString("restoredByUid").orEmpty(),
            createdAt = doc.getTimestamp("createdAt"),
            updatedAt = doc.getTimestamp("updatedAt")
        )
    }

    private fun parseSchedule(doc: DocumentSnapshot): CompetencyAssessmentSchedule? {
        val ownerId = doc.getString("ownerId") ?: return null
        val classes = (doc.get("targetClasses") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
        return CompetencyAssessmentSchedule(
            id = doc.id,
            ownerId = ownerId,
            academicSession = doc.getString("academicSession") ?: "2026-27",
            title = doc.getString("title").orEmpty(),
            frequency = doc.getString("frequency").orEmpty(),
            targetClasses = classes,
            subjectName = doc.getString("subjectName") ?: "ALL",
            assessmentMode = doc.getString("assessmentMode").orEmpty(),
            startDateIso = doc.getString("startDateIso").orEmpty(),
            dueDateIso = doc.getString("dueDateIso").orEmpty(),
            guidanceNote = doc.getString("guidanceNote").orEmpty(),
            active = doc.getBoolean("active") ?: true,
            createdByUid = doc.getString("createdByUid").orEmpty(),
            updatedByUid = doc.getString("updatedByUid").orEmpty(),
            isDeleted = doc.getBoolean("isDeleted") ?: false,
            deletedAt = (doc.get("deletedAt") as? Number)?.toLong() ?: 0L,
            deletedByUid = doc.getString("deletedByUid").orEmpty(),
            deletedByName = doc.getString("deletedByName").orEmpty(),
            deleteReason = doc.getString("deleteReason").orEmpty(),
            restoredAt = (doc.get("restoredAt") as? Number)?.toLong() ?: 0L,
            restoredByUid = doc.getString("restoredByUid").orEmpty(),
            createdAt = doc.getTimestamp("createdAt"),
            updatedAt = doc.getTimestamp("updatedAt")
        )
    }

    private fun parseAssessment(doc: DocumentSnapshot): StudentCompetencyAssessment? {
        val ownerId = doc.getString("ownerId") ?: return null
        val scoresRaw = doc.get("competencyScores") as? List<*> ?: emptyList<Any>()
        val scores = scoresRaw.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            CompetencyRubricEntry(
                competencyId = m["competencyId"]?.toString().orEmpty(),
                competencyTitle = m["competencyTitle"]?.toString().orEmpty(),
                domainColumn = m["domainColumn"]?.toString().orEmpty(),
                level = m["level"]?.toString().orEmpty(),
                score = (m["score"] as? Number)?.toInt() ?: 0,
                observation = m["observation"]?.toString().orEmpty()
            )
        }
        val langMap = (doc.get("languageMetricLevels") as? Map<*, *>)
            ?.entries
            ?.associate { it.key.toString() to it.value.toString() }
            .orEmpty()
        val recs = (doc.get("recommendations") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
        return StudentCompetencyAssessment(
            id = doc.id,
            ownerId = ownerId,
            academicSession = doc.getString("academicSession") ?: "2026-27",
            assessmentPeriod = doc.getString("assessmentPeriod").orEmpty(),
            assessmentDateIso = doc.getString("assessmentDateIso").orEmpty(),
            className = doc.getString("className").orEmpty(),
            section = doc.getString("section").orEmpty(),
            subjectName = doc.getString("subjectName").orEmpty(),
            studentId = doc.getString("studentId").orEmpty(),
            studentName = doc.getString("studentName").orEmpty(),
            rollNo = doc.getString("rollNo").orEmpty(),
            scholarNo = doc.getString("scholarNo").orEmpty(),
            teacherUid = doc.getString("teacherUid").orEmpty(),
            teacherName = doc.getString("teacherName").orEmpty(),
            assessmentMode = doc.getString("assessmentMode").orEmpty(),
            subType = doc.getString("subType").orEmpty(),
            activityOrPassageTitle = doc.getString("activityOrPassageTitle").orEmpty(),
            promptQuestion = doc.getString("promptQuestion").orEmpty(),
            isGroupActivity = doc.getBoolean("isGroupActivity") ?: false,
            participationNote = doc.getString("participationNote").orEmpty(),
            attachmentReference = doc.getString("attachmentReference").orEmpty(),
            competencyScores = scores,
            languageMetricLevels = langMap,
            overallLevel = doc.getString("overallLevel").orEmpty(),
            obtainedMarks = (doc.get("obtainedMarks") as? Number)?.toDouble() ?: 0.0,
            maxMarks = (doc.get("maxMarks") as? Number)?.toDouble() ?: 0.0,
            teacherObservation = doc.getString("teacherObservation").orEmpty(),
            recommendations = recs,
            remarks = doc.getString("remarks").orEmpty(),
            reviewStatus = doc.getString("reviewStatus") ?: "SUBMITTED",
            reviewedByUid = doc.getString("reviewedByUid").orEmpty(),
            reviewedByName = doc.getString("reviewedByName").orEmpty(),
            reviewRemarks = doc.getString("reviewRemarks").orEmpty(),
            auditLogs = parseAuditLogs(doc.get("auditLogs")),
            createdByUid = doc.getString("createdByUid").orEmpty(),
            updatedByUid = doc.getString("updatedByUid").orEmpty(),
            createdAt = doc.getTimestamp("createdAt"),
            updatedAt = doc.getTimestamp("updatedAt")
        )
    }

    private fun parseWrittenTest(doc: DocumentSnapshot): CompetencyWrittenTest? {
        val ownerId = doc.getString("ownerId") ?: return null
        val qRaw = doc.get("questions") as? List<*> ?: emptyList<Any>()
        val questions = qRaw.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            WrittenTestQuestionDef(
                questionNumber = (m["questionNumber"] as? Number)?.toInt() ?: 1,
                maxMarks = (m["maxMarks"] as? Number)?.toDouble() ?: 2.0,
                competencyId = m["competencyId"]?.toString().orEmpty(),
                competencyTitle = m["competencyTitle"]?.toString().orEmpty(),
                domainColumn = m["domainColumn"]?.toString().orEmpty()
            )
        }
        val scoresRaw = doc.get("studentScores") as? Map<*, *> ?: emptyMap<Any, Any>()
        val studentScores = scoresRaw.entries.mapNotNull { (k, v) ->
            val m = v as? Map<*, *> ?: return@mapNotNull null
            val qMarks = (m["questionMarks"] as? Map<*, *>)
                ?.entries
                ?.mapNotNull { (qk, qv) ->
                    val num = (qv as? Number)?.toDouble() ?: return@mapNotNull null
                    qk.toString() to num
                }
                ?.toMap()
                .orEmpty()
            k.toString() to WrittenTestStudentScore(
                studentId = m["studentId"]?.toString().orEmpty().ifBlank { k.toString() },
                studentName = m["studentName"]?.toString().orEmpty(),
                rollNo = m["rollNo"]?.toString().orEmpty(),
                absent = m["absent"] as? Boolean ?: false,
                questionMarks = qMarks,
                totalObtained = (m["totalObtained"] as? Number)?.toDouble() ?: 0.0,
                percentage = (m["percentage"] as? Number)?.toDouble() ?: 0.0,
                achievementLevel = m["achievementLevel"]?.toString().orEmpty(),
                observation = m["observation"]?.toString().orEmpty(),
                updatedAtMillis = (m["updatedAtMillis"] as? Number)?.toLong() ?: 0L
            )
        }.toMap()
        return CompetencyWrittenTest(
            id = doc.id,
            ownerId = ownerId,
            academicSession = doc.getString("academicSession") ?: "2026-27",
            assessmentPeriod = doc.getString("assessmentPeriod").orEmpty(),
            testName = doc.getString("testName").orEmpty(),
            writtenType = doc.getString("writtenType").orEmpty(),
            className = doc.getString("className").orEmpty(),
            section = doc.getString("section").orEmpty(),
            subjectName = doc.getString("subjectName").orEmpty(),
            assessmentDateIso = doc.getString("assessmentDateIso").orEmpty(),
            maxMarks = (doc.get("maxMarks") as? Number)?.toDouble() ?: 20.0,
            timeAllowedMinutes = (doc.get("timeAllowedMinutes") as? Number)?.toInt() ?: 40,
            teacherUid = doc.getString("teacherUid").orEmpty(),
            teacherName = doc.getString("teacherName").orEmpty(),
            questions = questions,
            studentScores = studentScores,
            reviewStatus = doc.getString("reviewStatus") ?: "SUBMITTED",
            reviewedByUid = doc.getString("reviewedByUid").orEmpty(),
            reviewedByName = doc.getString("reviewedByName").orEmpty(),
            reviewRemarks = doc.getString("reviewRemarks").orEmpty(),
            auditLogs = parseAuditLogs(doc.get("auditLogs")),
            createdByUid = doc.getString("createdByUid").orEmpty(),
            updatedByUid = doc.getString("updatedByUid").orEmpty(),
            copiedFromSectionId = doc.getString("copiedFromSectionId").orEmpty(),
            copiedByUid = doc.getString("copiedByUid").orEmpty(),
            copiedByName = doc.getString("copiedByName").orEmpty(),
            copiedAt = doc.getTimestamp("copiedAt"),
            isDeleted = doc.getBoolean("isDeleted") ?: false,
            deletedAt = (doc.get("deletedAt") as? Number)?.toLong() ?: 0L,
            deletedByUid = doc.getString("deletedByUid").orEmpty(),
            deletedByName = doc.getString("deletedByName").orEmpty(),
            deleteReason = doc.getString("deleteReason").orEmpty(),
            restoredAt = (doc.get("restoredAt") as? Number)?.toLong() ?: 0L,
            restoredByUid = doc.getString("restoredByUid").orEmpty(),
            createdAt = doc.getTimestamp("createdAt"),
            updatedAt = doc.getTimestamp("updatedAt")
        )
    }

    private fun parseRemedialPlan(doc: DocumentSnapshot): CompetencyRemedialPlan? {
        val ownerId = doc.getString("ownerId") ?: return null
        return CompetencyRemedialPlan(
            id = doc.id,
            ownerId = ownerId,
            academicSession = doc.getString("academicSession") ?: "2026-27",
            studentId = doc.getString("studentId").orEmpty(),
            studentName = doc.getString("studentName").orEmpty(),
            rollNo = doc.getString("rollNo").orEmpty(),
            className = doc.getString("className").orEmpty(),
            section = doc.getString("section").orEmpty(),
            subjectName = doc.getString("subjectName").orEmpty(),
            competencyId = doc.getString("competencyId").orEmpty(),
            competencyTitle = doc.getString("competencyTitle").orEmpty(),
            identifiedLearningGap = doc.getString("identifiedLearningGap").orEmpty(),
            proposedActivity = doc.getString("proposedActivity").orEmpty(),
            remedialStrategy = doc.getString("remedialStrategy").orEmpty(),
            responsibleTeacherUid = doc.getString("responsibleTeacherUid").orEmpty(),
            responsibleTeacherName = doc.getString("responsibleTeacherName").orEmpty(),
            startDateIso = doc.getString("startDateIso").orEmpty(),
            targetDateIso = doc.getString("targetDateIso").orEmpty(),
            reassessmentDateIso = doc.getString("reassessmentDateIso").orEmpty(),
            baselineLevel = doc.getString("baselineLevel").orEmpty(),
            reassessedLevel = doc.getString("reassessedLevel").orEmpty(),
            baselineScorePct = (doc.get("baselineScorePct") as? Number)?.toDouble() ?: 0.0,
            reassessedScorePct = (doc.get("reassessedScorePct") as? Number)?.toDouble() ?: 0.0,
            status = doc.getString("status") ?: "PENDING",
            finalObservation = doc.getString("finalObservation").orEmpty(),
            auditLogs = parseAuditLogs(doc.get("auditLogs")),
            createdByUid = doc.getString("createdByUid").orEmpty(),
            updatedByUid = doc.getString("updatedByUid").orEmpty(),
            createdAt = doc.getTimestamp("createdAt"),
            updatedAt = doc.getTimestamp("updatedAt")
        )
    }
}
