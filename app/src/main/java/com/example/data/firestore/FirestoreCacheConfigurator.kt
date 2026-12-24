package com.example.data.firestore

import android.content.Context
import android.util.Log
import com.example.R
import com.example.util.NetworkConnectivityMonitor
import com.example.util.isLikelyOfflineError
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

enum class WriteSyncOutcome {
    SYNCED_ONLINE,
    QUEUED_OFFLINE
}

/**
 * Configures Firestore's local persistent disk cache (UNLIMITED size) once on app startup so ALL
 * modules (Attendance, Term Examinations, Pratibha Parv, Timetable, Students, Staff, Rubrics,
 * Bus GPS, WhatsApp Groups, Notifications) work seamlessly offline and automatically sync in the
 * background as soon as internet connectivity is restored.
 *
 * Also manages quota-exhaustion circuit breaking (`RESOURCE_EXHAUSTED`) so daily read-limit errors
 * stop retry loops immediately and seamlessly serve persistent local cache.
 */
object FirestoreCacheConfigurator {
    private const val TAG = "FirestoreCacheConfig"
    const val OFFLINE_READ_TIMEOUT_MS = 1500L
    const val OFFLINE_WRITE_TIMEOUT_MS = 1500L
    const val QUOTA_COOLDOWN_MS = 10 * 60 * 1000L
    const val OFFLINE_SAVED_TOAST = "ऑफ़लाइन सेव किया गया • इंटरनेट आने पर स्वतः सिंक होगा"
    const val QUOTA_EXCEEDED_TOAST =
        "दैनिक डेटाबेस रीड सीमा समाप्त हो गई है — कैश डेटा दिखाया जा रहा है, कृपया बाद में पुनः प्रयास करें।"

    @Volatile
    private var configured = false
    @Volatile
    private var defaultDbConfigured = false
    @Volatile
    private var appContextRef: Context? = null
    @Volatile
    private var quotaCooldownUntilMillis: Long = 0L

    private val _quotaExceededNotice = MutableStateFlow<String?>(null)
    val quotaExceededNotice: StateFlow<String?> = _quotaExceededNotice.asStateFlow()

    fun isOnlineNow(): Boolean {
        val ctx = appContextRef ?: return true
        return NetworkConnectivityMonitor.isOnlineNow(ctx)
    }

    fun isQuotaCooldownActive(): Boolean = System.currentTimeMillis() < quotaCooldownUntilMillis

    fun markQuotaExceeded() {
        quotaCooldownUntilMillis = System.currentTimeMillis() + QUOTA_COOLDOWN_MS
        _quotaExceededNotice.value = QUOTA_EXCEEDED_TOAST
        Log.w(TAG, "Firestore RESOURCE_EXHAUSTED detected — entering ${QUOTA_COOLDOWN_MS / 60000}m cache-only cooldown.")
    }

    fun resetQuotaCooldown() {
        quotaCooldownUntilMillis = 0L
        _quotaExceededNotice.value = null
    }

    fun dismissQuotaNotice() {
        _quotaExceededNotice.value = null
    }

    fun isQuotaExceededThrowable(error: Throwable?): Boolean {
        if (error == null) return false
        val chain = generateSequence(error) { it.cause }.toList()
        return chain.any { err ->
            val msg = err.message.orEmpty()
            (err is FirebaseFirestoreException &&
                err.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED) ||
                msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                msg.contains("resource-exhausted", ignoreCase = true) ||
                msg.contains("quota exceeded", ignoreCase = true)
        }
    }

    fun isOfflineThrowable(error: Throwable?): Boolean {
        if (error == null) return false
        if (isQuotaExceededThrowable(error)) return false
        if (error is TimeoutCancellationException) return true
        if (isLikelyOfflineError(error)) return true
        val chain = generateSequence(error) { it.cause }.toList()
        return chain.any { err ->
            err.message.orEmpty().contains("failed to get document", ignoreCase = true) ||
                err.message.orEmpty().contains("client is offline", ignoreCase = true) ||
                (err is FirebaseFirestoreException && (
                    err.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                        err.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                    ))
        }
    }

