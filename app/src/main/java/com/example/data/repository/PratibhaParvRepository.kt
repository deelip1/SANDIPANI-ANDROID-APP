package com.example.data.repository

import android.util.Log
import com.example.data.model.PratibhaParvAuditEntry
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvExamStatus
import com.example.data.model.PratibhaParvGradeBand
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvQuestionSupportNote
import com.example.data.model.PratibhaParvRemedialPlan
import com.example.data.model.PratibhaParvRemedialStatus
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetStatus
import com.example.data.model.PratibhaParvSnapshot
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.buildStablePratibhaSheetId
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.WriteSyncOutcome
import com.example.util.ExamSectionCopyEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

data class PratibhaBatchCopyResult(
    val updatedExams: List<PratibhaParvExam>,
    val updatedSheets: List<PratibhaParvSheet>,
    val writeOutcome: WriteSyncOutcome,
    val verifiedExamCount: Int
)

/**
 * Firestore repository for Pratibha Parv 2026 Examination, Question Paper Configuration,
 * Learning Outcome Master, Question-Wise Marks Sheets, and Remedial Improvement Plans.
 *
 * Always uses the named Firestore database instance injected from `R.string.firestore_database_id`.
 */
class PratibhaParvRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val TAG = "PratibhaParvRepo"
        const val COL_EXAMS = "pratibha_parv_exams"
        const val COL_LOS = "pratibha_parv_los"
        const val COL_SHEETS = "pratibha_parv_sheets"
        const val COL_REMEDIAL = "pratibha_parv_remedial"
        const val COL_SNAPSHOTS = "pratibha_parv_snapshots"

        fun formatPermissionAwareError(
            operation: String,
            collection: String,
            err: Throwable?,
            fallback: String,
            isWriteOperation: Boolean = true,
            isAdminActor: Boolean = false
        ): String? {
            val raw = err?.message.orEmpty()
            val isPermDenied = raw.contains("PERMISSION_DENIED", ignoreCase = true) ||
                raw.contains("Missing or insufficient permissions", ignoreCase = true) ||
                (err is com.google.firebase.firestore.FirebaseFirestoreException &&
                    err.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED)
            if (isPermDenied) {
                if (isAdminActor) {
                    Log.w(
                        TAG,
                        "Admin diagnostic [PERMISSION_DENIED] op=$operation col=$collection — check published firestore.rules and users/{uid} role/override document."
                    )
                }
                return if (isAdminActor) {
                    "अनुमति अस्वीकृत ($collection • $operation) — कृपया सुनिश्चित करें कि नवीनतम firestore.rules प्रकाशित हैं और users/{uid} भूमिका/ओवरराइड सही है।"
                } else {
                    "अनुमति अस्वीकृत ($collection • $operation) — भूमिका या अनुमत सेक्शन से बाहर। कृपया Admin/Principal से संपर्क करें।"
                }
            }
            return FirestoreCacheConfigurator.formatOfflineSafeError(err, fallback, isWriteOperation = isWriteOperation)
        }
    }

    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("प्रमाणीकरण आवश्यक है — कृपया पुनः साइन-इन करें।")

    private fun logFirestoreError(op: String, path: String, err: Throwable) {
        Log.e(
            TAG,
            """{"operation":"$op","path":"$path","uid":"${auth.currentUser?.uid.orEmpty()}","error":"${err.message?.replace("\"", "'")}"}""",
            err
        )
    }

    // --- SESSION-CACHED OBSERVERS (WRITE-INVALIDATED) ---

    fun observeExams(ownerId: String): Flow<List<PratibhaParvExam>> {
        if (ownerId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) {
            return flowOf(emptyList())
        }
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_EXAMS:${ownerId.trim()}",
            collectionGroup = COL_EXAMS,
            queryProvider = {
                db.collection(COL_EXAMS)
                    .whereEqualTo("ownerId", ownerId)
                    .orderBy("examYear", Query.Direction.DESCENDING)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .limit(100)
            },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching { parseExam(doc) }.getOrNull()
                }.sortedWith(
                    compareByDescending<PratibhaParvExam> { it.examYear }
                        .thenBy { it.className.toIntOrNull() ?: 99 }
                        .thenBy { it.section }
                        .thenBy { it.subjectName }
                )
            },
            onError = { logFirestoreError("list", COL_EXAMS, it) }
        )
    }

    fun observeLearningOutcomes(ownerId: String): Flow<List<PratibhaParvLearningOutcome>> {
        if (ownerId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) {
            return flowOf(emptyList())
        }
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_LOS:${ownerId.trim()}",
            collectionGroup = COL_LOS,
            queryProvider = { db.collection(COL_LOS).whereEqualTo("ownerId", ownerId) },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            PratibhaParvLearningOutcome::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                }.sortedWith(
                    compareBy<PratibhaParvLearningOutcome> { it.className.toIntOrNull() ?: 99 }
                        .thenBy { it.subjectName }
                        .thenBy { it.loCode }
                )
            },
            onError = { logFirestoreError("list", COL_LOS, it) }
        )
    }

    fun observeSheets(ownerId: String): Flow<List<PratibhaParvSheet>> {
        if (ownerId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) {
            return flowOf(emptyList())
        }
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_SHEETS:${ownerId.trim()}",
            collectionGroup = COL_SHEETS,
            queryProvider = {
                db.collection(COL_SHEETS)
                    .whereEqualTo("ownerId", ownerId)
                    .orderBy("examYear", Query.Direction.DESCENDING)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .limit(100)
            },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching { parseSheet(doc) }.getOrNull()
                }.sortedWith(
                    compareByDescending<PratibhaParvSheet> { it.examYear }
                        .thenBy { it.className.toIntOrNull() ?: 99 }
                        .thenBy { it.section }
                        .thenBy { it.subjectName }
                )
            },
            onError = { logFirestoreError("list", COL_SHEETS, it) }
        )
    }

    suspend fun loadSheetsPage(
        ownerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 80
    ): FirestoreCachedQueryStore.FirestorePageResult<PratibhaParvSheet> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank() || auth.currentUser?.uid.isNullOrBlank()) {
            return FirestoreCachedQueryStore.FirestorePageResult(emptyList(), null, false)
        }
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "${COL_SHEETS}_page:$cleanOwner",
            collectionGroup = COL_SHEETS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                db.collection(COL_SHEETS)
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("examYear", Query.Direction.DESCENDING)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
            },
            docListMapper = { docs -> docs.mapNotNull { doc -> runCatching { parseSheet(doc) }.getOrNull() } },
            onError = { logFirestoreError("paginate", COL_SHEETS, it) }
        )
    }

    fun observeRemedialPlans(ownerId: String): Flow<List<PratibhaParvRemedialPlan>> {
        if (ownerId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) {
            return flowOf(emptyList())
        }
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_REMEDIAL:${ownerId.trim()}",
            collectionGroup = COL_REMEDIAL,
            queryProvider = { db.collection(COL_REMEDIAL).whereEqualTo("ownerId", ownerId) },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            PratibhaParvRemedialPlan::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                }.sortedWith(
                    compareBy<PratibhaParvRemedialPlan> { it.className.toIntOrNull() ?: 99 }
                        .thenBy { it.section }
                        .thenBy { it.subjectName }
                        .thenBy { it.questionNumber }
                )
            },
            onError = { logFirestoreError("list", COL_REMEDIAL, it) }
        )
    }

    fun observeSnapshots(ownerId: String): Flow<List<PratibhaParvSnapshot>> {
        if (ownerId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) {
            return flowOf(emptyList())
        }
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_SNAPSHOTS:${ownerId.trim()}",
            collectionGroup = COL_SNAPSHOTS,
            queryProvider = {
                db.collection(COL_SNAPSHOTS)
                    .whereEqualTo("ownerId", ownerId)
                    .orderBy("savedAt", Query.Direction.DESCENDING)
                    .limit(40)
            },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching { parseSnapshot(doc) }.getOrNull()
                }.sortedByDescending { it.savedAt?.toDate()?.time ?: 0L }
            },
            onError = { logFirestoreError("list", COL_SNAPSHOTS, it) }
        )
    }

    // --- EXAM & QUESTION PAPER CONFIGURATION ---

    suspend fun saveExam(ownerId: String, exam: PratibhaParvExam): Result<String> {
        val docId = exam.id.ifBlank {
            ExamSectionCopyEngine.buildCopiedPratibhaExamId(
                examYear = exam.examYear,
                className = exam.className,
                targetSection = exam.section,
                subjectName = exam.subjectName
            ).take(100)
        }
        val path = "$COL_EXAMS/$docId"
        return try {
            val uid = requireUid()
            val ref = db.collection(COL_EXAMS).document(docId)
            val existing = FirestoreCacheConfigurator.safeGetDocument(ref)
            val isExistingDoc = existing?.exists() == true
            val cleanQuestions = exam.effectiveQuestions
                .distinctBy { it.questionNumber }
                .sortedBy { it.questionNumber }
            val totalMax = cleanQuestions.sumOf { it.maxMarks }.coerceAtLeast(1.0)
            val cleanBands = exam.effectiveGradeBands

            val payload = hashMapOf<String, Any>(
                "academicSession" to exam.academicSession.trim().ifBlank { "2026-27" },
                "examYear" to exam.examYear.coerceIn(2020, 2100),
                "examName" to exam.examName.trim().ifBlank { "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)" }.take(160),
                "className" to exam.className.trim(),
                "section" to exam.section.trim().uppercase(),
                "subjectName" to exam.subjectName.trim().take(100),
                "examDateIso" to exam.examDateIso.trim().take(20),
                "teacherUid" to exam.teacherUid.trim().take(128),
                "teacherName" to exam.teacherName.trim().take(120),
                "allowDecimalMarks" to exam.allowDecimalMarks,
                "totalEnrolledCount" to exam.totalEnrolledCount.coerceIn(0, 500),
                "totalPresentCount" to exam.totalPresentCount.coerceIn(0, 500),
                "totalAbsentCount" to exam.totalAbsentCount.coerceIn(0, 500),
                "status" to PratibhaParvExamStatus.safeValueOf(exam.status).name,
                "totalMaxMarks" to totalMax,
                "questions" to cleanQuestions.map { it.toMap() },
                "gradeBands" to cleanBands.map { it.toMap() },
                "isDeleted" to exam.isDeleted,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!isExistingDoc) {
                payload["ownerId"] = ownerId
                payload["createdByUid"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload, SetOptions.merge()))
            FirestoreCachedQueryStore.invalidateCollection(COL_EXAMS)
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("write", path, e)
            Result.failure(e)
        }
    }

    suspend fun countMarksForExam(
        ownerId: String,
        examId: String,
        cachedSheets: List<PratibhaParvSheet>
    ): Pair<Int, Boolean> {
        val cleanOwner = ownerId.trim()
        val cleanId = examId.trim()
        val localCount = cachedSheets
            .filter { it.examId == cleanId }
            .sumOf { sheet ->
                sheet.studentEntries.values.count { entry ->
                    entry.absent || entry.questionMarks.values.any { v -> v.trim().isNotBlank() }
                }
            }
        val serverSheetCount = if (cleanOwner.isNotBlank() && cleanId.isNotBlank()) {
            FirestoreCacheConfigurator.safeCountFromServer(
                db.collection(COL_SHEETS)
                    .whereEqualTo("ownerId", cleanOwner)
                    .whereEqualTo("examId", cleanId)
            )
        } else null
        val resolved = when {
            localCount > 0 -> localCount
            (serverSheetCount ?: 0L) > 0L -> serverSheetCount!!.toInt().coerceAtLeast(1)
            else -> 0
        }
        return resolved to (serverSheetCount != null)
    }

    suspend fun archiveExam(
        ownerId: String,
        examId: String,
        examTitle: String,
        actorName: String,
        actorRole: String,
        reason: String
    ): Result<Unit> {
        val path = "$COL_EXAMS/$examId"
        return try {
            val uid = requireUid()
            val payload = ExamArchiveAuditHelper.buildSoftArchivePayload(uid, actorName, reason)
            FirestoreCacheConfigurator.awaitOfflineSafe(db.collection(COL_EXAMS).document(examId).update(payload))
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
                details = "Module=PRATIBHA_PARV; Mode=SOFT_ARCHIVE; Reason=${reason.trim().ifBlank { "Archived by authorized staff" }}"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("archive", path, e)
            Result.failure(e)
        }
    }

    suspend fun restoreExam(
        ownerId: String,
        examId: String,
        examTitle: String,
        actorName: String,
        actorRole: String
    ): Result<Unit> {
        val path = "$COL_EXAMS/$examId"
        return try {
            val uid = requireUid()
            val payload = ExamArchiveAuditHelper.buildRestorePayload(uid)
            FirestoreCacheConfigurator.awaitOfflineSafe(db.collection(COL_EXAMS).document(examId).update(payload))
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
                details = "Module=PRATIBHA_PARV; Mode=RESTORED"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("restore", path, e)
            Result.failure(e)
        }
    }

    suspend fun permanentDeleteExam(
        ownerId: String,
        examId: String,
        examTitle: String,
        actorName: String,
        actorRole: String,
        reason: String = ""
    ): Result<Unit> {
        val path = "$COL_EXAMS/$examId"
        return try {
            val uid = requireUid()
            FirestoreCacheConfigurator.awaitOfflineSafe(db.collection(COL_EXAMS).document(examId).delete())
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
                details = "Module=PRATIBHA_PARV; Mode=PERMANENT_DELETE; Reason=${reason.trim().ifBlank { "Super Admin confirmed DELETE" }}"
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("delete", path, e)
            Result.failure(e)
        }
    }

    suspend fun deleteExam(examId: String): Result<Unit> {
        val path = "$COL_EXAMS/$examId"
        return try {
            requireUid()
            FirestoreCacheConfigurator.awaitOfflineSafe(db.collection(COL_EXAMS).document(examId).delete())
            FirestoreCachedQueryStore.invalidateCollection(COL_EXAMS)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("delete", path, e)
            Result.failure(e)
        }
    }

    suspend fun copyExamSetupToTargetsBatch(
        ownerId: String,
        targetExams: List<PratibhaParvExam>,
        syncedDraftSheets: List<PratibhaParvSheet>,
        copiedFromSectionId: String,
        actorName: String,
        existingExamIds: Set<String> = emptySet()
    ): Result<PratibhaBatchCopyResult> {
        if (targetExams.isEmpty() && syncedDraftSheets.isEmpty()) {
            return Result.success(
                PratibhaBatchCopyResult(
                    updatedExams = emptyList(),
                    updatedSheets = emptyList(),
                    writeOutcome = WriteSyncOutcome.SYNCED_ONLINE,
                    verifiedExamCount = 0
                )
            )
        }
        return try {
            val uid = requireUid()
            val cleanOwner = ownerId.trim()
            val writes = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()
            val committedExamPairs = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, PratibhaParvExam>>()
            val committedSheets = mutableListOf<PratibhaParvSheet>()

            targetExams.forEach { exam ->
                val docId = exam.id.ifBlank {
                    ExamSectionCopyEngine.buildCopiedPratibhaExamId(
                        examYear = exam.examYear,
                        className = exam.className,
                        targetSection = exam.section,
                        subjectName = exam.subjectName
                    ).take(100)
                }
                val ref = db.collection(COL_EXAMS).document(docId)
                val existingSnap = FirestoreCacheConfigurator.safeGetDocument(ref)
                val isExisting = (existingSnap?.exists() == true) || docId in existingExamIds || exam.createdAt != null
                val cleanQs = exam.effectiveQuestions.distinctBy { it.questionNumber }.sortedBy { it.questionNumber }
                val totalMax = cleanQs.sumOf { it.maxMarks }.coerceAtLeast(1.0)
                val payload = hashMapOf<String, Any>(
                    "academicSession" to exam.academicSession.trim().ifBlank { "2026-27" },
                    "examYear" to exam.examYear.coerceIn(2020, 2100),
                    "examName" to exam.examName.trim().ifBlank { "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)" }.take(160),
                    "className" to exam.className.trim(),
                    "section" to exam.section.trim().uppercase(),
                    "subjectName" to exam.subjectName.trim().take(100),
                    "examDateIso" to exam.examDateIso.trim().take(20),
                    "teacherUid" to exam.teacherUid.ifBlank { uid }.take(128),
                    "teacherName" to exam.teacherName.ifBlank { actorName }.take(120),
                    "allowDecimalMarks" to exam.allowDecimalMarks,
                    "status" to PratibhaParvExamStatus.safeValueOf(exam.status).name,
                    "totalMaxMarks" to totalMax,
                    "questions" to cleanQs.map { it.toMap() },
                    "gradeBands" to exam.effectiveGradeBands.map { it.toMap() },
                    "updatedByUid" to uid,
                    "copiedFromSectionId" to copiedFromSectionId.take(120),
                    "copiedByUid" to uid,
                    "copiedByName" to actorName.trim().take(120),
                    "copiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                // Preserve immutable audit fields (ownerId, createdByUid, createdAt) on existing docs
                // so Firestore's isAuditMetaValid() always succeeds during SetOptions.merge().
                if (!isExisting) {
                    payload["ownerId"] = cleanOwner
                    payload["createdByUid"] = uid
                    payload["createdAt"] = FieldValue.serverTimestamp()
                }
                writes += ref to payload
                committedExamPairs += ref to exam.copy(
                    id = docId,
                    ownerId = exam.ownerId.ifBlank { cleanOwner },
                    totalMaxMarks = totalMax,
                    questions = cleanQs
                )
            }

            syncedDraftSheets.forEach { sheet ->
                if (sheet.id.isBlank()) return@forEach
                val sheetRef = db.collection(COL_SHEETS).document(sheet.id)
                val existingSheetSnap = FirestoreCacheConfigurator.safeGetDocument(sheetRef)
                val liveStatus = existingSheetSnap?.takeIf { it.exists() }?.getString("status")
                    ?.takeIf { it.isNotBlank() }
                    ?: sheet.status
                val isEditable = liveStatus in setOf(
                    PratibhaParvSheetStatus.DRAFT.name,
                    PratibhaParvSheetStatus.RETURNED.name
                )
                val existsKnown = (existingSheetSnap?.exists() == true) || sheet.createdAt != null
                if (!existsKnown || !isEditable) return@forEach

                val cleanQs = sheet.effectiveQuestions.distinctBy { it.questionNumber }.sortedBy { it.questionNumber }
                val totalMax = cleanQs.sumOf { it.maxMarks }.coerceAtLeast(1.0)
                // Strictly merge only setup snapshot fields — NEVER touch studentEntries or top10Notes!
                val sheetPatch = hashMapOf<String, Any>(
                    "examId" to sheet.examId,
                    "allowDecimalMarks" to sheet.allowDecimalMarks,
                    "totalMaxMarks" to totalMax,
                    "questionsSnapshot" to cleanQs.map { it.toMap() },
                    "gradeBandsSnapshot" to sheet.effectiveGradeBands.map { it.toMap() },
                    "updatedByUid" to uid,
                    "copiedFromSectionId" to copiedFromSectionId.take(120),
                    "copiedByUid" to uid,
                    "copiedByName" to actorName.trim().take(120),
                    "copiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                writes += sheetRef to sheetPatch
                committedSheets += sheet.copy(totalMaxMarks = totalMax, questionsSnapshot = cleanQs)
            }

            var finalOutcome = if (FirestoreCacheConfigurator.isOnlineNow()) {
                WriteSyncOutcome.SYNCED_ONLINE
            } else {
                WriteSyncOutcome.QUEUED_OFFLINE
            }
            writes.chunked(380).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, payload) ->
                    batch.set(ref, payload, SetOptions.merge())
                }
                val chunkOutcome = FirestoreCacheConfigurator.awaitOfflineSafeResult(
                    batch.commit(),
                    onlineTimeoutMs = 15_000L
                )
                if (chunkOutcome == WriteSyncOutcome.QUEUED_OFFLINE) {
                    finalOutcome = WriteSyncOutcome.QUEUED_OFFLINE
                }
            }

            // Post-write readback verification when online & not in quota cooldown
            var verifiedExamCount = committedExamPairs.size
            val verifiedExams = if (finalOutcome == WriteSyncOutcome.SYNCED_ONLINE &&
                !FirestoreCacheConfigurator.isQuotaCooldownActive()
            ) {
                verifiedExamCount = 0
                committedExamPairs.map { (ref, fallbackExam) ->
                    val snap = runCatching {
                        withTimeout(5_000L) { ref.get(Source.DEFAULT).await() }
                    }.getOrNull()
                    if (snap != null && snap.exists()) {
                        val parsed = runCatching { parseExam(snap) }.getOrNull()
                        if (parsed != null) {
                            val expectedMapped = fallbackExam.effectiveQuestions.count { it.hasMappedLo }
                            val actualMapped = parsed.effectiveQuestions.count { it.hasMappedLo }
                            if (expectedMapped > 0 && actualMapped == 0) {
                                throw IllegalStateException(
                                    "Firestore सत्यापन विफल: ${fallbackExam.className}-${fallbackExam.section} में LO डेटा सर्वर पर सहेजा नहीं जा सका।"
                                )
                            }
                            verifiedExamCount++
                            parsed
                        } else {
                            fallbackExam
                        }
                    } else {
                        fallbackExam
                    }
                }
            } else {
                committedExamPairs.map { it.second }
            }

            FirestoreCachedQueryStore.invalidateCollection(COL_EXAMS)
            if (committedSheets.isNotEmpty()) {
                FirestoreCachedQueryStore.invalidateCollection(COL_SHEETS)
            }
            Result.success(
                PratibhaBatchCopyResult(
                    updatedExams = verifiedExams,
                    updatedSheets = committedSheets,
                    writeOutcome = finalOutcome,
                    verifiedExamCount = verifiedExamCount
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("batch_copy", COL_EXAMS, e)
            Result.failure(e)
        }
    }

    // --- LEARNING OUTCOME MASTER ---

    suspend fun saveLearningOutcome(ownerId: String, lo: PratibhaParvLearningOutcome): Result<String> {
        val docId = lo.id.ifBlank {
            val cleanCode = lo.loCode.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(32).ifBlank { "lo" }
            "pplo_c${lo.className}_${cleanCode}_${System.currentTimeMillis()}".take(100)
        }
        val path = "$COL_LOS/$docId"
        return try {
            val uid = requireUid()
            val ref = db.collection(COL_LOS).document(docId)
            val existing = FirestoreCacheConfigurator.safeGetDocument(ref)
            val isExistingDoc = existing?.exists() == true

            val payload = hashMapOf<String, Any>(
                "className" to lo.className.trim(),
                "subjectName" to lo.subjectName.trim().take(100),
                "loCode" to lo.loCode.trim().take(40),
                "descriptionHi" to lo.descriptionHi.trim().take(400),
                "descriptionEn" to lo.descriptionEn.trim().take(400),
                "active" to lo.active,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!isExistingDoc) {
                payload["ownerId"] = ownerId
                payload["createdByUid"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
            }
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload, SetOptions.merge()))
            FirestoreCachedQueryStore.invalidateCollection(COL_LOS)
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("write", path, e)
            Result.failure(e)
        }
    }

    suspend fun deleteLearningOutcome(loId: String): Result<Unit> {
        val path = "$COL_LOS/$loId"
        return try {
            requireUid()
            FirestoreCacheConfigurator.awaitOfflineSafe(db.collection(COL_LOS).document(loId).delete())
            FirestoreCachedQueryStore.invalidateCollection(COL_LOS)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("delete", path, e)
            Result.failure(e)
        }
    }

    /**
     * Upserts a list of AI-extracted or imported Learning Outcomes cleanly into `pratibha_parv_los`.
     * Deduplicates against existing LOs by (className, normalized loCode) and preserves
     * existing createdAt/createdByUid to satisfy Firestore zero-trust update rules.
     *
     * Returns a map of normalized `loCode -> savedDocumentId`.
     */
    suspend fun saveLearningOutcomesBatch(
        ownerId: String,
        los: List<PratibhaParvLearningOutcome>,
        existingLos: List<PratibhaParvLearningOutcome>
    ): Result<Map<String, String>> {
        if (los.isEmpty()) return Result.success(emptyMap())
        return try {
            val uid = requireUid()
            val resolved = com.example.util.PratibhaParvPaperAiAnalyzer.resolveLosForUpsert(los, existingLos)
            val existingIds = existingLos.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
            val savedMap = linkedMapOf<String, String>()
            val writes = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, HashMap<String, Any>>>()

            for (item in resolved) {
                val normCode = com.example.util.PratibhaParvPaperAiAnalyzer.normalizeLoCode(item.loCode)
                val cleanCode = normCode.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32).ifBlank { "lo" }
                val subTag = item.subjectName.trim().lowercase().hashCode().toUInt().toString(16).take(6)
                val stableId = item.id.ifBlank {
                    "pplo_c${item.className.trim()}_${cleanCode}_$subTag".take(100)
                }
                val ref = db.collection(COL_LOS).document(stableId)
                val isKnownExisting = stableId in existingIds ||
                    FirestoreCacheConfigurator.safeGetDocument(ref)?.exists() == true

                val payload = hashMapOf<String, Any>(
                    "className" to item.className.trim(),
                    "subjectName" to item.subjectName.trim().take(100),
                    "loCode" to (normCode.ifBlank { item.loCode }).trim().take(40),
                    "descriptionHi" to item.descriptionHi.trim().take(400),
                    "descriptionEn" to item.descriptionEn.trim().take(400),
                    "active" to item.active,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!isKnownExisting) {
                    payload["ownerId"] = ownerId
                    payload["createdByUid"] = uid
                    payload["createdAt"] = FieldValue.serverTimestamp()
                }
                writes += ref to payload
                if (normCode.isNotBlank()) savedMap[normCode] = stableId
            }

            val batchOps = writes.map { (ref, payload) ->
                FirestoreCacheConfigurator.BatchWriteOp.Set(ref = ref, data = payload, merge = true)
            }
            FirestoreCacheConfigurator.commitBatchedWrites(db, batchOps, chunkSize = 380)
            FirestoreCachedQueryStore.invalidateCollection(COL_LOS)
            Result.success(savedMap)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("batch_write", COL_LOS, e)
            Result.failure(e)
        }
    }

    // --- STUDENT-WISE QUESTION-WISE MARKS SHEET & APPROVAL WORKFLOW ---

    suspend fun saveMarksSheet(
        ownerId: String,
        exam: PratibhaParvExam,
        existingSheet: PratibhaParvSheet?,
        studentEntries: Map<String, PratibhaParvStudentEntry>,
        top10Notes: Map<String, PratibhaParvQuestionSupportNote>,
        targetStatus: PratibhaParvSheetStatus,
        actorName: String,
        actorRole: String,
        auditSummary: String,
        reviewRemarks: String? = null
    ): Result<String> {
        val docId = existingSheet?.id?.takeIf { it.isNotBlank() }
            ?: buildStablePratibhaSheetId(exam.id, exam.className, exam.section, exam.subjectName)
        val path = "$COL_SHEETS/$docId"
        return try {
            val uid = requireUid()
            val nowMs = System.currentTimeMillis()
            val ref = db.collection(COL_SHEETS).document(docId)
            val existingSnap = if (existingSheet?.createdAt != null) {
                null
            } else {
                FirestoreCacheConfigurator.safeGetDocument(ref)
            }
            val createdAtVal: Any = existingSheet?.createdAt
                ?: existingSnap?.getTimestamp("createdAt")
                ?: FieldValue.serverTimestamp()

            // Preserve historical questions & grade bands snapshot once finalized/approved
            val useExistingSnapshot = existingSheet != null &&
                existingSheet.statusEnum in setOf(PratibhaParvSheetStatus.APPROVED, PratibhaParvSheetStatus.PUBLISHED)
            val qSnapshot = if (useExistingSnapshot) existingSheet!!.effectiveQuestions else exam.effectiveQuestions
            val bSnapshot = if (useExistingSnapshot) existingSheet!!.effectiveGradeBands else exam.effectiveGradeBands
            val totalMax = qSnapshot.sumOf { it.maxMarks }.coerceAtLeast(1.0)

            // Guard against unlocking an APPROVED/PUBLISHED sheet without an explicit review/audit reason
            val isUnlockingFinalized = existingSheet != null &&
                existingSheet.statusEnum in setOf(PratibhaParvSheetStatus.APPROVED, PratibhaParvSheetStatus.PUBLISHED) &&
                targetStatus in setOf(PratibhaParvSheetStatus.DRAFT, PratibhaParvSheetStatus.RETURNED)
            if (isUnlockingFinalized && reviewRemarks.isNullOrBlank() && auditSummary.isBlank()) {
                return Result.failure(
                    IllegalArgumentException("अनुमोदित/प्रकाशित पत्रक को अनलॉक करने के लिए स्पष्ट कारण (Unlock Reason) अनिवार्य है।")
                )
            }

            // Clamp every entered question mark to valid 0.0 .. qMax bounds to prevent score tampering
            val qMaxByNum = qSnapshot.associate { it.questionNumber.toString() to it.maxMarks.coerceAtLeast(0.0) }
            val boundedStudentEntries = studentEntries.mapValues { (_, entry) ->
                if (entry.absent) {
                    entry
                } else {
                    val sanitizedMarks = entry.questionMarks.mapValues { (qKey, rawVal) ->
                        val clean = rawVal.trim()
                        if (clean.isBlank()) {
                            ""
                        } else {
                            val num = clean.toDoubleOrNull()
                            val cap = qMaxByNum[qKey] ?: 100.0
                            if (num != null) {
                                val bounded = num.coerceIn(0.0, cap)
                                if (bounded % 1.0 == 0.0) bounded.toInt().toString() else bounded.toString()
                            } else {
                                clean
                            }
                        }
                    }
                    entry.copy(questionMarks = sanitizedMarks)
                }
            }

            val prevLogs = existingSheet?.auditLogs.orEmpty()
            val nextLogs = (prevLogs + PratibhaParvAuditEntry(
                action = targetStatus.name,
                actorUid = uid,
                actorName = actorName.trim().take(120),
                actorRole = actorRole.trim().take(40),
                summary = auditSummary.trim().take(240),
                timestampMillis = nowMs
            )).takeLast(300)

            val submittedByUid = if (targetStatus == PratibhaParvSheetStatus.SUBMITTED) uid
                else existingSheet?.submittedByUid.orEmpty()
            val submittedByName = if (targetStatus == PratibhaParvSheetStatus.SUBMITTED) actorName.take(120)
                else existingSheet?.submittedByName.orEmpty()
            val submittedAtMillis = if (targetStatus == PratibhaParvSheetStatus.SUBMITTED) nowMs
                else existingSheet?.submittedAtMillis ?: 0L

            val isReviewTransition = targetStatus in setOf(
                PratibhaParvSheetStatus.APPROVED,
                PratibhaParvSheetStatus.RETURNED,
                PratibhaParvSheetStatus.PUBLISHED
            )
            val reviewedByUid = if (isReviewTransition) uid else existingSheet?.reviewedByUid.orEmpty()
            val reviewedByName = if (isReviewTransition) actorName.take(120) else existingSheet?.reviewedByName.orEmpty()
            val finalRemarks = (reviewRemarks ?: existingSheet?.reviewRemarks.orEmpty()).trim().take(500)
            val approvedAtMillis = if (targetStatus == PratibhaParvSheetStatus.APPROVED) nowMs
                else existingSheet?.approvedAtMillis ?: 0L
            val publishedAtMillis = if (targetStatus == PratibhaParvSheetStatus.PUBLISHED) nowMs
                else existingSheet?.publishedAtMillis ?: 0L

            val effectiveTeacherUid = existingSheet?.teacherUid?.takeIf { it.isNotBlank() }
                ?: exam.teacherUid.takeIf { it.isNotBlank() }
                ?: uid
            val effectiveTeacherName = existingSheet?.teacherName?.takeIf { it.isNotBlank() }
                ?: exam.teacherName.takeIf { it.isNotBlank() }
                ?: actorName

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "examId" to exam.id,
                "academicSession" to exam.academicSession.trim().ifBlank { "2026-27" },
                "examYear" to exam.examYear,
                "examName" to exam.examName.trim().take(160),
                "className" to exam.className.trim(),
                "section" to exam.section.trim().uppercase(),
                "subjectName" to exam.subjectName.trim().take(100),
                "examDateIso" to exam.examDateIso.trim().take(20),
                "teacherUid" to effectiveTeacherUid.take(128),
                "teacherName" to effectiveTeacherName.take(120),
                "allowDecimalMarks" to exam.allowDecimalMarks,
                "status" to targetStatus.name,
                "totalMaxMarks" to totalMax,
                "questionsSnapshot" to qSnapshot.map { it.toMap() },
                "gradeBandsSnapshot" to bSnapshot.map { it.toMap() },
                "studentEntries" to boundedStudentEntries.mapValues { (_, v) -> v.toMap() },
                "top10Notes" to top10Notes.mapValues { (_, v) -> v.toMap() },
                "submittedByUid" to submittedByUid,
                "submittedByName" to submittedByName,
                "submittedAtMillis" to submittedAtMillis,
                "reviewedByUid" to reviewedByUid,
                "reviewedByName" to reviewedByName,
                "reviewRemarks" to finalRemarks,
                "approvedAtMillis" to approvedAtMillis,
                "publishedAtMillis" to publishedAtMillis,
                "auditLogs" to nextLogs.map { it.toMap() },
                "updatedByUid" to uid,
                "createdAt" to createdAtVal,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            com.example.data.firestore.FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COL_SHEETS)
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("write", path, e)
            Result.failure(e)
        }
    }

    // --- REMEDIAL TEACHING & IMPROVEMENT PLAN ---

    suspend fun saveRemedialPlan(ownerId: String, plan: PratibhaParvRemedialPlan): Result<String> {
        val docId = plan.id.ifBlank {
            "pprem_${plan.sheetId.take(40)}_q${plan.questionNumber}_${System.currentTimeMillis()}".take(110)
        }
        val path = "$COL_REMEDIAL/$docId"
        return try {
            val uid = requireUid()
            val ref = db.collection(COL_REMEDIAL).document(docId)
            val existing = FirestoreCacheConfigurator.safeGetDocument(ref)
            val createdAtVal: Any = existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "examId" to plan.examId.trim(),
                "sheetId" to plan.sheetId.trim(),
                "academicSession" to plan.academicSession.trim().ifBlank { "2026-27" },
                "className" to plan.className.trim(),
                "section" to plan.section.trim().uppercase(),
                "subjectName" to plan.subjectName.trim().take(100),
                "questionNumber" to plan.questionNumber.coerceIn(0, 60),
                "loCode" to plan.loCode.trim().take(40),
                "loDescription" to plan.loDescription.trim().take(400),
                "identifiedDifficulty" to plan.identifiedDifficulty.trim().take(400),
                "possibleCauseCategory" to plan.possibleCauseCategory.trim().take(120),
                "possibleReason" to plan.possibleReason.trim().take(400),
                "remedialStrategy" to plan.remedialStrategy.trim().take(500),
                "worksheetActivity" to plan.worksheetActivity.trim().take(400),
                "teachingMethod" to plan.teachingMethod.trim().take(200),
                "responsibleTeacherUid" to plan.responsibleTeacherUid.trim().ifBlank { uid }.take(128),
                "responsibleTeacherName" to plan.responsibleTeacherName.trim().take(120),
                "targetDateIso" to plan.targetDateIso.trim().take(20),
                "reassessmentDateIso" to plan.reassessmentDateIso.trim().take(20),
                "improvementNotes" to plan.improvementNotes.trim().take(500),
                "baselineFullCorrectPct" to plan.baselineFullCorrectPct.coerceIn(0.0, 100.0),
                "reassessmentPct" to plan.reassessmentPct.coerceIn(0.0, 100.0),
                "status" to PratibhaParvRemedialStatus.safeValueOf(plan.status).name,
                "updatedByUid" to uid,
                "createdAt" to createdAtVal,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COL_REMEDIAL)
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("write", path, e)
            Result.failure(e)
        }
    }

    suspend fun deleteRemedialPlan(planId: String): Result<Unit> {
        val path = "$COL_REMEDIAL/$planId"
        return try {
            requireUid()
            FirestoreCacheConfigurator.awaitOfflineSafe(db.collection(COL_REMEDIAL).document(planId).delete())
            FirestoreCachedQueryStore.invalidateCollection(COL_REMEDIAL)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("delete", path, e)
            Result.failure(e)
        }
    }

    // --- SUBMISSION & ANALYSIS SNAPSHOTS (PRAPATRA-2 & PRAPATRA-3) ---

    suspend fun saveSnapshot(ownerId: String, snapshot: PratibhaParvSnapshot): Result<String> {
        val cleanType = if (snapshot.reportType == "prapatra_3") "prapatra_3" else "prapatra_2"
        val docId = snapshot.id.ifBlank {
            "ppsnap_${cleanType}_${System.currentTimeMillis()}".take(100)
        }
        val path = "$COL_SNAPSHOTS/$docId"
        return try {
            val uid = requireUid()
            val ref = db.collection(COL_SNAPSHOTS).document(docId)
            val existing = FirestoreCacheConfigurator.safeGetDocument(ref)
            val createdAtVal: Any = existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "reportType" to cleanType,
                "academicSession" to snapshot.academicSession.trim().ifBlank { "2026-27" }.take(30),
                "scopeLabel" to snapshot.scopeLabel.trim().ifBlank { "समस्त शाला (कक्षा 6–8)" }.take(140),
                "className" to snapshot.className.trim().take(20),
                "sectionName" to snapshot.sectionName.trim().take(40),
                "subjectName" to snapshot.subjectName.trim().take(120),
                "examId" to snapshot.examId.trim().take(128),
                "tableA" to snapshot.tableA.take(80),
                "tableB" to snapshot.tableB.take(120),
                "reconciled" to snapshot.reconciled,
                "reconciliationSummary" to snapshot.reconciliationSummary.trim().take(400),
                "savedByUid" to uid,
                "savedByName" to snapshot.savedByName.trim().ifBlank { "Principal / Admin" }.take(120),
                "note" to snapshot.note.trim().take(500),
                "savedAt" to FieldValue.serverTimestamp(),
                "createdAt" to createdAtVal,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COL_SNAPSHOTS)
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("write", path, e)
            Result.failure(e)
        }
    }

    suspend fun deleteSnapshot(snapshotId: String): Result<Unit> {
        val path = "$COL_SNAPSHOTS/$snapshotId"
        return try {
            requireUid()
            FirestoreCacheConfigurator.awaitOfflineSafe(db.collection(COL_SNAPSHOTS).document(snapshotId).delete())
            FirestoreCachedQueryStore.invalidateCollection(COL_SNAPSHOTS)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("delete", path, e)
            Result.failure(e)
        }
    }

    // --- SAFE MANUAL DESERIALIZERS FOR NESTED LISTS/MAPS ---

    private fun parseExam(doc: DocumentSnapshot): PratibhaParvExam {
        val data = doc.data ?: emptyMap()
        val questions = (data["questions"] as? List<*>)
            ?.mapNotNull { (it as? Map<*, *>)?.let { m -> PratibhaParvQuestionItem.fromMap(m) } }
            ?.ifEmpty { PratibhaParvQuestionItem.default26Questions() }
            ?: PratibhaParvQuestionItem.default26Questions()
        val bands = (data["gradeBands"] as? List<*>)
            ?.mapNotNull { (it as? Map<*, *>)?.let { m -> PratibhaParvGradeBand.fromMap(m) } }
            ?.ifEmpty { PratibhaParvGradeBand.default60MarkBands() }
            ?: PratibhaParvGradeBand.default60MarkBands()

        return PratibhaParvExam(
            id = doc.id,
            ownerId = data["ownerId"] as? String ?: "",
            academicSession = data["academicSession"] as? String ?: "2026-27",
            examYear = (data["examYear"] as? Number)?.toInt() ?: 2026,
            examName = data["examName"] as? String ?: "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)",
            className = data["className"] as? String ?: "6",
            section = data["section"] as? String ?: "A",
            subjectName = data["subjectName"] as? String ?: "",
            examDateIso = data["examDateIso"] as? String ?: "",
            teacherUid = data["teacherUid"] as? String ?: "",
            teacherName = data["teacherName"] as? String ?: "",
            allowDecimalMarks = data["allowDecimalMarks"] as? Boolean ?: false,
            totalEnrolledCount = (data["totalEnrolledCount"] as? Number)?.toInt() ?: 0,
            totalPresentCount = (data["totalPresentCount"] as? Number)?.toInt() ?: 0,
            totalAbsentCount = (data["totalAbsentCount"] as? Number)?.toInt() ?: 0,
            status = data["status"] as? String ?: PratibhaParvExamStatus.CONFIGURED.name,
            totalMaxMarks = (data["totalMaxMarks"] as? Number)?.toDouble() ?: 60.0,
            questions = questions,
            gradeBands = bands,
            createdByUid = data["createdByUid"] as? String ?: "",
            updatedByUid = data["updatedByUid"] as? String ?: "",
            copiedFromSectionId = data["copiedFromSectionId"] as? String ?: "",
            copiedByUid = data["copiedByUid"] as? String ?: "",
            copiedByName = data["copiedByName"] as? String ?: "",
            copiedAt = doc.getTimestamp("copiedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            isDeleted = data["isDeleted"] as? Boolean ?: false,
            deletedAt = (data["deletedAt"] as? Number)?.toLong() ?: 0L,
            deletedByUid = data["deletedByUid"] as? String ?: "",
            deletedByName = data["deletedByName"] as? String ?: "",
            deleteReason = data["deleteReason"] as? String ?: "",
            restoredAt = (data["restoredAt"] as? Number)?.toLong() ?: 0L,
            restoredByUid = data["restoredByUid"] as? String ?: "",
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseSheet(doc: DocumentSnapshot): PratibhaParvSheet {
        val data = doc.data ?: emptyMap()
        val questions = (data["questionsSnapshot"] as? List<*>)
            ?.mapNotNull { (it as? Map<*, *>)?.let { m -> PratibhaParvQuestionItem.fromMap(m) } }
            ?.ifEmpty { PratibhaParvQuestionItem.default26Questions() }
            ?: PratibhaParvQuestionItem.default26Questions()
        val bands = (data["gradeBandsSnapshot"] as? List<*>)
            ?.mapNotNull { (it as? Map<*, *>)?.let { m -> PratibhaParvGradeBand.fromMap(m) } }
            ?.ifEmpty { PratibhaParvGradeBand.default60MarkBands() }
            ?: PratibhaParvGradeBand.default60MarkBands()

        val rawStudents = data["studentEntries"] as? Map<*, *> ?: emptyMap<Any, Any>()
        val studentEntries = buildMap {
            rawStudents.forEach { (k, v) ->
                val key = k?.toString()?.trim().orEmpty()
                val m = v as? Map<*, *>
                if (key.isNotBlank() && m != null) {
                    put(key, PratibhaParvStudentEntry.fromMap(m))
                }
            }
        }

        val rawNotes = data["top10Notes"] as? Map<*, *> ?: emptyMap<Any, Any>()
        val top10Notes = buildMap {
            rawNotes.forEach { (k, v) ->
                val key = k?.toString()?.trim().orEmpty()
                val m = v as? Map<*, *>
                if (key.isNotBlank() && m != null) {
                    put(key, PratibhaParvQuestionSupportNote.fromMap(m))
                }
            }
        }

        val auditLogs = (data["auditLogs"] as? List<*>)
            ?.mapNotNull { (it as? Map<*, *>)?.let { m -> PratibhaParvAuditEntry.fromMap(m) } }
            ?: emptyList()

        return PratibhaParvSheet(
            id = doc.id,
            ownerId = data["ownerId"] as? String ?: "",
            examId = data["examId"] as? String ?: "",
            academicSession = data["academicSession"] as? String ?: "2026-27",
            examYear = (data["examYear"] as? Number)?.toInt() ?: 2026,
            examName = data["examName"] as? String ?: "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)",
            className = data["className"] as? String ?: "6",
            section = data["section"] as? String ?: "A",
            subjectName = data["subjectName"] as? String ?: "",
            examDateIso = data["examDateIso"] as? String ?: "",
            teacherUid = data["teacherUid"] as? String ?: "",
            teacherName = data["teacherName"] as? String ?: "",
            allowDecimalMarks = data["allowDecimalMarks"] as? Boolean ?: false,
            status = data["status"] as? String ?: PratibhaParvSheetStatus.DRAFT.name,
            totalMaxMarks = (data["totalMaxMarks"] as? Number)?.toDouble() ?: 60.0,
            questionsSnapshot = questions,
            gradeBandsSnapshot = bands,
            studentEntries = studentEntries,
            top10Notes = top10Notes,
            submittedByUid = data["submittedByUid"] as? String ?: "",
            submittedByName = data["submittedByName"] as? String ?: "",
            submittedAtMillis = (data["submittedAtMillis"] as? Number)?.toLong() ?: 0L,
            reviewedByUid = data["reviewedByUid"] as? String ?: "",
            reviewedByName = data["reviewedByName"] as? String ?: "",
            reviewRemarks = data["reviewRemarks"] as? String ?: "",
            approvedAtMillis = (data["approvedAtMillis"] as? Number)?.toLong() ?: 0L,
            publishedAtMillis = (data["publishedAtMillis"] as? Number)?.toLong() ?: 0L,
            auditLogs = auditLogs,
            updatedByUid = data["updatedByUid"] as? String ?: "",
            copiedFromSectionId = data["copiedFromSectionId"] as? String ?: "",
            copiedByUid = data["copiedByUid"] as? String ?: "",
            copiedByName = data["copiedByName"] as? String ?: "",
            copiedAt = doc.getTimestamp("copiedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseSnapshot(doc: DocumentSnapshot): PratibhaParvSnapshot {
        val data = doc.data ?: emptyMap()
        val rawA = (data["tableA"] as? List<*>)
            ?.mapNotNull { item ->
                (item as? Map<*, *>)?.entries
                    ?.mapNotNull { (k, v) ->
                        val key = k?.toString()?.trim().orEmpty()
                        if (key.isNotBlank() && v != null) key to v else null
                    }
                    ?.toMap()
            }
            .orEmpty()
        val rawB = (data["tableB"] as? List<*>)
            ?.mapNotNull { item ->
                (item as? Map<*, *>)?.entries
                    ?.mapNotNull { (k, v) ->
                        val key = k?.toString()?.trim().orEmpty()
                        if (key.isNotBlank() && v != null) key to v else null
                    }
                    ?.toMap()
            }
            .orEmpty()

        return PratibhaParvSnapshot(
            id = doc.id,
            ownerId = data["ownerId"] as? String ?: "",
            reportType = data["reportType"] as? String ?: "prapatra_2",
            academicSession = data["academicSession"] as? String ?: "2026-27",
            scopeLabel = data["scopeLabel"] as? String ?: "",
            className = data["className"] as? String ?: "",
            sectionName = data["sectionName"] as? String ?: "",
            subjectName = data["subjectName"] as? String ?: "",
            examId = data["examId"] as? String ?: "",
            tableA = rawA,
            tableB = rawB,
            reconciled = data["reconciled"] as? Boolean ?: false,
            reconciliationSummary = data["reconciliationSummary"] as? String ?: "",
            savedByUid = data["savedByUid"] as? String ?: "",
            savedByName = data["savedByName"] as? String ?: "",
            note = data["note"] as? String ?: "",
            savedAt = doc.getTimestamp("savedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }
}
