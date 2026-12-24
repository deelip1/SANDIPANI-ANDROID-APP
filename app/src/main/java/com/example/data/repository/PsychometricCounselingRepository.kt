package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.CounselingCaseNote
import com.example.data.model.PsychometricTestTemplate
import com.example.data.model.PtmCounselingRecord
import com.example.data.model.StudentPsychometricResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Firestore repository for the Student Psychological Assessment, Career Counseling,
 * Confidential Case Management & PTM Counseling Tracker module.
 *
 * Strictly uses the named Firestore database ID (`R.string.firestore_database_id`) and
 * matches `firestore.rules` 1:1 across all 4 collections:
 * - `/psychometric_tests/{testId}`
 * - `/student_psychometric_results/{resultId}`
 * - `/counseling_case_notes/{noteId}` (strictly private to Counselor/Principal/Admin/Super Admin)
 * - `/ptm_counseling_records/{recordId}`
 */
class PsychometricCounselingRepository(context: Context) {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private val testsCol get() = db.collection(COL_PSYCHOMETRIC_TESTS)
    private val resultsCol get() = db.collection(COL_STUDENT_PSYCHOMETRIC_RESULTS)
    private val caseNotesCol get() = db.collection(COL_COUNSELING_CASE_NOTES)
    private val ptmCol get() = db.collection(COL_PTM_COUNSELING_RECORDS)

    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("लॉगिन आवश्यक है। (Sign-in required.)")