    /**
     * Returns [onlineMessage] when online, or the standard Hindi offline-queued toast
     * ([OFFLINE_SAVED_TOAST]) when offline so users know local changes will auto-sync.
     */
    fun writeFeedback(onlineMessage: String): String =
        if (isOnlineNow()) onlineMessage else OFFLINE_SAVED_TOAST

    /**
     * Converts any [error] into a user-safe message:
     * - Detects `RESOURCE_EXHAUSTED` first and returns [QUOTA_EXCEEDED_TOAST] while activating cooldown.
     * - Never surfaces raw `"Failed to get document because the client is offline"` text.
     * - For offline read failures (`isWriteOperation == false`), returns `null` so the UI
     *   silently relies on cached state instead of showing an error toast.
     * - For offline write timeouts/errors (`isWriteOperation == true`), returns [OFFLINE_SAVED_TOAST].
     */
    fun formatOfflineSafeError(
        error: Throwable?,
        fallback: String,
        isWriteOperation: Boolean = false
    ): String? {
        if (isQuotaExceededThrowable(error)) {
            markQuotaExceeded()
            return QUOTA_EXCEEDED_TOAST
        }
        val raw = buildString {
            error?.message?.let { append(it).append(' ') }
            error?.localizedMessage?.let { append(it) }
        }
        val offlineError = isOfflineThrowable(error) ||
            !isOnlineNow() ||
            raw.contains("failed to get document", ignoreCase = true) ||
            raw.contains("client is offline", ignoreCase = true)
        if (offlineError) {
            return if (isWriteOperation) OFFLINE_SAVED_TOAST else null
        }
        return error?.localizedMessage?.trim()?.takeIf { it.isNotBlank() }
            ?: error?.message?.trim()?.takeIf { it.isNotBlank() }
            ?: fallback
    }

    fun getDatabase(context: Context): FirebaseFirestore {
        val appContext = context.applicationContext
        appContextRef = appContext
        val databaseId = appContext.getString(R.string.firestore_database_id).trim()
        return if (databaseId.isNotBlank()) {
            FirebaseFirestore.getInstance(databaseId)
        } else {
            FirebaseFirestore.getInstance()
        }
    }

    fun ensureConfigured(context: Context) {
        appContextRef = context.applicationContext
        if (configured && defaultDbConfigured) return
        synchronized(this) {
            if (!configured) {
                runCatching {
                    val db = getDatabase(context)
                    db.firestoreSettings = firestoreSettings {
                        setLocalCacheSettings(
                            persistentCacheSettings {
                                setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                            }
                        )
                    }
                    configured = true
                    Log.d(TAG, "Firestore unlimited persistent offline cache configured.")
                }.onFailure { err ->
                    configured = true
                    Log.w(TAG, "Firestore cache already active or skipped: ${err.message}")
                }
            }
            if (!defaultDbConfigured) {
                defaultDbConfigured = true
            }
        }
    }

    /**
     * Nudges Firestore's background sync engine to immediately reconnect and flush queued offline writes
     * across every collection when Android network connectivity returns.
     */
    fun ensureNetworkEnabled(context: Context) {
        appContextRef = context.applicationContext
        runCatching {
            getDatabase(context).enableNetwork()
        }.onFailure { err ->
            Log.w(TAG, "Firestore enableNetwork skipped: ${err.message}")
        }
    }

