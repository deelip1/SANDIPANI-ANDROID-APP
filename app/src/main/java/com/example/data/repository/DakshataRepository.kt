package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.DakshataCompetency
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataExam
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.DakshataRemedialPlan
import com.example.data.model.MarksAuditEntry
import com.example.data.model.MarksSheetStatus
import com.example.data.model.RemedialCompletionStatus
import com.example.data.model.StudentMarkCell
import com.example.util.DakshataCalculationEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.util.UUID

/**
 * Firestore repository for the Dakshata Tracker & Student Examination Management System (Classes 1–8).
 * Connects directly to the existing central shared school database (`R.string.firestore_database_id`)
 * with strict Code-to-Rules parity, fail-fast auth checks, and structured error reporting.
 */
class DakshataRepository(
    context: Context,
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )
) {
    private val configsCol get() = db.collection(COL_EXAM_CONFIGS)
    private val examsCol get() = db.collection(COL_EXAMS)
    private val marksSheetsCol get() = db.collection(COL_MARKS_SHEETS)
    private val competenciesCol get() = db.collection(COL_COMPETENCIES)
    private val competencyRecordsCol get() = db.collection(COL_COMPETENCY_RECORDS)
    private val remedialPlansCol get() = db.collection(COL_REMEDIAL_PLANS)
    private val publishedResultsCol get() = db.collection(COL_PUBLISHED_RESULTS)
    private val familyNotifsCol get() = db.collection(FirestoreAttendanceRepository.COLLECTION_FAMILY_NOTIFICATIONS)

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("उपयोगकर्ता साइन-इन नहीं है। कृपया पहले लॉगिन करें।")

    // =========================================================================
    // 1. SESSION-CACHED OBSERVERS (WRITE-INVALIDATED)
    // =========================================================================

    fun observeExamConfig(ownerId: String): Flow<DakshataExamConfig> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(DakshataExamConfig())
        return FirestoreCachedQueryStore.observeCachedDocument(
            cacheKey = "$COL_EXAM_CONFIGS:$cleanOwner",
            collectionGroup = COL_EXAM_CONFIGS,
            docRefProvider = { configsCol.document(cleanOwner) },
            mapper = { snap ->
                if (snap != null && snap.exists()) {
                    snap.toObject(DakshataExamConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: DakshataExamConfig(ownerId = cleanOwner)
                } else {
                    DakshataExamConfig(ownerId = cleanOwner)
                }
            }
        )
    }

    fun observeExams(ownerId: String): Flow<List<DakshataExam>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_EXAMS:$cleanOwner",
            collectionGroup = COL_EXAMS,
            queryProvider = {
                examsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(80)
            },
            mapper = { snap ->
                snap.toObjects(DakshataExam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<DakshataExam> { it.createdAt?.seconds ?: 0L }.thenBy { it.examName })
            }
        )
    }

    fun observeMarksSheets(ownerId: String): Flow<List<DakshataMarksSheet>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_MARKS_SHEETS:$cleanOwner",
            collectionGroup = COL_MARKS_SHEETS,
            queryProvider = {
                marksSheetsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .limit(100)
            },
            mapper = { snap ->
                snap.toObjects(DakshataMarksSheet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
        )
    }

    suspend fun loadMarksSheetsPage(
        ownerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 80
    ): FirestoreCachedQueryStore.FirestorePageResult<DakshataMarksSheet> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return FirestoreCachedQueryStore.FirestorePageResult(emptyList())
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "$COL_MARKS_SHEETS:$cleanOwner:page",
            collectionGroup = COL_MARKS_SHEETS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                marksSheetsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(DakshataMarksSheet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.getOrNull()
                }
            }
        )
    }

    fun observeCustomCompetencies(ownerId: String): Flow<List<DakshataCompetency>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_COMPETENCIES:$cleanOwner",
            collectionGroup = COL_COMPETENCIES,
            queryProvider = { competenciesCol.whereEqualTo("ownerId", cleanOwner) },
            mapper = { snap ->
                snap.toObjects(DakshataCompetency::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )
    }

    fun observeCompetencyRecords(ownerId: String): Flow<List<DakshataCompetencyRecord>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_COMPETENCY_RECORDS:$cleanOwner",
            collectionGroup = COL_COMPETENCY_RECORDS,
            queryProvider = {
                competencyRecordsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("assessedAtMillis", Query.Direction.DESCENDING)
                    .limit(150)
            },
            mapper = { snap ->
                snap.toObjects(DakshataCompetencyRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.assessedAtMillis }
            }
        )
    }

    suspend fun loadCompetencyRecordsPage(
        ownerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 100
    ): FirestoreCachedQueryStore.FirestorePageResult<DakshataCompetencyRecord> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return FirestoreCachedQueryStore.FirestorePageResult(emptyList())
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "$COL_COMPETENCY_RECORDS:$cleanOwner:page",
            collectionGroup = COL_COMPETENCY_RECORDS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                competencyRecordsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("assessedAtMillis", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(DakshataCompetencyRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.getOrNull()
                }
            }
        )
    }

    fun observeRemedialPlans(ownerId: String): Flow<List<DakshataRemedialPlan>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_REMEDIAL_PLANS:$cleanOwner",
            collectionGroup = COL_REMEDIAL_PLANS,
            queryProvider = {
                remedialPlansCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .limit(100)
            },
            mapper = { snap ->
                snap.toObjects(DakshataRemedialPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
        )
    }

    // =========================================================================
    // 2. CONFIGURATION & COMPETENCY BANK MUTATIONS
    // =========================================================================

    suspend fun saveExamConfig(config: DakshataExamConfig): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanOwner = config.ownerId.trim()
        require(cleanOwner.isNotBlank()) { "School ownerId required." }
        val docRef = configsCol.document(cleanOwner)
        val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to config.academicSession.trim().ifBlank { "2026-27" }.take(30),
            "competencyScaleMode" to config.scaleModeEnum.name,
            "enforcePassFail" to config.enforcePassFail,
            "enableClassRank" to config.enableClassRank,
            "remedialThresholdPercent" to config.remedialThresholdPercent.coerceIn(0.0, 100.0),
            "allowNegativeMarks" to config.allowNegativeMarks,
            "subjects" to config.resolvedSubjects.take(60).map { it.toFirestoreMap() },
            "gradeBands" to config.resolvedGradeBands.take(20).map { it.toFirestoreMap() },
            "classPolicies" to config.classPolicies,
            "customUnitTestNames" to config.customUnitTestNames.take(20),
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            if (existing != null && existing.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(payload))
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            }
            FirestoreCachedQueryStore.invalidateCollection(COL_EXAM_CONFIGS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_EXAM_CONFIGS/$cleanOwner")
            throw e
        }
    }

    suspend fun saveCustomCompetency(competency: DakshataCompetency): Result<Unit> = runCatching {
        requireUserId()
        val cleanOwner = competency.ownerId.trim()
        require(cleanOwner.isNotBlank() && competency.titleEn.isNotBlank()) { "Competency title is required." }
        val docId = competency.id.ifBlank { "comp_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val docRef = competenciesCol.document(docId)
        val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "className" to competency.className.trim().ifBlank { "ALL" }.take(20),
            "subjectName" to competency.subjectName.trim().take(80),
            "category" to competency.category.trim().ifBlank { "Core Competency" }.take(80),
            "titleEn" to competency.titleEn.trim().take(180),
            "titleHi" to competency.titleHi.trim().take(180),
            "active" to competency.active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            if (existing != null && existing.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(payload))
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            }
            FirestoreCachedQueryStore.invalidateCollection(COL_COMPETENCIES)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_COMPETENCIES/$docId")
            throw e
        }
    }

    // =========================================================================
    // 3. EXAMINATION & UNIT TEST MANAGEMENT
    // =========================================================================

    suspend fun saveExam(exam: DakshataExam, actorName: String): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanOwner = exam.ownerId.trim()
        require(cleanOwner.isNotBlank()) { "School ownerId required." }
        require(exam.examName.isNotBlank()) { "परीक्षा का नाम दर्ज करें। (Exam name required.)" }
        require(exam.maxMarks > 0.0 && exam.maxMarks <= 1000.0) { "अधिकतम अंक 1 से 1000 के बीच होने चाहिए।" }
        require(exam.passingMarks >= 0.0 && exam.passingMarks <= exam.maxMarks) { "उत्तीर्णांक अधिकतम अंक से अधिक नहीं हो सकते।" }

        val docId = exam.id.ifBlank { "exam_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val docRef = examsCol.document(docId)
        val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to exam.academicSession.trim().ifBlank { "2026-27" }.take(30),
            "examName" to exam.examName.trim().take(140),
            "examType" to exam.examTypeEnum.name,
            "unitTestNumber" to exam.unitTestNumber.coerceIn(0, 50),
            "className" to exam.className.trim().take(20),
            "section" to exam.section.trim().ifBlank { "ALL" }.take(20),
            "subjectName" to exam.subjectName.trim().take(80),
            "topicOrChapter" to exam.topicOrChapter.trim().take(200),
            "examDateDdMmYyyy" to exam.examDateDdMmYyyy.trim().take(20),
            "maxMarks" to exam.maxMarks,
            "passingMarks" to exam.passingMarks,
            "assessmentCategory" to exam.assessmentCategory.trim().ifBlank { "Summative" }.take(80),
            "durationMinutes" to exam.durationMinutes.coerceIn(0, 600),
            "marksDeadlineDdMmYyyy" to exam.marksDeadlineDdMmYyyy.trim().take(20),
            "resultPublishDateDdMmYyyy" to exam.resultPublishDateDdMmYyyy.trim().take(20),
            "competenciesTested" to exam.competenciesTested.take(40),
            "status" to exam.statusEnum.name,
            "isDeleted" to exam.isDeleted,
            "createdByUid" to (exam.createdByUid.ifBlank { uid }),
            "createdByName" to (exam.createdByName.ifBlank { actorName }).trim().take(120),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            if (existing != null && existing.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(payload))
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            }
            FirestoreCachedQueryStore.invalidateCollection(COL_EXAMS)
            docId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_EXAMS/$docId")
            throw e
        }
    }

    suspend fun countMarksForExam(
        ownerId: String,
        examId: String,
        cachedSheets: List<DakshataMarksSheet>
    ): Pair<Int, Boolean> {
        val cleanOwner = ownerId.trim()
        val cleanId = examId.trim()
        val localStudents = cachedSheets
            .filter { it.examId == cleanId }
            .sumOf { it.entries.size }
        val serverCount = if (cleanOwner.isNotBlank() && cleanId.isNotBlank()) {
            FirestoreCacheConfigurator.safeCountFromServer(
                marksSheetsCol.whereEqualTo("ownerId", cleanOwner).whereEqualTo("examId", cleanId)
            )
        } else null
        val resolved = when {
            localStudents > 0 -> localStudents
            (serverCount ?: 0L) > 0L -> serverCount!!.toInt().coerceAtLeast(1)
            else -> 0
        }
        return resolved to (serverCount != null)
    }

    suspend fun archiveExam(
        ownerId: String,
        examId: String,
        examTitle: String,
        actorName: String,
        actorRole: String,
        reason: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(examId.isNotBlank())
        try {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                examsCol.document(examId).update(
                    ExamArchiveAuditHelper.buildSoftArchivePayload(uid, actorName, reason)
                )
            )
            FirestoreCachedQueryStore.invalidateCollection(COL_EXAMS)
            ExamArchiveAuditHelper.logExamLifecycleAudit(
                db = db,
                ownerId = ownerId,
                action = com.example.data.model.AuditLogAction.EXAM_ARCHIVED,
                actorUid = uid,
                actorName = actorName,
                actorRole = actorRole,
                targetId = examId,
                targetTitle = examTitle,
                details = "Module=DAKSHATA_EXAMS; Mode=SOFT_ARCHIVE; Reason=${reason.trim().ifBlank { "Archived by authorized staff" }}"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_EXAMS/$examId")
            throw e
        }
    }

    suspend fun restoreExam(
        ownerId: String,
        examId: String,
        examTitle: String,
        actorName: String,
        actorRole: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(examId.isNotBlank())
        try {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                examsCol.document(examId).update(
                    ExamArchiveAuditHelper.buildRestorePayload(uid)
                )
            )
            FirestoreCachedQueryStore.invalidateCollection(COL_EXAMS)
            ExamArchiveAuditHelper.logExamLifecycleAudit(
                db = db,
                ownerId = ownerId,
                action = com.example.data.model.AuditLogAction.EXAM_RESTORED,
                actorUid = uid,
                actorName = actorName,
                actorRole = actorRole,
                targetId = examId,
                targetTitle = examTitle,
                details = "Module=DAKSHATA_EXAMS; Mode=RESTORED"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_EXAMS/$examId")
            throw e
        }
    }

    suspend fun permanentDeleteExam(
        ownerId: String,
        examId: String,
        examTitle: String,
        actorName: String,
        actorRole: String,
        reason: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(examId.isNotBlank())
        try {
            FirestoreCacheConfigurator.awaitOfflineSafe(examsCol.document(examId).delete())
            FirestoreCachedQueryStore.invalidateCollection(COL_EXAMS)
            ExamArchiveAuditHelper.logExamLifecycleAudit(
                db = db,
                ownerId = ownerId,
                action = com.example.data.model.AuditLogAction.EXAM_PERMANENTLY_DELETED,
                actorUid = uid,
                actorName = actorName,
                actorRole = actorRole,
                targetId = examId,
                targetTitle = examTitle,
                details = "Module=DAKSHATA_EXAMS; Mode=PERMANENT_DELETE; Reason=${reason.trim().ifBlank { "Super Admin confirmed DELETE" }}"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$COL_EXAMS/$examId")
            throw e
        }
    }

    suspend fun deleteExam(examId: String): Result<Unit> = runCatching {
        requireUserId()
        require(examId.isNotBlank())
        try {
            FirestoreCacheConfigurator.awaitOfflineSafe(examsCol.document(examId).delete())
            FirestoreCachedQueryStore.invalidateCollection(COL_EXAMS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$COL_EXAMS/$examId")
            throw e
        }
    }

    suspend fun copyExamSetupToTargetsBatch(
        ownerId: String,
        targetExams: List<DakshataExam>,
        sheetsToUpdateSetupOnly: List<DakshataMarksSheet>,
        copiedFromSectionId: String,
        actorName: String
    ): Result<Int> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "School ownerId required." }
        if (targetExams.isEmpty() && sheetsToUpdateSetupOnly.isEmpty()) return@runCatching 0

        val writes = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()
        targetExams.forEach { exam ->
            val docId = exam.id.ifBlank {
                com.example.util.ExamSectionCopyEngine.buildDeterministicDakshataExamId(
                    ownerId = cleanOwner,
                    academicSession = exam.academicSession,
                    examType = exam.examTypeEnum.name,
                    unitTestNumber = exam.unitTestNumber,
                    className = exam.className,
                    section = exam.section,
                    subjectName = exam.subjectName
                )
            }
            val ref = examsCol.document(docId)
            val existingSnap = FirestoreCacheConfigurator.safeGetDocument(ref)
            val isExisting = (existingSnap?.exists() == true) || exam.createdAt != null
            val payload = hashMapOf<String, Any>(
                "academicSession" to exam.academicSession.trim().ifBlank { "2026-27" }.take(30),
                "examName" to exam.examName.trim().take(140),
                "examType" to exam.examTypeEnum.name,
                "unitTestNumber" to exam.unitTestNumber.coerceIn(0, 50),
                "className" to exam.className.trim().take(20),
                "section" to exam.section.trim().ifBlank { "A" }.take(20),
                "subjectName" to exam.subjectName.trim().take(80),
                "topicOrChapter" to exam.topicOrChapter.trim().take(200),
                "examDateDdMmYyyy" to exam.examDateDdMmYyyy.trim().take(20),
                "maxMarks" to exam.maxMarks,
                "passingMarks" to exam.passingMarks,
                "assessmentCategory" to exam.assessmentCategory.trim().ifBlank { "Summative" }.take(80),
                "durationMinutes" to exam.durationMinutes.coerceIn(0, 600),
                "marksDeadlineDdMmYyyy" to exam.marksDeadlineDdMmYyyy.trim().take(20),
                "resultPublishDateDdMmYyyy" to exam.resultPublishDateDdMmYyyy.trim().take(20),
                "competenciesTested" to exam.competenciesTested.take(40),
                "status" to exam.statusEnum.name,
                "createdByName" to exam.createdByName.ifBlank { actorName }.trim().take(120),
                "copiedFromSectionId" to copiedFromSectionId.take(120),
                "copiedByUid" to uid,
                "copiedByName" to actorName.trim().take(120),
                "copiedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!isExisting) {
                payload["ownerId"] = cleanOwner
                payload["createdByUid"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
            }
            writes += ref to payload
        }

        // Update maxMarks/passingMarks on DRAFT/RETURNED sheets via merge WITHOUT overwriting `entries`!
        sheetsToUpdateSetupOnly.forEach { sheet ->
            if (sheet.id.isBlank() || !sheet.statusEnum.isTeacherEditable) return@forEach
            val patch = hashMapOf<String, Any>(
                "maxMarks" to sheet.maxMarks,
                "passingMarks" to sheet.passingMarks,
                "updatedByUid" to uid,
                "copiedFromSectionId" to copiedFromSectionId.take(120),
                "copiedByUid" to uid,
                "copiedByName" to actorName.trim().take(120),
                "copiedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            writes += marksSheetsCol.document(sheet.id) to patch
        }

        try {
            val writeOps = writes.map { (ref, payload) ->
                FirestoreCacheConfigurator.BatchWriteOp.Set(ref, payload, merge = true)
            }
            FirestoreCacheConfigurator.commitBatchedWrites(db, writeOps, chunkSize = 380)
            FirestoreCachedQueryStore.invalidateCollection(COL_EXAMS)
            if (sheetsToUpdateSetupOnly.isNotEmpty()) {
                FirestoreCachedQueryStore.invalidateCollection(COL_MARKS_SHEETS)
            }
            targetExams.size
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, COL_EXAMS)
            throw e
        }
    }

    // =========================================================================
    // 4. MARKS ENTRY, APPROVAL WORKFLOW, LOCKING & AUDIT LOG
    // =========================================================================

    suspend fun saveMarksSheet(
        ownerId: String,
        exam: DakshataExam,
        className: String,
        section: String,
        subjectName: String,
        entries: Map<String, StudentMarkCell>,
        targetStatus: MarksSheetStatus,
        actorName: String,
        existingSheet: DakshataMarksSheet?,
        auditEntriesToAppend: List<MarksAuditEntry> = emptyList(),
        reviewRemarks: String? = null
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        val sheetId = existingSheet?.id?.ifBlank { null }
            ?: DakshataCalculationEngine.buildDeterministicSheetId(
                ownerId = cleanOwner,
                academicSession = exam.academicSession,
                examId = exam.id.ifBlank { exam.examName },
                className = className,
                section = section,
                subjectName = subjectName
            )
        val docRef = marksSheetsCol.document(sheetId)
        val snap = FirestoreCacheConfigurator.safeGetDocument(docRef)
        val nowMillis = System.currentTimeMillis()

        val serializedEntries: Map<String, Map<String, Any>> = entries.entries
            .take(400)
            .associate { (stuId, cell) -> stuId to cell.toFirestoreMap() }

        val mergedAudit = buildList {
            existingSheet?.auditHistory?.forEach { add(it) }
            auditEntriesToAppend.forEach { add(it.toFirestoreMap()) }
        }.takeLast(300)

        val submittedUid = if (targetStatus == MarksSheetStatus.SUBMITTED) uid else existingSheet?.submittedByUid.orEmpty()
        val submittedName = if (targetStatus == MarksSheetStatus.SUBMITTED) actorName.take(120) else existingSheet?.submittedByName.orEmpty()
        val submittedAt = if (targetStatus == MarksSheetStatus.SUBMITTED) nowMillis else existingSheet?.submittedAtMillis ?: 0L

        val isReviewAction = targetStatus in listOf(
            MarksSheetStatus.APPROVED,
            MarksSheetStatus.REJECTED,
            MarksSheetStatus.RETURNED,
            MarksSheetStatus.PUBLISHED
        )
        val reviewedUid = if (isReviewAction) uid else existingSheet?.reviewedByUid.orEmpty()
        val reviewedName = if (isReviewAction) actorName.take(120) else existingSheet?.reviewedByName.orEmpty()
        val finalRemarks = reviewRemarks ?: existingSheet?.reviewRemarks.orEmpty()
        val wasPublished = existingSheet?.statusEnum == MarksSheetStatus.PUBLISHED
        val nextVersion = if (wasPublished && targetStatus == MarksSheetStatus.PUBLISHED) {
            (existingSheet?.versionNumber ?: 1) + 1
        } else {
            (existingSheet?.versionNumber ?: 1).coerceAtLeast(1)
        }
        val publishedUid = if (targetStatus == MarksSheetStatus.PUBLISHED) uid else existingSheet?.publishedByUid.orEmpty()
        val publishedName = if (targetStatus == MarksSheetStatus.PUBLISHED) actorName.take(120) else existingSheet?.publishedByName.orEmpty()
        val publishedAt = if (targetStatus == MarksSheetStatus.PUBLISHED) nowMillis else existingSheet?.publishedAtMillis ?: 0L

        val lockedUid = when (targetStatus) {
            MarksSheetStatus.LOCKED -> uid
            MarksSheetStatus.DRAFT, MarksSheetStatus.RETURNED, MarksSheetStatus.REJECTED -> ""
            else -> existingSheet?.lockedByUid.orEmpty()
        }
        val lockedAt = when (targetStatus) {
            MarksSheetStatus.LOCKED -> nowMillis
            MarksSheetStatus.DRAFT, MarksSheetStatus.RETURNED, MarksSheetStatus.REJECTED -> 0L
            else -> existingSheet?.lockedAtMillis ?: 0L
        }

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to exam.academicSession.trim().ifBlank { "2026-27" }.take(30),
            "examId" to exam.id.ifBlank { exam.examName }.take(140),
            "examName" to exam.examName.trim().take(140),
            "examType" to exam.examTypeEnum.name,
            "className" to className.trim().take(20),
            "section" to section.trim().take(20),
            "subjectName" to subjectName.trim().take(80),
            "maxMarks" to exam.maxMarks,
            "passingMarks" to exam.passingMarks,
            "status" to targetStatus.name,
            "submittedByUid" to submittedUid,
            "submittedByName" to submittedName,
            "submittedAtMillis" to submittedAt,
            "reviewedByUid" to reviewedUid,
            "reviewedByName" to reviewedName,
            "reviewRemarks" to finalRemarks.trim().take(500),
            "publishedByUid" to publishedUid,
            "publishedByName" to publishedName,
            "publishedAtMillis" to publishedAt,
            "versionNumber" to nextVersion,
            "lockedByUid" to lockedUid,
            "lockedAtMillis" to lockedAt,
            "entries" to serializedEntries,
            "auditHistory" to mergedAudit,
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            if (snap != null && snap.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(payload))
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            }
            FirestoreCachedQueryStore.invalidateCollection(COL_MARKS_SHEETS)
            if (targetStatus == MarksSheetStatus.PUBLISHED) {
                val savedSheet = DakshataMarksSheet(
                    id = sheetId,
                    ownerId = cleanOwner,
                    academicSession = exam.academicSession.trim().ifBlank { "2026-27" },
                    examId = exam.id.ifBlank { exam.examName },
                    examName = exam.examName.trim(),
                    examType = exam.examTypeEnum.name,
                    className = className.trim(),
                    section = section.trim(),
                    subjectName = subjectName.trim(),
                    maxMarks = exam.maxMarks,
                    passingMarks = exam.passingMarks,
                    status = targetStatus.name,
                    reviewedByUid = reviewedUid,
                    reviewedByName = reviewedName,
                    publishedByUid = publishedUid,
                    publishedByName = publishedName,
                    publishedAtMillis = publishedAt,
                    versionNumber = nextVersion,
                    entries = serializedEntries
                )
                syncPublishedStudentResults(
                    ownerId = cleanOwner,
                    sheet = savedSheet,
                    publisherUid = uid,
                    publisherName = actorName,
                    publishedAtMillis = nowMillis,
                    versionNumber = nextVersion,
                    correctionNote = finalRemarks
                )
                FirestoreCachedQueryStore.invalidateCollection(COL_PUBLISHED_RESULTS)
                FirestoreCachedQueryStore.invalidateCollection(FirestoreAttendanceRepository.COLLECTION_FAMILY_NOTIFICATIONS)
            }
            sheetId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_MARKS_SHEETS/$sheetId")
            throw e
        }
    }

    suspend fun transitionMarksSheetStatus(
        sheet: DakshataMarksSheet,
        newStatus: MarksSheetStatus,
        actorName: String,
        remarks: String = "",
        auditReason: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(sheet.id.isNotBlank()) { "Marks sheet ID missing." }
        val nowMillis = System.currentTimeMillis()

        val updatedAudit = sheet.auditHistory.toMutableList()
        if (auditReason.isNotBlank() || sheet.statusEnum == MarksSheetStatus.LOCKED) {
            updatedAudit.add(
                MarksAuditEntry(
                    studentId = "SHEET_STATUS",
                    studentName = "${sheet.examName} (${sheet.className}-${sheet.section} ${sheet.subjectName})",
                    previousMarks = sheet.statusEnum.name,
                    newMarks = newStatus.name,
                    actorUid = uid,
                    actorName = actorName,
                    reason = auditReason.ifBlank { remarks }.ifBlank { "Status updated by Principal/Admin" },
                    timestampMillis = nowMillis
                ).toFirestoreMap()
            )
        }

        val nextVersion = if (newStatus == MarksSheetStatus.PUBLISHED && sheet.publishedAtMillis > 0L) {
            sheet.versionNumber.coerceAtLeast(1) + 1
        } else {
            sheet.versionNumber.coerceAtLeast(1)
        }

        val updates = hashMapOf<String, Any>(
            "status" to newStatus.name,
            "reviewedByUid" to uid,
            "reviewedByName" to actorName.trim().take(120),
            "reviewRemarks" to remarks.trim().take(500),
            "versionNumber" to nextVersion,
            "auditHistory" to updatedAudit.takeLast(300),
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (newStatus == MarksSheetStatus.PUBLISHED) {
            updates["publishedByUid"] = uid
            updates["publishedByName"] = actorName.trim().take(120)
            updates["publishedAtMillis"] = nowMillis
        } else if (newStatus == MarksSheetStatus.LOCKED) {
            updates["lockedByUid"] = uid
            updates["lockedAtMillis"] = nowMillis
        } else if (newStatus == MarksSheetStatus.RETURNED || newStatus == MarksSheetStatus.DRAFT || newStatus == MarksSheetStatus.REJECTED) {
            updates["lockedByUid"] = ""
            updates["lockedAtMillis"] = 0L
        }

        try {
            FirestoreCacheConfigurator.awaitOfflineSafe(marksSheetsCol.document(sheet.id).update(updates))
            FirestoreCachedQueryStore.invalidateCollection(COL_MARKS_SHEETS)
            if (newStatus == MarksSheetStatus.PUBLISHED) {
                syncPublishedStudentResults(
                    ownerId = sheet.ownerId,
                    sheet = sheet.copy(
                        status = MarksSheetStatus.PUBLISHED.name,
                        reviewedByUid = uid,
                        reviewedByName = actorName.trim().take(120),
                        publishedByUid = uid,
                        publishedByName = actorName.trim().take(120),
                        publishedAtMillis = nowMillis,
                        versionNumber = nextVersion
                    ),
                    publisherUid = uid,
                    publisherName = actorName.trim().take(120),
                    publishedAtMillis = nowMillis,
                    versionNumber = nextVersion,
                    correctionNote = auditReason.ifBlank { remarks }
                )
                FirestoreCachedQueryStore.invalidateCollection(COL_PUBLISHED_RESULTS)
                FirestoreCachedQueryStore.invalidateCollection(FirestoreAttendanceRepository.COLLECTION_FAMILY_NOTIFICATIONS)
            } else if (sheet.statusEnum == MarksSheetStatus.PUBLISHED &&
                (newStatus == MarksSheetStatus.RETURNED || newStatus == MarksSheetStatus.REJECTED || newStatus == MarksSheetStatus.DRAFT)
            ) {
                unpublishStudentResultsForSheet(sheet.ownerId, sheet)
                FirestoreCachedQueryStore.invalidateCollection(COL_PUBLISHED_RESULTS)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_MARKS_SHEETS/${sheet.id}")
            throw e
        }
    }

    private suspend fun syncPublishedStudentResults(
        ownerId: String,
        sheet: DakshataMarksSheet,
        publisherUid: String,
        publisherName: String,
        publishedAtMillis: Long,
        versionNumber: Int,
        correctionNote: String
    ) {
        if (ownerId.isBlank() || sheet.entries.isEmpty()) return
        val studentsById = runCatching {
            FirestoreCacheConfigurator.safeGetQuery(
                db.collection("students")
                    .whereEqualTo("ownerId", ownerId)
                    .whereEqualTo("className", sheet.className.trim())
                    .whereEqualTo("section", sheet.section.trim())
            )
                ?.toObjects(com.example.data.model.Student::class.java)
                ?.associateBy { it.id }
                .orEmpty()
        }.getOrDefault(emptyMap())
        val config = runCatching {
            FirestoreCacheConfigurator.safeGetDocument(configsCol.document(ownerId))
                ?.toObject(DakshataExamConfig::class.java)
        }.getOrNull() ?: DakshataExamConfig(ownerId = ownerId)

        val publishedList = com.example.util.ExamResultApprovalEngine.buildPublishedResultsForSheet(
            ownerId = ownerId,
            sheet = sheet,
            studentsById = studentsById,
            examConfig = config,
            publisherUid = publisherUid,
            publisherName = publisherName,
            publishedAtMillis = publishedAtMillis,
            nextVersionNumber = versionNumber,
            correctionNote = correctionNote
        )
        val istDateTime = com.example.util.IstDateTimeHelper.formatTimestampIst(publishedAtMillis)
        val todayIso = com.example.util.IstDateTimeHelper.todayIsoIst(publishedAtMillis)

        val publishOps = mutableListOf<FirestoreCacheConfigurator.BatchWriteOp>()
        publishedList.forEach { res ->
            val payload = hashMapOf<String, Any>(
                "ownerId" to res.ownerId,
                "academicSession" to res.academicSession,
                "examId" to res.examId,
                "examName" to res.examName,
                "examType" to res.examType,
                "sheetId" to res.sheetId,
                "studentId" to res.studentId,
                "studentName" to res.studentName,
                "admissionNo" to res.admissionNo,
                "className" to res.className,
                "section" to res.section,
                "subjectName" to res.subjectName,
                "markStatus" to res.markStatus,
                "marksObtained" to res.marksObtained,
                "maxMarks" to res.maxMarks,
                "passingMarks" to res.passingMarks,
                "percentage" to res.percentage,
                "grade" to res.grade,
                "remark" to res.remark,
                "published" to true,
                "versionNumber" to res.versionNumber,
                "approvedByUid" to res.approvedByUid,
                "approvedByName" to res.approvedByName,
                "publishedByUid" to res.publishedByUid,
                "publishedByName" to res.publishedByName,
                "publishedAtMillis" to res.publishedAtMillis,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (res.correctionHistory.isNotEmpty()) {
                payload["correctionHistory"] = FieldValue.arrayUnion(*res.correctionHistory.toTypedArray())
            }
            publishOps.add(
                FirestoreCacheConfigurator.BatchWriteOp.Set(
                    ref = publishedResultsCol.document(res.id),
                    data = payload,
                    merge = true
                )
            )

            val stu = studentsById[res.studentId]
            val recipients = buildList {
                stu?.linkedParentUids?.forEach { if (it.isNotBlank()) add(it.trim()) }
                stu?.linkedStudentUid?.takeIf { it.isNotBlank() }?.let { add(it.trim()) }
            }.distinct().take(20)
            val notifId = "res_${res.id}_v${res.versionNumber}".take(120)
            publishOps.add(
                FirestoreCacheConfigurator.BatchWriteOp.Set(
                    ref = familyNotifsCol.document(notifId),
                    data = mapOf(
                        "ownerId" to ownerId,
                        "studentId" to res.studentId,
                        "studentName" to res.studentName.ifBlank { "Student" },
                        "className" to res.className,
                        "section" to res.section,
                        "dateIso" to todayIso,
                        "eventType" to com.example.data.model.FamilyNotificationType.RESULT_PUBLISHED.name,
                        "title" to "परीक्षा परिणाम प्रकाशित • ${res.examName}",
                        "message" to "${res.studentName.ifBlank { "विद्यार्थी" }} (${res.className}-${res.section}) का ${res.examName} (${res.subjectName}) परिणाम प्राचार्य द्वारा प्रकाशित कर दिया गया है।",
                        "attendanceStatus" to "",
                        "supersededStatus" to "",
                        "recipientUids" to recipients,
                        "readByUids" to emptyList<String>(),
                        "timezone" to com.example.data.model.SCHOOL_TIMEZONE_ID,
                        "dateTimeIst" to istDateTime,
                        "createdAtMillis" to publishedAtMillis,
                        "updatedAtMillis" to publishedAtMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    merge = true
                )
            )
        }
        runCatching { FirestoreCacheConfigurator.commitBatchedWrites(db, publishOps, chunkSize = 240) }
    }

    private suspend fun unpublishStudentResultsForSheet(ownerId: String, sheet: DakshataMarksSheet) {
        if (ownerId.isBlank() || sheet.entries.isEmpty()) return
        val unpublishOps = sheet.entries.keys.map { studentId ->
            val docId = com.example.util.ExamResultApprovalEngine.buildPublishedResultDocId(
                ownerId = ownerId,
                examId = sheet.examId,
                subjectName = sheet.subjectName,
                studentId = studentId
            )
            FirestoreCacheConfigurator.BatchWriteOp.Set(
                ref = publishedResultsCol.document(docId),
                data = mapOf(
                    "published" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                merge = true
            )
        }
        runCatching { FirestoreCacheConfigurator.commitBatchedWrites(db, unpublishOps, chunkSize = 360) }
    }

    // =========================================================================
    // 5. DAKSHATA COMPETENCY ASSESSMENT RECORDS
    // =========================================================================

    suspend fun saveCompetencyRecord(record: DakshataCompetencyRecord, actorName: String): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanOwner = record.ownerId.trim()
        require(cleanOwner.isNotBlank() && record.studentId.isNotBlank()) { "Student & school owner required." }
        val docId = record.id.ifBlank { "cr_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val docRef = competencyRecordsCol.document(docId)
        val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
        val nowMillis = System.currentTimeMillis()

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to record.academicSession.trim().ifBlank { "2026-27" }.take(30),
            "studentId" to record.studentId.trim().take(128),
            "studentName" to record.studentName.trim().take(140),
            "className" to record.className.trim().take(20),
            "section" to record.section.trim().take(20),
            "subjectName" to record.subjectName.trim().take(80),
            "competencyId" to record.competencyId.trim().take(128),
            "competencyTitle" to record.competencyTitle.trim().take(200),
            "assessmentDateDdMmYyyy" to record.assessmentDateDdMmYyyy.trim().take(20),
            "assessmentMethod" to record.assessmentMethod.trim().ifBlank { "Classroom activity" }.take(60),
            "level" to record.level.coerceIn(1, 4),
            "remarks" to record.remarks.trim().take(500),
            "evidenceNote" to record.evidenceNote.trim().take(500),
            "assessedByUid" to uid,
            "assessedByName" to actorName.trim().take(120),
            "assessedAtMillis" to nowMillis,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            if (existing != null && existing.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(payload))
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            }
            FirestoreCachedQueryStore.invalidateCollection(COL_COMPETENCY_RECORDS)
            docId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_COMPETENCY_RECORDS/$docId")
            throw e
        }
    }

    // =========================================================================
    // 6. REMEDIAL TEACHING PLANS & REASSESSMENT IMPROVEMENT
    // =========================================================================

    suspend fun saveRemedialPlan(plan: DakshataRemedialPlan, actorName: String): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanOwner = plan.ownerId.trim()
        require(cleanOwner.isNotBlank() && plan.studentId.isNotBlank()) { "Student required for remedial plan." }
        val docId = plan.id.ifBlank { "rem_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val docRef = remedialPlansCol.document(docId)
        val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "academicSession" to plan.academicSession.trim().ifBlank { "2026-27" }.take(30),
            "studentId" to plan.studentId.trim().take(128),
            "studentName" to plan.studentName.trim().take(140),
            "className" to plan.className.trim().take(20),
            "section" to plan.section.trim().take(20),
            "subjectName" to plan.subjectName.trim().take(80),
            "triggerReason" to plan.triggerReason.trim().take(240),
            "activityType" to plan.activityTypeEnum.name,
            "activityDescription" to plan.activityDescription.trim().take(500),
            "assignedDateDdMmYyyy" to plan.assignedDateDdMmYyyy.trim().take(20),
            "teacherUid" to plan.teacherUid.ifBlank { uid },
            "teacherName" to plan.teacherName.ifBlank { actorName }.trim().take(120),
            "completionStatus" to plan.statusEnum.name,
            "initialCompetencyLevel" to plan.initialCompetencyLevel.coerceIn(0, 4),
            "reassessmentCompetencyLevel" to plan.reassessmentCompetencyLevel.coerceIn(0, 4),
            "reassessmentMarksPercent" to plan.reassessmentMarksPercent.coerceIn(0.0, 100.0),
            "improvementNote" to plan.improvementNote.trim().take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            if (existing != null && existing.exists()) {
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(payload))
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            }
            FirestoreCachedQueryStore.invalidateCollection(COL_REMEDIAL_PLANS)
            docId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_REMEDIAL_PLANS/$docId")
            throw e
        }
    }

    suspend fun updateRemedialProgress(
        planId: String,
        newStatus: RemedialCompletionStatus,
        reassessmentLevel: Int,
        reassessmentPercent: Double,
        improvementNote: String
    ): Result<Unit> = runCatching {
        requireUserId()
        require(planId.isNotBlank())
        try {
            FirestoreCacheConfigurator.awaitOfflineSafe(
                remedialPlansCol.document(planId).update(
                    mapOf(
                        "completionStatus" to newStatus.name,
                        "reassessmentCompetencyLevel" to reassessmentLevel.coerceIn(0, 4),
                        "reassessmentMarksPercent" to reassessmentPercent.coerceIn(0.0, 100.0),
                        "improvementNote" to improvementNote.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            FirestoreCachedQueryStore.invalidateCollection(COL_REMEDIAL_PLANS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_REMEDIAL_PLANS/$planId")
            throw e
        }
    }

    companion object {
        const val COL_EXAM_CONFIGS = "dakshata_exam_configs"
        const val COL_EXAMS = "dakshata_exams"
        const val COL_MARKS_SHEETS = "dakshata_marks_sheets"
        const val COL_COMPETENCIES = "dakshata_competencies"
        const val COL_COMPETENCY_RECORDS = "dakshata_competency_records"
        const val COL_REMEDIAL_PLANS = "dakshata_remedial_plans"
        const val COL_PUBLISHED_RESULTS = "published_student_results"
    }
}
