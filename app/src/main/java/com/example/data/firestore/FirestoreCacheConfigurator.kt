package com.example.data.firestore

import android.content.Context
import android.util.Log
import com.example.R
import com.example.util.NetworkConnectivityMonitor
import com.example.util.isLikelyOfflineError
import com.google.android.gms.tasks.Task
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
 */
object FirestoreCacheConfigurator {
    private const val TAG = "FirestoreCacheConfig"
    const val OFFLINE_READ_TIMEOUT_MS = 1500L
    const val OFFLINE_WRITE_TIMEOUT_MS = 1500L
    const val OFFLINE_SAVED_TOAST = "ऑफ़लाइन सेव किया गया • इंटरनेट आने पर स्वतः सिंक होगा"

    @Volatile
    private var configured = false
    @Volatile
    private var appContextRef: Context? = null

    fun isOnlineNow(): Boolean {
        val ctx = appContextRef ?: return true
        return NetworkConnectivityMonitor.isOnlineNow(ctx)
    }

    fun isOfflineThrowable(error: Throwable?): Boolean {
        if (error == null) return false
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
        if (configured) return
        synchronized(this) {
            if (configured) return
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
     * Offline-safe single-document read:
     * - If offline, reads directly from `Source.CACHE` and returns `null` if not cached yet.
     * - If online, tries `Source.DEFAULT` with a bounded [onlineTimeoutMs] (default 1500ms);
     *   if that fails due to offline/unavailable network or times out, falls back to `Source.CACHE`
     *   and returns `null` cleanly — NEVER throwing "Failed to get document because the client is offline".
     */
    suspend fun safeGetDocument(
        docRef: DocumentReference,
        onlineTimeoutMs: Long = OFFLINE_READ_TIMEOUT_MS
    ): DocumentSnapshot? {
        if (!isOnlineNow()) {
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
            if (isOfflineThrowable(e)) {
                runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
            } else {
                Log.w(TAG, "safeGetDocument fallback to cache for ${docRef.path}: ${e.message}")
                runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
            }
        }
    }

    /**
     * Offline-safe collection/query read:
     * - If offline, reads directly from `Source.CACHE` and returns `null` if unavailable.
     * - If online, tries `Source.DEFAULT` with a bounded [onlineTimeoutMs] (default 1500ms);
     *   on offline/timeout/network failure, falls back to `Source.CACHE`.
     */
    suspend fun safeGetQuery(
        query: Query,
        onlineTimeoutMs: Long = OFFLINE_READ_TIMEOUT_MS
    ): QuerySnapshot? {
        if (!isOnlineNow()) {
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
            if (isOfflineThrowable(e)) {
                runCatching { query.get(Source.CACHE).await() }.getOrNull()
            } else {
                Log.w(TAG, "safeGetQuery fallback to cache: ${e.message}")
                runCatching { query.get(Source.CACHE).await() }.getOrNull()
            }
        }
    }

    /**
     * Cache-first single-document read for instant offline-first UX:
     * 1) Reads local persistent cache immediately (sub-5ms).
     * 2) Only falls back to server (with a bounded timeout) if missing locally AND online.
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
            if (isOfflineThrowable(e)) {
                Log.d(TAG, "Firestore task queued locally due to offline/unavailable network: ${e.message}")
                null
            } else {
                throw e
            }
        }
    }
}