    /**
     * Offline-safe & quota-safe single-document read:
     * - If offline OR in quota cooldown, reads directly from `Source.CACHE` (0 server reads).
     * - If online, tries `Source.DEFAULT` with bounded [onlineTimeoutMs]; on `RESOURCE_EXHAUSTED`
     *   marks cooldown immediately and falls back to `Source.CACHE`.
     */
    suspend fun safeGetDocument(
        docRef: DocumentReference,
        onlineTimeoutMs: Long = OFFLINE_READ_TIMEOUT_MS
    ): DocumentSnapshot? {
        if (!isOnlineNow() || isQuotaCooldownActive()) {
            return runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
        }
        return try {
            withTimeout(onlineTimeoutMs) {
                docRef.get(Source.DEFAULT).await()
            }
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
        } catch (e: Exception) {
            if (isQuotaExceededThrowable(e)) {
                markQuotaExceeded()
            } else if (!isOfflineThrowable(e)) {
                Log.w(TAG, "safeGetDocument fallback to cache for ${docRef.path}: ${e.message}")
            }
            runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
        }
    }

    /**
     * Offline-safe & quota-safe collection/query read:
     * - If offline OR in quota cooldown, reads directly from `Source.CACHE` (0 server reads).
     * - If online, tries `Source.DEFAULT` with bounded [onlineTimeoutMs]; on `RESOURCE_EXHAUSTED`,
     *   marks cooldown immediately and falls back to `Source.CACHE`.
     */
    suspend fun safeGetQuery(
        query: Query,
        onlineTimeoutMs: Long = OFFLINE_READ_TIMEOUT_MS
    ): QuerySnapshot? {
        if (!isOnlineNow() || isQuotaCooldownActive()) {
            return runCatching { query.get(Source.CACHE).await() }.getOrNull()
        }
        return try {
            withTimeout(onlineTimeoutMs) {
                query.get(Source.DEFAULT).await()
            }
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            runCatching { query.get(Source.CACHE).await() }.getOrNull()
        } catch (e: Exception) {
            if (isQuotaExceededThrowable(e)) {
                markQuotaExceeded()
            } else if (!isOfflineThrowable(e)) {
                Log.w(TAG, "safeGetQuery fallback to cache: ${e.message}")
            }
            runCatching { query.get(Source.CACHE).await() }.getOrNull()
        }
    }

    /**
     * Lightweight server-side count using `AggregateSource.SERVER` (costs max 1 read per 1,000 docs).
     * Returns `null` cleanly if offline, in quota cooldown, or if permission/timeout prevents aggregation.
     */
    suspend fun safeCountFromServer(
        query: Query,
        onlineTimeoutMs: Long = OFFLINE_READ_TIMEOUT_MS
    ): Long? {
        if (!isOnlineNow() || isQuotaCooldownActive()) return null
        return try {
            withTimeout(onlineTimeoutMs) {
                query.count().get(AggregateSource.SERVER).await().count
            }
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            null
        } catch (e: Exception) {
            if (isQuotaExceededThrowable(e)) {
                markQuotaExceeded()
            }
            null
        }
    }

    /**
     * Cache-first single-document read for instant offline-first & quota-saving UX:
     * 1) Reads local persistent cache immediately (sub-5ms, 0 server reads).
     * 2) Only falls back to server (with a bounded timeout) if missing locally AND online AND not quota-limited.
     */
    suspend fun getCacheFirst(
        docRef: DocumentReference,
        onlineTimeoutMs: Long = OFFLINE_READ_TIMEOUT_MS
    ): DocumentSnapshot? {
        val cached = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
        if (cached != null) return cached
        return safeGetDocument(docRef, onlineTimeoutMs)
    }

