package com.example.data.repository

import android.util.Log
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.LessonPlanRecord
import com.example.data.model.SyllabusChapterEntry
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Firestore repository for AI Daily Lesson Plans (`lesson_plans`) and
 * Principal-editable MP Board / NCERT Syllabus catalog (`lesson_syllabus_chapters`).
 *
 * Strictly aligns queries with `firestore.rules`:
 * - Principal / Admin: observes all school lesson plans (`.whereEqualTo("ownerId", ownerId)`)
 * - Teacher: observes only their own saved lesson plans
 *   (`.whereEqualTo("ownerId", ownerId).whereEqualTo("teacherUid", teacherUid)`)
 */
class LessonPlanRepository(
    private val db: FirebaseFirestore
) {
    private val plansCol get() = db.collection(COL_LESSON_PLANS)
    private val syllabusCol get() = db.collection(COL_SYLLABUS_CHAPTERS)

    private fun requireUid(): String =
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("कृपया जारी रखने के लिए Google खाते से साइन इन करें।")

    fun observeLessonPlans(
        ownerId: String,
        currentUid: String,
        isPrincipalOrAdmin: Boolean
    ): Flow<List<LessonPlanRecord>> {
        val cleanOwner = ownerId.trim()
        val cleanUid = currentUid.trim()
        if (cleanOwner.isBlank() || cleanUid.isBlank()) return flowOf(emptyList())
        val query = if (isPrincipalOrAdmin) {
            plansCol
                .whereEqualTo("ownerId", cleanOwner)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(80)
        } else {
            plansCol
                .whereEqualTo("ownerId", cleanOwner)
                .whereEqualTo("teacherUid", cleanUid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(80)
        }
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_LESSON_PLANS:$cleanOwner:${if (isPrincipalOrAdmin) "all" else cleanUid}",
            collectionGroup = COL_LESSON_PLANS,
            queryProvider = { query },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(LessonPlanRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.onFailure { err ->
                        Log.w(TAG, "Skipping malformed lesson_plan doc ${doc.id}", err)
                    }.getOrNull()
                }.sortedWith(
                    compareByDescending<LessonPlanRecord> { it.teachingDateIso }
                        .thenByDescending { it.updatedAt?.seconds ?: 0L }
                )
            },
            onError = { err -> Log.e(TAG, "Error observing lesson_plans", err) }
        )
    }

    suspend fun loadLessonPlansPage(
        ownerId: String,
        currentUid: String,
        isPrincipalOrAdmin: Boolean,
        cursor: DocumentSnapshot? = null,
        pageSize: Int = 80
    ): FirestoreCachedQueryStore.FirestorePageResult<LessonPlanRecord> {
        val cleanOwner = ownerId.trim()
        val cleanUid = currentUid.trim()
        if (cleanOwner.isBlank() || cleanUid.isBlank()) {
            return FirestoreCachedQueryStore.FirestorePageResult(emptyList(), null, false)
        }
        return FirestoreCachedQueryStore.fetchPaginatedPage(
            cacheKey = "${COL_LESSON_PLANS}_page:$cleanOwner:${if (isPrincipalOrAdmin) "all" else cleanUid}",
            collectionGroup = COL_LESSON_PLANS,
            pageSize = pageSize,
            cursor = cursor,
            queryProvider = {
                if (isPrincipalOrAdmin) {
                    plansCol
                        .whereEqualTo("ownerId", cleanOwner)
                        .orderBy("updatedAt", Query.Direction.DESCENDING)
                } else {
                    plansCol
                        .whereEqualTo("ownerId", cleanOwner)
                        .whereEqualTo("teacherUid", cleanUid)
                        .orderBy("updatedAt", Query.Direction.DESCENDING)
                }
            },
            docListMapper = { docs ->
                docs.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(LessonPlanRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.getOrNull()
                }
            },
            onError = { err -> Log.e(TAG, "Error paginating lesson_plans", err) }
        )
    }

    fun observeSyllabusChapters(ownerId: String): Flow<List<SyllabusChapterEntry>> {
        val cleanOwner = ownerId.trim()
        if (cleanOwner.isBlank()) return flowOf(emptyList())
        return FirestoreCachedQueryStore.observeCachedList(
            cacheKey = "$COL_SYLLABUS_CHAPTERS:$cleanOwner",
            collectionGroup = COL_SYLLABUS_CHAPTERS,
            queryProvider = { syllabusCol.whereEqualTo("ownerId", cleanOwner) },
            mapper = { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(SyllabusChapterEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.onFailure { err ->
                        Log.w(TAG, "Skipping malformed syllabus doc ${doc.id}", err)
                    }.getOrNull()
                }.sortedWith(
                    compareBy<SyllabusChapterEntry> { it.className.toIntOrNull() ?: 99 }
                        .thenBy { it.subjectName }
                        .thenBy { it.chapterNumber }
                )
            },
            onError = { err -> Log.e(TAG, "Error observing lesson_syllabus_chapters", err) }
        )
    }

    suspend fun saveLessonPlan(
        ownerId: String,
        plan: LessonPlanRecord
    ): Result<String> {
        val docRef = if (plan.id.isNotBlank()) plansCol.document(plan.id) else plansCol.document()
        val path = "$COL_LESSON_PLANS/${docRef.id}"
        return try {
            val uid = requireUid()
            val existing = if (plan.id.isNotBlank()) {
                FirestoreCacheConfigurator.safeGetDocument(docRef)
            } else null

            val existingCreatedAt = if (existing?.exists() == true) existing.getTimestamp("createdAt") else null
            val existingCreatedBy = if (existing?.exists() == true) existing.getString("createdByUid") else null
            val existingTeacherUid = if (existing?.exists() == true) existing.getString("teacherUid") else null

            val normalized = plan.copy(
                id = docRef.id,
                ownerId = ownerId,
                teacherUid = existingTeacherUid?.takeIf { it.isNotBlank() } ?: plan.teacherUid.ifBlank { uid }
            )
            val payload = normalized.toFirestoreMap(
                ownerId = ownerId,
                actorUid = uid,
                existingCreatedAt = existingCreatedAt,
                existingCreatedByUid = existingCreatedBy
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COL_LESSON_PLANS)
            Result.success(docRef.id)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLessonPlan(planId: String): Result<Unit> {
        val path = "$COL_LESSON_PLANS/$planId"
        return try {
            requireUid()
            FirestoreCacheConfigurator.awaitOfflineSafe(plansCol.document(planId).delete())
            FirestoreCachedQueryStore.invalidateCollection(COL_LESSON_PLANS)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSyllabusChapter(
        ownerId: String,
        chapter: SyllabusChapterEntry
    ): Result<String> {
        val isCustomDoc = chapter.id.isNotBlank() && !chapter.id.startsWith("default_")
        val docRef = if (isCustomDoc) syllabusCol.document(chapter.id) else syllabusCol.document()
        val path = "$COL_SYLLABUS_CHAPTERS/${docRef.id}"
        return try {
            val uid = requireUid()
            val existing = if (isCustomDoc) FirestoreCacheConfigurator.safeGetDocument(docRef) else null
            val payload = chapter.toFirestoreMap(
                ownerId = ownerId,
                actorUid = uid,
                existingCreatedAt = if (existing?.exists() == true) existing.getTimestamp("createdAt") else null,
                existingCreatedByUid = if (existing?.exists() == true) existing.getString("createdByUid") else null
            )
            FirestoreCacheConfigurator.awaitOfflineSafe(docRef.set(payload))
            FirestoreCachedQueryStore.invalidateCollection(COL_SYLLABUS_CHAPTERS)
            Result.success(docRef.id)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSyllabusChapter(chapterId: String): Result<Unit> {
        val path = "$COL_SYLLABUS_CHAPTERS/$chapterId"
        return try {
            requireUid()
            FirestoreCacheConfigurator.awaitOfflineSafe(syllabusCol.document(chapterId).delete())
            FirestoreCachedQueryStore.invalidateCollection(COL_SYLLABUS_CHAPTERS)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "LessonPlanRepository"
        const val COL_LESSON_PLANS = "lesson_plans"
        const val COL_SYLLABUS_CHAPTERS = "lesson_syllabus_chapters"
    }
}
