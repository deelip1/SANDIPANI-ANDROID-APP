package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AppNotificationType
import com.example.data.model.AssessmentRubricDoc
import com.example.data.model.AuditLogAction
import com.example.data.model.LearningOutcomeDoc
import com.example.data.model.MpBoardGradeBand
import com.example.data.model.RubricEvaluationStatus
import com.example.data.model.StudentRubricEvaluationDoc
import com.example.data.model.StudentRubricRow
import com.example.util.MpBoardRubricEngine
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

/**
 * Firestore Repository for the MP Board / RSKMP Rubric Assessment, Learning Level & Learning Outcome (LO) Module.
 * Uses backward-compatible collections:
 * - `learning_outcomes`
 * - `assessment_rubrics`
 * - `student_rubric_evaluations`
 * Connects strictly to `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))`.
 */
class RubricAssessmentRepository(
    context: Context,
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )
) {
    private val losCol get() = db.collection(COL_LEARNING_OUTCOMES)
    private val rubricsCol get() = db.collection(COL_ASSESSMENT_RUBRICS)
    private val evalsCol get() = db.collection(COL_STUDENT_RUBRIC_EVALUATIONS)
    private val settingsCol get() = db.collection("school_settings")
    private val notificationsCol get() = db.collection("app_notifications")
    private val auditLogsCol get() = db.collection("audit_logs")

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("उपयोगकर्ता साइन-इन नहीं है। कृपया पहले लॉगिन करें।")

    private fun sanitizeIdSegment(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "item" }

    // =========================================================================
    // 1. REAL-TIME OBSERVERS
    // =========================================================================

    fun observeLearningOutcomes(ownerId: String): Flow<List<LearningOutcomeDoc>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            losCol.whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LearningOutcomeDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<LearningOutcomeDoc> { it.className.filter { c -> c.isDigit() }.toIntOrNull() ?: 99 }
                            .thenBy { it.subject }
                            .thenBy { it.loCode })
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeAssessmentRubrics(ownerId: String): Flow<List<AssessmentRubricDoc>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            rubricsCol.whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AssessmentRubricDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<AssessmentRubricDoc> { it.className.filter { c -> c.isDigit() }.toIntOrNull() ?: 99 }
                            .thenBy { it.subject }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L })
                }
                .catch { emit(emptyList()) }
        )
    }

    fun observeRubricEvaluations(ownerId: String): Flow<List<StudentRubricEvaluationDoc>> = flow {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            evalsCol.whereEqualTo("ownerId", cleanOwner)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudentRubricEvaluationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<StudentRubricEvaluationDoc> { it.updatedAt?.seconds ?: 0L }
                            .thenBy { it.className }
                            .thenBy { it.section })
                }
                .catch { emit(emptyList()) }
        )
    }

    // =========================================================================
    // 2. LEARNING OUTCOME (LO) CRUD
    // =========================================================================

    suspend fun saveLearningOutcome(
        ownerId: String,
        authorizedUids: List<String>,
        lo: LearningOutcomeDoc
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "School ownerId is required." }
        val cleanCode = lo.loCode.trim().uppercase()
        require(cleanCode.length in 2..24) { "LO कोड आवश्यक है (उदा. HIN-601)।" }
        require(lo.descriptionEn.trim().isNotBlank() || lo.descriptionHi.trim().isNotBlank()) {
            "कृपया हिन्दी या अंग्रेज़ी में LO विवरण दर्ज करें।"
        }

        val docId = lo.id.takeIf { it.isNotBlank() && !it.startsWith("sample_lo_") }
            ?: "lo_${sanitizeIdSegment(lo.className)}_${sanitizeIdSegment(cleanCode)}"
        val ref = losCol.document(docId)
        val exists = FirestoreCacheConfigurator.safeGetDocument(ref)?.exists() == true
        val authList = (authorizedUids + cleanOwner + uid).filter { it.isNotBlank() }.distinct().take(300)

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "authorizedUids" to authList,
            "loCode" to cleanCode,
            "className" to lo.className.trim().take(20),
            "subject" to lo.subject.trim().take(60),
            "domain" to lo.domain.trim().ifBlank { "Competency" }.take(80),
            "descriptionEn" to lo.descriptionEn.trim().ifBlank { lo.descriptionHi.trim() }.take(300),
            "descriptionHi" to lo.descriptionHi.trim().ifBlank { lo.descriptionEn.trim() }.take(300),
            "active" to lo.active,
            "isBuiltInSample" to false,
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!exists) {
            payload["createdByUid"] = uid
            payload["createdAt"] = FieldValue.serverTimestamp()
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
        } else {
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.update(payload))
        }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        handleFirestoreError(err, OperationType.WRITE, "$COL_LEARNING_OUTCOMES/${lo.id}")
    }

    suspend fun deleteLearningOutcome(docId: String): Result<Unit> = runCatching {
        requireUserId()
        require(docId.isNotBlank() && !docId.startsWith("sample_lo_")) {
            "डिफ़ॉल्ट नमूना LO को हटाया नहीं जा सकता; आप इसे संपादित कर सकते हैं।"
        }
        FirestoreCacheConfigurator.awaitOfflineSafe(losCol.document(docId).delete())
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        handleFirestoreError(err, OperationType.DELETE, "$COL_LEARNING_OUTCOMES/$docId")
    }

    // =========================================================================
    // 3. ANALYTIC RUBRIC CRUD
    // =========================================================================

    suspend fun saveAssessmentRubric(
        ownerId: String,
        authorizedUids: List<String>,
        actorName: String,
        rubric: AssessmentRubricDoc
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "School ownerId is required." }
        val criteria = rubric.parsedCriteria
        require(criteria.isNotEmpty()) { "रुब्रिक में कम से कम 1 मूल्यांकन मानदंड (Criterion) आवश्यक है।" }

        val docId = rubric.id.takeIf { it.isNotBlank() && !it.startsWith("sample_rubric_") }
            ?: "rubric_${sanitizeIdSegment(rubric.className)}_${sanitizeIdSegment(rubric.subject)}_${System.currentTimeMillis() % 100000}"
        val ref = rubricsCol.document(docId)
        val exists = FirestoreCacheConfigurator.safeGetDocument(ref)?.exists() == true
        val authList = (authorizedUids + cleanOwner + uid).filter { it.isNotBlank() }.distinct().take(300)
        val allMappedLos = criteria.flatMap { it.mappedLoCodes }.map { it.trim().uppercase() }
            .filter { it.isNotBlank() }.distinct().take(40)
        val maxTotal = criteria.sumOf { it.maxMarks }.coerceIn(1, 500)

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "authorizedUids" to authList,
            "titleEn" to rubric.titleEn.trim().ifBlank { "Class ${rubric.className} ${rubric.subject} Rubric" }.take(140),
            "titleHi" to rubric.titleHi.trim().ifBlank { rubric.titleEn.trim() }.take(160),
            "academicYear" to rubric.academicYear.trim().ifBlank { "2026-27" }.take(20),
            "wing" to rubric.wing.trim().ifBlank { MpBoardRubricEngine.wingForClass(rubric.className) }.take(40),
            "className" to rubric.className.trim().take(20),
            "subject" to rubric.subject.trim().take(60),
            "assessmentType" to rubric.assessmentTypeEnum.name,
            "maxTotalMarks" to maxTotal,
            "criteria" to criteria.map { it.toMap() },
            "mappedLoCodes" to allMappedLos,
            "active" to rubric.active,
            "isBuiltInSample" to false,
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!exists) {
            payload["createdByUid"] = uid
            payload["createdByName"] = actorName.trim().ifBlank { "Teacher" }.take(100)
            payload["createdAt"] = FieldValue.serverTimestamp()
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
        } else {
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.update(payload))
        }
        docId
    }.onFailure { err ->
        if (err is CancellationException) throw err
        handleFirestoreError(err, OperationType.WRITE, "$COL_ASSESSMENT_RUBRICS/${rubric.id}")
    }

    // =========================================================================
    // 4. STUDENT RUBRIC EVALUATION (SAVE DRAFT / SUBMIT / APPROVE / RETURN)
    // =========================================================================

    fun buildEvaluationSheetId(
        academicYear: String,
        className: String,
        section: String,
        subject: String,
        assessmentType: String,
        rubricId: String
    ): String {
        val raw = "eval_${sanitizeIdSegment(academicYear)}_${sanitizeIdSegment(className)}_" +
            "${sanitizeIdSegment(section)}_${sanitizeIdSegment(subject)}_${sanitizeIdSegment(assessmentType)}_" +
            "${sanitizeIdSegment(rubricId).take(24)}"
        return raw.take(120)
    }

    suspend fun saveOrSubmitEvaluationSheet(
        ownerId: String,
        authorizedUids: List<String>,
        actorName: String,
        sheet: StudentRubricEvaluationDoc,
        rows: List<StudentRubricRow>,
        submitToPrincipal: Boolean
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanOwner = ownerId.trim()
        require(cleanOwner.isNotBlank()) { "School ownerId is required." }

        val evaluatedRows = rows.filter { it.evaluated }
        if (submitToPrincipal) {
            require(evaluatedRows.isNotEmpty()) {
                "प्राचार्य को सबमिट करने से पहले कम से कम एक विद्यार्थी का रुब्रिक मूल्यांकन दर्ज करें।"
            }
        }

        val docId = sheet.id.takeIf { it.isNotBlank() } ?: buildEvaluationSheetId(
            academicYear = sheet.academicYear,
            className = sheet.className,
            section = sheet.section,
            subject = sheet.subject,
            assessmentType = sheet.assessmentType,
            rubricId = sheet.rubricId
        )
        val ref = evalsCol.document(docId)
        val existingSnap = FirestoreCacheConfigurator.safeGetDocument(ref)
        val exists = existingSnap?.exists() == true

        // Prevent teacher editing a locked sheet unless it was RETURNED or DRAFT
        if (exists) {
            val prevStatus = RubricEvaluationStatus.safeValueOf(existingSnap?.getString("status"))
            if (!prevStatus.isEditableByTeacher) {
                throw SecurityException("यह मूल्यांकन शीट लॉक है (${prevStatus.labelHi})। केवल प्राचार्य/सुपर एडमिन द्वारा वापस किए जाने पर ही संपादित किया जा सकता है।")
            }
        }

        val summarized = MpBoardRubricEngine.summarizeSheet(sheet, rows)
        val newStatus = if (submitToPrincipal) RubricEvaluationStatus.SUBMITTED else RubricEvaluationStatus.DRAFT
        val authList = (authorizedUids + cleanOwner + uid).filter { it.isNotBlank() }.distinct().take(300)
        val nowMillis = System.currentTimeMillis()

        val payload = hashMapOf<String, Any>(
            "ownerId" to cleanOwner,
            "authorizedUids" to authList,
            "academicYear" to summarized.academicYear.trim().ifBlank { "2026-27" }.take(20),
            "wing" to summarized.wing.trim().ifBlank { MpBoardRubricEngine.wingForClass(summarized.className) }.take(40),
            "className" to summarized.className.trim().take(20),
            "section" to summarized.section.trim().uppercase().take(10),
            "subject" to summarized.subject.trim().take(60),
            "assessmentType" to summarized.assessmentTypeEnum.name,
            "rubricId" to summarized.rubricId.trim().take(120),
            "rubricTitle" to summarized.rubricTitle.trim().take(160),
            "maxTotalMarks" to summarized.maxTotalMarks.coerceIn(1, 500),
            "status" to newStatus.name,
            "teacherUid" to uid,
            "teacherName" to actorName.trim().ifBlank { "Teacher" }.take(100),
            "submittedAtMillis" to if (submitToPrincipal) nowMillis else summarized.submittedAtMillis,
            "reviewedByUid" to summarized.reviewedByUid.take(128),
            "reviewedByName" to summarized.reviewedByName.take(100),
            "reviewedAtMillis" to summarized.reviewedAtMillis,
            "reviewRemark" to summarized.reviewRemark.take(300),
            "evaluatedCount" to summarized.evaluatedCount,
            "totalStudentsCount" to summarized.totalStudentsCount,
            "averagePercentage" to summarized.averagePercentage,
            "remedialCount" to summarized.remedialCount,
            "level4Count" to summarized.level4Count,
            "level3Count" to summarized.level3Count,
            "level2Count" to summarized.level2Count,
            "level1Count" to summarized.level1Count,
            "studentRows" to summarized.studentRows,
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        if (!exists) {
            payload["createdAt"] = FieldValue.serverTimestamp()
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.set(payload))
        } else {
            FirestoreCacheConfigurator.awaitOfflineSafe(ref.update(payload))
        }

        // Notify Principal / Super Admin on Submission using deterministic ID
        if (submitToPrincipal) {
            val notifId = "rubric_sub_${docId.take(96)}"
            val notifPayload = hashMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "type" to AppNotificationType.RUBRIC_ASSESSMENT_SUBMITTED.name,
                "targetAudience" to "ADMIN_PRINCIPAL",
                "targetUid" to cleanOwner,
                "title" to "रुब्रिक मूल्यांकन प्रस्तुत: कक्षा ${summarized.className}-${summarized.section} (${summarized.subject})",
                "message" to "$actorName ने ${summarized.assessmentTypeEnum.labelHi} (${summarized.evaluatedCount} विद्यार्थी, औसत ${summarized.averagePercentage}%) समीक्षा हेतु प्रस्तुत किया है।",
                "applicantUid" to uid,
                "applicantName" to actorName.take(100),
                "registrationStatus" to RubricEvaluationStatus.SUBMITTED.name,
                "actorUid" to uid,
                "actorName" to actorName.take(100),
                "readByUids" to emptyList<String>(),
                "isRead" to false,
                "createdAtMillis" to nowMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(notificationsCol.document(notifId).set(notifPayload)) }
        }
        docId
    }.onFailure { err ->
        if (err is CancellationException) throw err
        handleFirestoreError(err, OperationType.WRITE, "$COL_STUDENT_RUBRIC_EVALUATIONS/${sheet.id}")
    }

    suspend fun reviewEvaluationSheet(
        ownerId: String,
        sheet: StudentRubricEvaluationDoc,
        approve: Boolean,
        remark: String,
        reviewerName: String,
        reviewerCanApprove: Boolean,
        isSuperAdmin: Boolean
    ): Result<Unit> = runCatching {
        val reviewerUid = requireUserId()
        if (!reviewerCanApprove && !isSuperAdmin) {
            throw SecurityException("आपके खाते में रुब्रिक मूल्यांकन अनुमोदन (rubric.approve) की अनुमति सक्षम नहीं है।")
        }
        if (sheet.teacherUid.isNotBlank() && sheet.teacherUid == reviewerUid && !isSuperAdmin) {
            throw SecurityException("सुरक्षा नियम: शिक्षक अपने स्वयं के प्रस्तुत रुब्रिक मूल्यांकन को अनुमोदित नहीं कर सकते।")
        }
        val cleanRemark = remark.trim()
        if (!approve && cleanRemark.length < 3) {
            throw IllegalArgumentException("सुधार हेतु वापस करने के लिए स्पष्ट टिप्पणी (कम से कम 3 अक्षर) अनिवार्य है।")
        }

        val targetStatus = if (approve) RubricEvaluationStatus.APPROVED else RubricEvaluationStatus.RETURNED
        val nowMillis = System.currentTimeMillis()
        val ref = evalsCol.document(sheet.id)

        FirestoreCacheConfigurator.awaitOfflineSafe(
            ref.update(
                mapOf(
                    "status" to targetStatus.name,
                    "reviewedByUid" to reviewerUid,
                    "reviewedByName" to reviewerName.trim().ifBlank { "Principal" }.take(100),
                    "reviewedAtMillis" to nowMillis,
                    "reviewRemark" to cleanRemark.take(300),
                    "updatedByUid" to reviewerUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )

        // Notify submitting teacher
        if (sheet.teacherUid.isNotBlank()) {
            val notifId = "rubric_rev_${sheet.id.take(70)}_${nowMillis % 100000}"
            val notifType = if (approve) AppNotificationType.RUBRIC_ASSESSMENT_APPROVED else AppNotificationType.RUBRIC_ASSESSMENT_RETURNED
            val notifTitle = if (approve) {
                "रुब्रिक अनुमोदित: कक्षा ${sheet.className}-${sheet.section} (${sheet.subject})"
            } else {
                "रुब्रिक सुधार हेतु वापस: कक्षा ${sheet.className}-${sheet.section} (${sheet.subject})"
            }
            val notifMsg = if (approve) {
                "$reviewerName ने आपका ${sheet.assessmentTypeEnum.labelHi} रुब्रिक मूल्यांकन अनुमोदित व लॉक कर दिया है।"
            } else {
                "$reviewerName ने सुधार हेतु वापस किया — टिप्पणी: $cleanRemark"
            }
            val notifPayload = hashMapOf<String, Any>(
                "ownerId" to ownerId.trim(),
                "type" to notifType.name,
                "targetAudience" to "USER",
                "targetUid" to sheet.teacherUid,
                "title" to notifTitle.take(140),
                "message" to notifMsg.take(360),
                "applicantUid" to sheet.teacherUid,
                "applicantName" to sheet.teacherName.take(100),
                "registrationStatus" to targetStatus.name,
                "actorUid" to reviewerUid,
                "actorName" to reviewerName.take(100),
                "readByUids" to emptyList<String>(),
                "isRead" to false,
                "createdAtMillis" to nowMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching { FirestoreCacheConfigurator.awaitOfflineSafe(notificationsCol.document(notifId).set(notifPayload)) }
        }

        // Immutable Audit Log
        val auditPayload = hashMapOf<String, Any>(
            "ownerId" to ownerId.trim(),
            "action" to AuditLogAction.RUBRIC_ASSESSMENT_WORKFLOW.name,
            "actorUid" to reviewerUid,
            "actorName" to reviewerName.take(100),
            "actorRole" to if (isSuperAdmin) "SUPER_ADMIN" else "PRINCIPAL",
            "targetUid" to sheet.teacherUid.ifBlank { sheet.id }.take(128),
            "targetName" to "${sheet.className}-${sheet.section} ${sheet.subject} (${sheet.assessmentTypeEnum.labelEn})".take(120),
            "details" to "${if (approve) "APPROVED" else "RETURNED"} sheet ${sheet.id}. Remark: ${cleanRemark.ifBlank { "Approved" }}".take(400),
            "timestampMillis" to nowMillis,
            "createdAt" to FieldValue.serverTimestamp()
        )
        runCatching { FirestoreCacheConfigurator.awaitTaskOfflineSafe(auditLogsCol.add(auditPayload)) }
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        handleFirestoreError(err, OperationType.UPDATE, "$COL_STUDENT_RUBRIC_EVALUATIONS/${sheet.id}")
    }

    // =========================================================================
    // 5. SUPER ADMIN: UPDATE EDITABLE MP BOARD GRADING BANDS
    // =========================================================================

    suspend fun saveMpBoardGradingBands(
        ownerId: String,
        bands: List<MpBoardGradeBand>,
        isSuperAdmin: Boolean
    ): Result<Unit> = runCatching {
        requireUserId()
        if (!isSuperAdmin) {
            throw SecurityException("MP Board ग्रेडिंग बैंड में बदलाव केवल Owner / Super Admin ही कर सकते हैं।")
        }
        require(bands.size in 4..12) { "कम से कम 4 ग्रेड बैंड आवश्यक हैं।" }
        FirestoreCacheConfigurator.awaitOfflineSafe(
            settingsCol.document(ownerId.trim()).update(
                mapOf(
                    "mpBoardGradingBands" to bands.map { it.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        )
        Unit
    }.onFailure { err ->
        if (err is CancellationException) throw err
        handleFirestoreError(err, OperationType.UPDATE, "school_settings/$ownerId")
    }

    companion object {
        const val COL_LEARNING_OUTCOMES = "learning_outcomes"
        const val COL_ASSESSMENT_RUBRICS = "assessment_rubrics"
        const val COL_STUDENT_RUBRIC_EVALUATIONS = "student_rubric_evaluations"
    }
}
