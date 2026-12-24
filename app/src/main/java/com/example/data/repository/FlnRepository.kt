package com.example.data.repository

import android.util.Log
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.FlnAssessmentRecord
import com.example.data.model.FlnFrameworkConfig
import com.example.data.model.FlnSupportRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Firestore repository for the complete AI-Powered FLN Module (Classes 1–5):
 * - `fln_frameworks` (school FLN header metadata & Super Admin Class 4-5 frameworks)
 * - `fln_assessments` (student-wise periodic FLN competency assessments + immutable audit history)
 * - `fln_support_records` (learning groups, AI remedial plans, reusable AI worksheets, FLN reminders)
 */
class FlnRepository(
    private val db: FirebaseFirestore
) {
    private val frameworksCol get() = db.collection(COL_FRAMEWORKS)
    private val assessmentsCol get() = db.collection(COL_ASSESSMENTS)
    private val supportCol get() = db.collection(COL_SUPPORT)

    private fun requireUid(): String =
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("कृपया जारी रखने के लिए Google खाते से साइन इन करें।")

    fun observeFrameworks(ownerId: String): Flow<List<FlnFrameworkConfig>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_FRAMEWORKS:$cleanOwner",
            collectionGroup = COL_FRAMEWORKS,
            queryProvider = { frameworksCol.whereEqualTo("ownerId", cleanOwner) },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(FlnFrameworkConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.onFailure { err -> Log.w(TAG, "Skipping malformed fln_framework ${doc.id}", err) }.getOrNull()
                }
            },
            onError = { err -> Log.e(TAG, "Error observing fln_frameworks", err) }
        )
    }

    fun observeAssessments(ownerId: String): Flow<List<FlnAssessmentRecord>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_ASSESSMENTS:$cleanOwner",
            collectionGroup = COL_ASSESSMENTS,
            queryProvider = {
                assessmentsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .limit(150)
            },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(FlnAssessmentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.onFailure { err -> Log.w(TAG, "Skipping malformed fln_assessment ${doc.id}", err) }.getOrNull()
                }
            },
            onError = { err -> Log.e(TAG, "Error observing fln_assessments", err) }
        )
    }

    suspend fun loadAssessmentsPage(
        ownerId: String,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 80
    ): FirestoreCachedQueryStore.FirestorePageResult<FlnAssessmentRecord> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) {
            return FirestoreCachedQueryStore.FirestorePageResult(emptyList(), null, false)
        }
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "${COL_ASSESSMENTS}_page:$cleanOwner",
            collectionGroup = COL_ASSESSMENTS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                assessmentsCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(FlnAssessmentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.getOrNull()
                }
            },
            onError = { err -> Log.e(TAG, "Error paginating fln_assessments", err) }
        )
    }

    fun observeSupportRecords(ownerId: String): Flow<List<FlnSupportRecord>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_SUPPORT:$cleanOwner",
            collectionGroup = COL_SUPPORT,
            queryProvider = {
                supportCol
                    .whereEqualTo("ownerId", cleanOwner)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .limit(100)
            },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(FlnSupportRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.onFailure { err -> Log.w(TAG, "Skipping malformed fln_support_record ${doc.id}", err) }.getOrNull()
                }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
            },
            onError = { err -> Log.e(TAG, "Error observing fln_support_records", err) }
        )
    }

    suspend fun saveFramework(ownerId: String, config: FlnFrameworkConfig): Result<String> {
        val docId = config.id.ifBlank { "fw_${ownerId.take(12)}_${config.className}_${config.subject}" }
        val docRef = frameworksCol.document(docId)
        val path = "$COL_FRAMEWORKS/$docId"
        return try {
            val uid = requireUid()
            val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
            val payload = config.toFirestoreMap(
                ownerId = ownerId,
                actorUid = uid,
                existingCreatedAt = if (existing?.exists() == true) existing.getTimestamp("createdAt") else null,
                existingCreatedByUid = if (existing?.exists() == true) existing.getString("createdByUid") else null
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COL_FRAMEWORKS)
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Upserts a deterministic FLN assessment record for a specific `(session, period, class, section, subject, student)`
     * while strictly preserving prior period records and appending immutable audit history entries.
     */
    suspend fun saveAssessment(
        ownerId: String,
        record: FlnAssessmentRecord,
        auditActionSummary: String
    ): Result<String> {
        val docId = record.id.ifBlank {
            FlnAssessmentRecord.deterministicDocId(
                ownerId = ownerId,
                session = record.academicSession,
                period = record.assessmentPeriod,
                className = record.className,
                section = record.section,
                subject = record.subjectEnum,
                studentId = record.studentId
            )
        }
        val docRef = assessmentsCol.document(docId)
        val path = "$COL_ASSESSMENTS/$docId"
        return try {
            val uid = requireUid()
            val existing = FirestoreCacheConfigurator.safeGetDocument(docRef)
            val existingLogs: List<Map<String, Any>> = if (existing?.exists() == true) {
                @Suppress("UNCHECKED_CAST")
                (existing.get("auditLogs") as? List<Map<String, Any>>).orEmpty()
            } else {
                record.auditLogs
            }
            val newAuditEntry = mapOf(
                "at" to record.assessmentDateDdMmYyyy,
                "actorUid" to uid,
                "actor" to record.teacherName.ifBlank { uid },
                "change" to auditActionSummary
            )
            val mergedLogs = (existingLogs + newAuditEntry).takeLast(100)
            val payload = record.copy(id = docId, auditLogs = mergedLogs).toFirestoreMap(
                ownerId = ownerId,
                actorUid = uid,
                existingCreatedAt = if (existing?.exists() == true) existing.getTimestamp("createdAt") else null,
                existingCreatedByUid = if (existing?.exists() == true) existing.getString("createdByUid") else null
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COL_ASSESSMENTS)
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSupportRecord(ownerId: String, record: FlnSupportRecord): Result<String> {
        val docRef = if (record.id.isNotBlank()) supportCol.document(record.id) else supportCol.document()
        val path = "$COL_SUPPORT/${docRef.id}"
        return try {
            val uid = requireUid()
            val existing = if (record.id.isNotBlank()) FirestoreCacheConfigurator.safeGetDocument(docRef) else null
            val payload = record.copy(id = docRef.id).toFirestoreMap(
                ownerId = ownerId,
                actorUid = uid,
                existingCreatedAt = if (existing?.exists() == true) existing.getTimestamp("createdAt") else null,
                existingCreatedByUid = if (existing?.exists() == true) existing.getString("createdByUid") else null
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COL_SUPPORT)
            Result.success(docRef.id)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSupportRecord(recordId: String): Result<Unit> {
        val path = "$COL_SUPPORT/$recordId"
        return try {
            requireUid()
            FirestoreCacheConfigurator.awaitOfflineSafe(supportCol.document(recordId).delete())
            FirestoreCachedQueryStore.invalidateCollection(COL_SUPPORT)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "FlnRepository"
        const val COL_FRAMEWORKS = "fln_frameworks"
        const val COL_ASSESSMENTS = "fln_assessments"
        const val COL_SUPPORT = "fln_support_records"
    }
}
