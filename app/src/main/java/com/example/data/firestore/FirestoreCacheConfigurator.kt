package com.example.data.firestore

import android.content.Context
import android.util.Log
import com.example.R
import com.example.util.NetworkConnectivityMonitor
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

/**
 * Configures Firestore's local persistent disk cache (UNLIMITED size) once on app startup so ALL
 * modules (Attendance, Term Examinations, Pratibha Parv, Timetable, Students, Staff, Rubrics,
 * Bus GPS, WhatsApp Groups, Notifications) work seamlessly offline and automatically sync in the
 * background as soon as internet connectivity is restored.
 */
object FirestoreCacheConfigurator {
    private const val TAG = "FirestoreCacheConfig"
    @Volatile
    private var configured = false
    @Volatile
    private var appContextRef: Context? = null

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
     * Cache-first single-document read for instant offline-first UX:
     * 1) Reads local persistent cache immediately (sub-5ms).
     * 2) Only falls back to server (with a bounded timeout) if missing locally AND the device is online.
     */
    suspend fun getCacheFirst(
        docRef: DocumentReference,
        onlineTimeoutMs: Long = 3000L
    ): DocumentSnapshot? {
        val cached = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
        if (cached != null) return cached
        val ctx = appContextRef
        if (ctx != null && !NetworkConnectivityMonitor.isOnlineNow(ctx)) {
            return null
        }
        return try {
            withTimeout(onlineTimeoutMs) {
                docRef.get().await()
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Awaits a Firestore write/batch task safely for offline-first UX:
     * - Firestore persists the write to its local disk cache immediately before returning [task].
     * - When the device is offline, returns immediately so the UI never hangs while offline;
     *   Firestore automatically syncs the queued write in the background on reconnect.
     * - When online, awaits server confirmation (surfacing real security/validation errors) with
     *   a bounded timeout so spotty rural connections still fall back smoothly to background sync.
     */
    suspend fun awaitOfflineSafe(task: Task<Void>, onlineTimeoutMs: Long = 3000L) {
        val ctx = appContextRef
        if (ctx != null && !NetworkConnectivityMonitor.isOnlineNow(ctx)) {
            return
        }
        try {
            withTimeout(onlineTimeoutMs) {
                task.await()
            }
        } catch (_: TimeoutCancellationException) {
            Log.d(TAG, "Firestore write queued locally for background sync after ${onlineTimeoutMs}ms.")
        }
    }
}
