package com.example.data.firestore

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings

/**
 * Configures Firestore's local disk persistence cache once on app startup (100 MB cap) so
 * returning users load students, attendance, timetable, and settings immediately while offline.
 */
object FirestoreCacheConfigurator {
    private const val TAG = "FirestoreCacheConfig"
    private const val CACHE_SIZE_BYTES = 100L * 1024L * 1024L // 100 MB
    @Volatile
    private var configured = false

    fun ensureConfigured(context: Context) {
        if (configured) return
        synchronized(this) {
            if (configured) return
            runCatching {
                val db = Firebase.firestore
                db.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(
                        persistentCacheSettings {
                            setSizeBytes(CACHE_SIZE_BYTES)
                        }
                    )
                }
                configured = true
                Log.d(TAG, "Firestore persistent offline cache configured (${CACHE_SIZE_BYTES / (1024 * 1024)} MB)")
            }.onFailure { err ->
                // Firestore may already have been initialized earlier in the process; mark configured to avoid retries
                configured = true
                Log.w(TAG, "Firestore cache already active or skipped: ${err.message}")
            }
        }
    }
}