    private fun sanitizeDocId(raw: String, fallbackPrefix: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "${fallbackPrefix}_${System.currentTimeMillis()}" }
    }

    fun observeCustomTests(ownerId: String): Flow<List<PsychometricTestTemplate>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank() || auth.currentUser == null) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_PSYCHOMETRIC_TESTS:$cleanOwner",
            collectionGroup = COL_PSYCHOMETRIC_TESTS,
            queryProvider = { testsCol.whereEqualTo("ownerId", cleanOwner) },
            mapper = { snap ->
                snap.toObjects(
                    PsychometricTestTemplate::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
            },
            onError = { e -> Log.w(TAG, "observeCustomTests failed: ${e.message}") }
        )
    }

    fun observeResultsForStaff(ownerId: String): Flow<List<StudentPsychometricResult>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank() || auth.currentUser == null) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_STUDENT_PSYCHOMETRIC_RESULTS:$cleanOwner:staff",
            collectionGroup = COL_STUDENT_PSYCHOMETRIC_RESULTS,
            queryProvider = {
                resultsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("attemptDateIso", Query.Direction.DESCENDING)
                    .limit(100)
            },
            mapper = { snap ->
                snap.toObjects(
                    StudentPsychometricResult::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.attemptDateIso }
            },
            onError = { e -> Log.w(TAG, "observeResultsForStaff failed: ${e.message}") }
        )
    }

    fun observeResultsForLinkedStudent(ownerId: String, studentId: String): Flow<List<StudentPsychometricResult>> {
        val cleanOwner = ownerId.trim()
        val cleanStudent = studentId.trim()
        if (cleanOwner.isBlank() || cleanStudent.isBlank() || auth.currentUser == null) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_STUDENT_PSYCHOMETRIC_RESULTS:$cleanOwner:$cleanStudent",
            collectionGroup = COL_STUDENT_PSYCHOMETRIC_RESULTS,
            queryProvider = {
                resultsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .whereEqualTo("studentId", cleanStudent)
            },
            mapper = { snap ->
                snap.toObjects(
                    StudentPsychometricResult::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.attemptDateIso }
            },
            onError = { e -> Log.w(TAG, "observeResultsForLinkedStudent failed: ${e.message}") }
        )
    }

    fun observePrivateCaseNotes(ownerId: String): Flow<List<CounselingCaseNote>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank() || auth.currentUser == null) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_COUNSELING_CASE_NOTES:$cleanOwner",
            collectionGroup = COL_COUNSELING_CASE_NOTES,
            queryProvider = {
                caseNotesCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("sessionDateIso", Query.Direction.DESCENDING)
                    .limit(100)
            },
            mapper = { snap ->
                snap.toObjects(
                    CounselingCaseNote::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.sessionDateIso }
            },
            onError = { e -> Log.w(TAG, "observePrivateCaseNotes failed: ${e.message}") }
        )
    }

    fun observePtmRecords(ownerId: String): Flow<List<PtmCounselingRecord>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank() || auth.currentUser == null) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_PTM_COUNSELING_RECORDS:$cleanOwner",
            collectionGroup = COL_PTM_COUNSELING_RECORDS,
            queryProvider = {
                ptmCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("ptmDateIso", Query.Direction.DESCENDING)
                    .limit(100)
            },
            mapper = { snap ->
                snap.toObjects(
                    PtmCounselingRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.ptmDateIso }
            },
            onError = { e -> Log.w(TAG, "observePtmRecords failed: ${e.message}") }
        )
    }

    private suspend fun upsertPreservingCreatedAt(
        docRef: com.google.firebase.firestore.DocumentReference,
        uid: String,
        basePayload: HashMap<String, Any>
    ) {
        val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
        if (existing?.exists() == true) {
            val updatePayload = HashMap<String, Any>(basePayload).apply {
                put("updatedByUid", uid)
                put("updatedAt", FieldValue.serverTimestamp())
                remove("createdAt")
                remove("createdByUid")
            }
            try {
                FirestoreCacheConfigurator.awaitOfflineSafe(docRef.update(updatePayload))
                return
            } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
                if (e.code != com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) {
                    throw e
                }
            }
        }
        val createPayload = HashMap<String, Any>(basePayload).apply {
            put("createdByUid", uid)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedByUid", uid)
            put("updatedAt", FieldValue.serverTimestamp())
        }
        FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(createPayload))
    }

    private fun mapFirestoreFailure(operationHi: String, e: Exception): Exception {
        if (e is com.google.firebase.firestore.FirebaseFirestoreException) {
            return when (e.code) {
                com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    SecurityException(
                        "$operationHi विफल: पर्याप्त अनुमति नहीं है (PERMISSION_DENIED — कृपया Super Admin से अनुमति जाँचें या Firebase Rules पुनः प्रकाशित करें)।"
                    )
                com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE,
                com.google.firebase.firestore.FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    IllegalStateException(
                        "$operationHi विफल: नेटवर्क या सर्वर अनुपलब्ध है। कृपया इंटरनेट जाँचकर पुनः प्रयास करें।"
                    )
                else -> IllegalStateException("$operationHi विफल: ${e.localizedMessage ?: e.code.name}")
            }
        }
        return e
    }

    suspend fun saveCustomTest(ownerId: String, template: PsychometricTestTemplate): Result<String> {
        return try {
            val uid = requireUid()
            val cleanOwner = ownerId.trim()
            require(cleanOwner.isNotBlank()) { "School ownerId missing" }
            require(template.titleHi.isNotBlank() || template.titleEn.isNotBlank()) {
                "परीक्षण का शीर्षक आवश्यक है।"
            }
            require(template.questions.isNotEmpty() && template.questions.size <= 60) {
                "कम से कम 1 प्रश्न (अधिकतम 60) जोड़ें।"
            }

            val docId = sanitizeDocId(template.id, "ctest_${cleanOwner.take(12)}")
            val docRef = testsCol.document(docId)

            val payload = hashMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "titleHi" to template.titleHi.trim().take(180),
                "titleEn" to template.titleEn.trim().take(180),
                "batteryType" to template.batteryTypeEnum.name,
                "wingTarget" to template.wingTarget.trim().ifBlank { "ALL" }.take(30),
                "descriptionHi" to template.descriptionHi.trim().take(400),
                "descriptionEn" to template.descriptionEn.trim().take(400),
                "builtIn" to false,
                "active" to template.active,
                "questions" to template.questions.take(60),
                "createdByName" to template.createdByName.trim().take(120)
            )
            upsertPreservingCreatedAt(docRef = docRef, uid = uid, basePayload = payload)
            FirestoreCachedQueryStore.invalidateCollection(COL_PSYCHOMETRIC_TESTS)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "saveCustomTest failed", e)
            Result.failure(mapFirestoreFailure("कस्टम परीक्षण सहेजना", e))
        }
    }

    suspend fun deleteCustomTest(testId: String): Result<Unit> {
        return try {
            requireUid()
            val docId = sanitizeDocId(testId, "invalid")
            FirestoreCacheConfigurator.awaitOfflineSafe(testsCol.document(docId).delete())
            FirestoreCachedQueryStore.invalidateCollection(COL_PSYCHOMETRIC_TESTS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "deleteCustomTest failed", e)
            Result.failure(mapFirestoreFailure("कस्टम परीक्षण हटाना", e))
        }
    }

    suspend fun savePsychometricResult(result: StudentPsychometricResult): Result<String> {
        return try {
            val uid = requireUid()
            val cleanOwner = result.ownerId.trim()
            require(cleanOwner.isNotBlank() && result.studentId.isNotBlank()) {
                "विद्यालय या विद्यार्थी विवरण अधूरा है।"
            }
            val docId = sanitizeDocId(result.id, "psy_${result.studentId.take(24)}")
            val docRef = resultsCol.document(docId)

            val payload = hashMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "studentId" to result.studentId.trim().take(128),
                "studentName" to result.studentName.trim().take(140),
                "scholarNo" to result.scholarNo.trim().take(40),
                "className" to result.className.trim().take(20),
                "section" to result.section.trim().take(10),
                "wing" to result.wing.trim().take(30),
                "testId" to result.testId.trim().take(80),
                "testTitleHi" to result.testTitleHi.trim().take(180),
                "testTitleEn" to result.testTitleEn.trim().take(180),
                "batteryType" to result.batteryType.trim().take(40),
                "attemptMode" to result.attemptMode.trim().take(30),
                "languageUsed" to result.languageUsed.trim().take(20),
                "attemptStatus" to result.attemptStatus.trim().take(20),
                "attemptDateIso" to result.attemptDateIso.trim().take(20),
                "answeredCount" to result.answeredCount.coerceIn(0, 100),
                "totalQuestions" to result.totalQuestions.coerceIn(1, 100),
                "answersMap" to result.answersMap,
                "riasecScores" to result.riasecScores,
                "top3RiasecCode" to result.top3RiasecCode.trim().take(12),
                "recommendedStreams" to result.recommendedStreams.take(6),
                "recommendedSubjects" to result.recommendedSubjects.take(12),
                "recommendedActivities" to result.recommendedActivities.take(8),
                "multipleIntelligences" to result.multipleIntelligences,
                "topIntelligences" to result.topIntelligences.take(5),
                "oceanScores" to result.oceanScores,
                "eqScore" to result.eqScore.coerceIn(0, 100),
                "selfEsteemScore" to result.selfEsteemScore.coerceIn(0, 100),
                "peerHarmonyScore" to result.peerHarmonyScore.coerceIn(0, 100),
                "homeAdjustmentScore" to result.homeAdjustmentScore.coerceIn(0, 100),
                "schoolAdjustmentScore" to result.schoolAdjustmentScore.coerceIn(0, 100),
                "emotionalAdjustmentScore" to result.emotionalAdjustmentScore.coerceIn(0, 100),
                "varkScores" to result.varkScores,
                "dominantVark" to result.dominantVark.trim().take(40),
                "academicMotivationScore" to result.academicMotivationScore.coerceIn(0, 100),
                "examAnxietyRisk" to result.examAnxietyRisk.coerceIn(0, 100),
                "peerConflictRisk" to result.peerConflictRisk.coerceIn(0, 100),
                "isolationRisk" to result.isolationRisk.coerceIn(0, 100),
                "subjectDisinterestRisk" to result.subjectDisinterestRisk.coerceIn(0, 100),
                "digitalDistractionRisk" to result.digitalDistractionRisk.coerceIn(0, 100),
                "earlyWarningFlags" to result.earlyWarningFlags.take(12),
                "remedialRecommended" to result.remedialRecommended,
                "executiveSummaryHi" to result.executiveSummaryHi.take(1200),
                "executiveSummaryEn" to result.executiveSummaryEn.take(1200),
                "studyActionPlanHi" to result.studyActionPlanHi.take(1200),
                "studyActionPlanEn" to result.studyActionPlanEn.take(1200),
                "careerRoadmapHi" to result.careerRoadmapHi.take(1200),
                "careerRoadmapEn" to result.careerRoadmapEn.take(1200),
                "conductedByUid" to uid,
                "conductedByName" to result.conductedByName.trim().take(120)
            )
            upsertPreservingCreatedAt(docRef = docRef, uid = uid, basePayload = payload)
            FirestoreCachedQueryStore.invalidateCollection(COL_STUDENT_PSYCHOMETRIC_RESULTS)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "savePsychometricResult failed", e)
            Result.failure(mapFirestoreFailure("मनोवैज्ञानिक परीक्षण परिणाम सहेजना", e))
        }
    }

    suspend fun savePrivateCaseNote(note: CounselingCaseNote): Result<String> {
        return try {
            val uid = requireUid()
            val cleanOwner = note.ownerId.trim()
            require(cleanOwner.isNotBlank() && note.studentId.isNotBlank()) {
                "विद्यार्थी चयन आवश्यक है।"
            }
            require(note.summaryNotes.trim().length >= 3) {
                "काउंसलिंग सारांश नोट्स दर्ज करें।"
            }

            val docId = sanitizeDocId(note.id, "case_${note.studentId.take(20)}")
            val docRef = caseNotesCol.document(docId)

            val payload = hashMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "studentId" to note.studentId.trim().take(128),
                "studentName" to note.studentName.trim().take(140),
                "scholarNo" to note.scholarNo.trim().take(40),
                "className" to note.className.trim().take(20),
                "section" to note.section.trim().take(10),
                "sessionDateIso" to note.sessionDateIso.trim().take(20),
                "category" to note.categoryEnum.name,
                "confidentialityLevel" to note.confidentialityLevel.ifBlank { "CONFIDENTIAL_COUNSELOR_PRINCIPAL" }.take(50),
                "summaryNotes" to note.summaryNotes.trim().take(2000),
                "peerInvolvedNames" to note.peerInvolvedNames.trim().take(300),
                "triggerIdentified" to note.triggerIdentified.trim().take(400),
                "interventionPlan" to note.interventionPlan.trim().take(1500),
                "remedialLinked" to note.remedialLinked,
                "followUpDateIso" to note.followUpDateIso.trim().take(20),
                "followUpStatus" to note.followUpStatusEnum.name,
                "counselorUid" to uid,
                "counselorName" to note.counselorName.trim().take(120)
            )
            upsertPreservingCreatedAt(docRef = docRef, uid = uid, basePayload = payload)
            FirestoreCachedQueryStore.invalidateCollection(COL_COUNSELING_CASE_NOTES)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "savePrivateCaseNote failed", e)
            Result.failure(mapFirestoreFailure("गोपनीय काउंसलिंग नोट सहेजना", e))
        }
    }

    suspend fun deletePrivateCaseNote(noteId: String): Result<Unit> {
        return try {
            requireUid()
            FirestoreCacheConfigurator.awaitOfflineSafe(
                caseNotesCol.document(sanitizeDocId(noteId, "invalid")).delete()
            )
            FirestoreCachedQueryStore.invalidateCollection(COL_COUNSELING_CASE_NOTES)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "deletePrivateCaseNote failed", e)
            Result.failure(mapFirestoreFailure("काउंसलिंग नोट हटाना", e))
        }
    }

    suspend fun savePtmRecord(record: PtmCounselingRecord): Result<String> {
        return try {
            val uid = requireUid()
            val cleanOwner = record.ownerId.trim()
            require(cleanOwner.isNotBlank() && record.studentId.isNotBlank()) {
                "विद्यार्थी चयन आवश्यक है।"
            }
            val docId = sanitizeDocId(
                record.id.ifBlank { "ptm_${record.ptmDateIso.replace("-", "")}_${record.studentId.take(24)}" },
                "ptm"
            )
            val docRef = ptmCol.document(docId)

            val payload = hashMapOf<String, Any>(
                "ownerId" to cleanOwner,
                "ptmDateIso" to record.ptmDateIso.trim().take(20),
                "academicSession" to record.academicSession.trim().ifBlank { "2026-27" }.take(24),
                "wing" to record.wing.trim().take(30),
                "className" to record.className.trim().take(20),
                "section" to record.section.trim().take(10),
                "studentId" to record.studentId.trim().take(128),
                "studentName" to record.studentName.trim().take(140),
                "scholarNo" to record.scholarNo.trim().take(40),
                "parentMobile" to record.parentMobile.trim().take(24),
                "attendedBy" to record.attendedByEnum.name,
                "guardianName" to record.guardianName.trim().take(120),
                "academicPercentSnapshot" to record.academicPercentSnapshot.coerceIn(0.0, 100.0),
                "attendancePercentSnapshot" to record.attendancePercentSnapshot.coerceIn(0.0, 100.0),
                "linkedPsychometricResultId" to record.linkedPsychometricResultId.trim().take(120),
                "recommendedStreamSnapshot" to record.recommendedStreamSnapshot.trim().take(140),
                "dominantVarkSnapshot" to record.dominantVarkSnapshot.trim().take(40),
                "peerAdjustmentSummary" to record.peerAdjustmentSummary.trim().take(300),
                "parentFeedback" to record.parentFeedback.trim().take(1500),
                "streamConsentStatus" to record.streamConsentEnum.name,
                "preferredStreamByParent" to record.preferredStreamByParent.trim().take(120),
                "jointActionPlanItems" to record.jointActionPlanItems.take(12),
                "customActionPlan" to record.customActionPlan.trim().take(1000),
                "parentAcknowledged" to record.parentAcknowledged,
                "followUpDateIso" to record.followUpDateIso.trim().take(20),
                "followUpCompleted" to record.followUpCompleted,
                "conductedByUid" to uid,
                "conductedByName" to record.conductedByName.trim().take(120)
            )
            upsertPreservingCreatedAt(docRef = docRef, uid = uid, basePayload = payload)
            FirestoreCachedQueryStore.invalidateCollection(COL_PTM_COUNSELING_RECORDS)
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "savePtmRecord failed", e)
            Result.failure(mapFirestoreFailure("PTM काउंसलिंग रिकॉर्ड सहेजना", e))
        }
    }

    companion object {
        private const val TAG = "PsychometricRepo"
        const val COL_PSYCHOMETRIC_TESTS = "psychometric_tests"
        const val COL_STUDENT_PSYCHOMETRIC_RESULTS = "student_psychometric_results"
        const val COL_COUNSELING_CASE_NOTES = "counseling_case_notes"
        const val COL_PTM_COUNSELING_RECORDS = "ptm_counseling_records"
    }
}
