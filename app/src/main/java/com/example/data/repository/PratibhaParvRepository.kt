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
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.buildStablePratibhaSheetId
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.example.data.firestore.FirestoreCacheConfigurator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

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

    // --- REAL-TIME OBSERVERS ---

    fun observeExams(ownerId: String): Flow<List<PratibhaParvExam>> = callbackFlow {
        if (ownerId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection(COL_EXAMS)
            .whereEqualTo("ownerId", ownerId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    logFirestoreError("list", COL_EXAMS, err)
                    return@addSnapshotListener
                }
                val items = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching { parseExam(doc) }.getOrNull()
                }.sortedWith(
                    compareByDescending<PratibhaParvExam> { it.examYear }
                        .thenBy { it.className.toIntOrNull() ?: 99 }
                        .thenBy { it.section }
                        .thenBy { it.subjectName }
                )
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeLearningOutcomes(ownerId: String): Flow<List<PratibhaParvLearningOutcome>> = callbackFlow {
        if (ownerId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection(COL_LOS)
            .whereEqualTo("ownerId", ownerId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    logFirestoreError("list", COL_LOS, err)
                    return@addSnapshotListener
                }
                val items = snap?.documents.orEmpty().mapNotNull { doc ->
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
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeSheets(ownerId: String): Flow<List<PratibhaParvSheet>> = callbackFlow {
        if (ownerId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection(COL_SHEETS)
            .whereEqualTo("ownerId", ownerId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    logFirestoreError("list", COL_SHEETS, err)
                    return@addSnapshotListener
                }
                val items = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching { parseSheet(doc) }.getOrNull()
                }.sortedWith(
                    compareByDescending<PratibhaParvSheet> { it.examYear }
                        .thenBy { it.className.toIntOrNull() ?: 99 }
                        .thenBy { it.section }
                        .thenBy { it.subjectName }
                )
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeRemedialPlans(ownerId: String): Flow<List<PratibhaParvRemedialPlan>> = callbackFlow {
        if (ownerId.isBlank() || auth.currentUser?.uid.isNullOrBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection(COL_REMEDIAL)
            .whereEqualTo("ownerId", ownerId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    logFirestoreError("list", COL_REMEDIAL, err)
                    return@addSnapshotListener
                }
                val items = snap?.documents.orEmpty().mapNotNull { doc ->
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
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    // --- EXAM & QUESTION PAPER CONFIGURATION ---

    suspend fun saveExam(ownerId: String, exam: PratibhaParvExam): Result<String> {
        val docId = exam.id.ifBlank {
            val cleanSub = exam.subjectName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(24)
                .ifBlank { exam.subjectName.hashCode().toUInt().toString(16) }
            "pp_exam_${exam.examYear}_c${exam.className}_${exam.section}_${cleanSub}".take(100)
        }
        val path = "$COL_EXAMS/$docId"
        return try {
            val uid = requireUid()
            val ref = db.collection(COL_EXAMS).document(docId)
            val existing = FirestoreCacheConfigurator.safeGetDocument(ref)
            val createdAtVal: Any = existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            val createdByVal: String = existing?.getString("createdByUid")?.takeIf { it.isNotBlank() } ?: uid
            val cleanQuestions = exam.effectiveQuestions
                .distinctBy { it.questionNumber }
                .sortedBy { it.questionNumber }
            val totalMax = cleanQuestions.sumOf { it.maxMarks }.coerceAtLeast(1.0)
            val cleanBands = exam.effectiveGradeBands

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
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
                "createdByUid" to createdByVal,
                "updatedByUid" to uid,
                "createdAt" to createdAtVal,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("write", path, e)
            Result.failure(e)
        }
    }

    suspend fun deleteExam(examId: String): Result<Unit> {
        val path = "$COL_EXAMS/$examId"
        return try {
            requireUid()
            FirestoreCacheConfigurator.awaitOfflineSafe(db.collection(COL_EXAMS).document(examId).delete())
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logFirestoreError("delete", path, e)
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
            val createdAtVal: Any = existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            val createdByVal: String = existing?.getString("createdByUid")?.takeIf { it.isNotBlank() } ?: uid

            val payload = hashMapOf<String, Any>(
                "ownerId" to ownerId,
                "className" to lo.className.trim(),
                "subjectName" to lo.subjectName.trim().take(100),
                "loCode" to lo.loCode.trim().take(40),
                "descriptionHi" to lo.descriptionHi.trim().take(400),
                "descriptionEn" to lo.descriptionEn.trim().take(400),
                "active" to lo.active,
                "createdByUid" to createdByVal,
                "updatedByUid" to uid,
                "createdAt" to createdAtVal,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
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
            requireUid()
            val resolved = com.example.util.PratibhaParvPaperAiAnalyzer.resolveLosForUpsert(los, existingLos)
            val savedMap = linkedMapOf<String, String>()
            var firstFailure: Throwable? = null

            for (item in resolved) {
                val normCode = com.example.util.PratibhaParvPaperAiAnalyzer.normalizeLoCode(item.loCode)
                val stableId = item.id.ifBlank {
                    val cleanCode = normCode.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32).ifBlank { "lo" }
                    val subTag = item.subjectName.trim().lowercase().hashCode().toUInt().toString(16).take(6)
                    "pplo_c${item.className.trim()}_${cleanCode}_$subTag".take(100)
                }
                val res = saveLearningOutcome(ownerId, item.copy(id = stableId, loCode = normCode.ifBlank { item.loCode }))
                res.onSuccess { docId ->
                    if (normCode.isNotBlank()) savedMap[normCode] = docId
                }.onFailure { err ->
                    if (firstFailure == null) firstFailure = err
                }
            }

            if (savedMap.isEmpty() && firstFailure != null) {
                Result.failure(firstFailure!!)
            } else {
                Result.success(savedMap)
            }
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
                "studentEntries" to studentEntries.mapValues { (_, v) -> v.toMap() },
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
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }
}