    /**
     * Awaits a Firestore write/batch task safely for offline-first UX and returns whether
     * it completed on the server or was queued locally for automatic background sync.
     */
    suspend fun awaitOfflineSafeResult(
        task: Task<Void>,
        onlineTimeoutMs: Long = OFFLINE_WRITE_TIMEOUT_MS
    ): WriteSyncOutcome {
        if (!isOnlineNow()) {
            return WriteSyncOutcome.QUEUED_OFFLINE
        }
        return try {
            withTimeout(onlineTimeoutMs) {
                task.await()
            }
            WriteSyncOutcome.SYNCED_ONLINE
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            Log.d(TAG, "Firestore write queued locally for background sync after ${onlineTimeoutMs}ms.")
            WriteSyncOutcome.QUEUED_OFFLINE
        } catch (e: Exception) {
            if (isQuotaExceededThrowable(e)) {
                markQuotaExceeded()
                throw e
            }
            if (isOfflineThrowable(e)) {
                Log.d(TAG, "Firestore write queued locally due to offline/unavailable network: ${e.message}")
                WriteSyncOutcome.QUEUED_OFFLINE
            } else {
                throw e
            }
        }
    }

    /**
     * Awaits a Firestore write/batch task safely for offline-first UX:
     * - Firestore persists the write to its local disk cache immediately before returning [task].
     * - When the device is offline, returns immediately so the UI never hangs while offline;
     *   Firestore automatically syncs the queued write in the background on reconnect.
     * - When online, awaits server confirmation (surfacing real security/validation errors) with
     *   a bounded timeout so spotty connections still fall back smoothly to background sync.
     */
    suspend fun awaitOfflineSafe(
        task: Task<Void>,
        onlineTimeoutMs: Long = OFFLINE_WRITE_TIMEOUT_MS
    ) {
        awaitOfflineSafeResult(task, onlineTimeoutMs)
    }

    /**
     * Awaits a generic Firestore task (e.g., `CollectionReference.add(...)`) safely for offline-first UX.
     */
    suspend fun <T> awaitTaskOfflineSafe(
        task: Task<T>,
        onlineTimeoutMs: Long = OFFLINE_WRITE_TIMEOUT_MS
    ): T? {
        if (!isOnlineNow()) {
            return null
        }
        return try {
            withTimeout(onlineTimeoutMs) {
                task.await()
            }
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            Log.d(TAG, "Firestore task queued locally for background sync after ${onlineTimeoutMs}ms.")
            null
        } catch (e: Exception) {
            if (isQuotaExceededThrowable(e)) {
                markQuotaExceeded()
                throw e
            }
            if (isOfflineThrowable(e)) {
                Log.d(TAG, "Firestore task queued locally due to offline/unavailable network: ${e.message}")
                null
            } else {
                throw e
            }
        }
    }

    sealed class BatchWriteOp {
        data class Set(
            val ref: DocumentReference,
            val data: Map<String, Any>,
            val merge: Boolean = false
        ) : BatchWriteOp()

        data class Update(
            val ref: DocumentReference,
            val fields: Map<String, Any>
        ) : BatchWriteOp()

        data class Delete(val ref: DocumentReference) : BatchWriteOp()
    }

    /**
     * Commits arbitrarily large write lists atomically in safe chunks (`<= 450`, default `380`)
     * so callers NEVER exceed Firestore's hard 500-operation per-batch cap.
     */
    suspend fun commitBatchedWrites(
        db: FirebaseFirestore,
        ops: List<BatchWriteOp>,
        chunkSize: Int = 380,
        onlineTimeoutMs: Long = OFFLINE_WRITE_TIMEOUT_MS
    ): Int {
        if (ops.isEmpty()) return 0
        val safeChunk = chunkSize.coerceIn(1, 450)
        var committed = 0
        ops.chunked(safeChunk).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { op ->
                when (op) {
                    is BatchWriteOp.Set -> if (op.merge) {
                        batch.set(op.ref, op.data, com.google.firebase.firestore.SetOptions.merge())
                    } else {
                        batch.set(op.ref, op.data)
                    }
                    is BatchWriteOp.Update -> batch.update(op.ref, op.fields)
                    is BatchWriteOp.Delete -> batch.delete(op.ref)
                }
            }
            awaitOfflineSafe(batch.commit(), onlineTimeoutMs)
            committed += chunk.size
        }
        return committed
    }
}


