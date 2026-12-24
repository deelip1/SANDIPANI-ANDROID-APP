package com.example.data.firestore

import android.util.Log
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap

/**
 * Central in-memory + disk-cache-first Firestore query store that eliminates redundant network reads
 * caused by continuous `.snapshots()` watch streams, tab switching, or multi-observer duplication.
 *
 * Behavior:
 * 1. First read serves Firestore's persistent disk cache (`Source.CACHE`) immediately if present.
 * 2. Performs at most ONE single-flight server `get()` per [cacheKey] within the configured session TTL
 *    (default 15 minutes). Concurrent callers share the same result with zero duplicate reads.
 * 3. On `RESOURCE_EXHAUSTED` (daily quota exhausted), immediately halts retry loops via
 *    [FirestoreCacheConfigurator.markQuotaExceeded], emits the cached value, and surfaces the friendly
 *    Hindi quota message once.
 * 4. Writes call [invalidateCollection] (or [invalidateKey]) so local UI reflects changes instantly,
 *    and users can manually trigger a fresh cloud sync anytime via [refreshAll].
 * 5. [clearMemoryCache] wipes all cached entries on sign-out for multi-user/shared-device privacy.
 */
typealias FirestorePageResult<T> = FirestoreCachedQueryStore.FirestorePageResult<T>

object FirestoreCachedQueryStore {

    private const val TAG = "FirestoreCachedStore"
    const val KEY_ALL = "__ALL__"
    const val DEFAULT_SESSION_TTL_MS = 15 * 60 * 1000L
    const val SHORT_SESSION_TTL_MS = 5 * 60 * 1000L
    private const val NETWORK_GET_TIMEOUT_MS = 8_000L

    internal data class CacheEntry(
        val data: Any?,
        val fetchedAtMs: Long,
        val collectionGroup: String,
        val invalidated: Boolean = false
    )

    private val entries = ConcurrentHashMap<String, CacheEntry>()
    private val mutexes = ConcurrentHashMap<String, Mutex>()
    private val refreshSignals = MutableSharedFlow<String>(extraBufferCapacity = 256)

    private val _lastSyncMillis = MutableStateFlow(0L)
    val lastSyncMillis: StateFlow<Long> = _lastSyncMillis.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    internal fun cachedCountForTests(): Int = entries.size

    private fun mutexFor(key: String): Mutex = mutexes.computeIfAbsent(key) { Mutex() }

    /**
     * Invalidates all cached queries tagged with [collectionGroup] (e.g., `"students"`,
     * `"pratibha_parv_exams"`) and notifies active collectors to reload cleanly.
     */
    fun invalidateCollection(collectionGroup: String) {
        val tag = collectionGroup.trim()
        if (tag.isBlank()) return
        entries.forEach { (k, v) ->
            if (v.collectionGroup == tag) {
                entries[k] = v.copy(invalidated = true)
            }
        }
        refreshSignals.tryEmit(tag)
    }

    /**
     * Invalidates a specific [cacheKey] and triggers its collector to refresh once.
     */
    fun invalidateKey(cacheKey: String) {
        val entry = entries[cacheKey]
        if (entry != null) {
            entries[cacheKey] = entry.copy(invalidated = true)
        }
        refreshSignals.tryEmit(cacheKey)
    }

    /**
     * Manual "Refresh / सिंक करें" trigger: resets quota cooldown so an explicit user retry works,
     * marks all in-memory entries stale, and emits [KEY_ALL] for active screens to sync cleanly.
     */
    fun refreshAll() {
        FirestoreCacheConfigurator.resetQuotaCooldown()
        entries.forEach { (k, v) ->
            entries[k] = v.copy(invalidated = true)
        }
        _isRefreshing.value = true
        refreshSignals.tryEmit(KEY_ALL)
    }

    fun finishManualRefreshIndicator() {
        _isRefreshing.value = false
    }

    /**
     * Clears ALL in-memory cached entries and sync state on user sign-out so zero records remain
     * accessible across accounts on shared devices.
     */
    fun clearMemoryCache() {
        entries.clear()
        mutexes.clear()
        _lastSyncMillis.value = 0L
        _isRefreshing.value = false
        FirestoreCacheConfigurator.resetQuotaCooldown()
    }

    /**
     * Observes a Firestore list query via session-cached one-time `get()` instead of a live watch stream.
     */
    fun <T> observeCachedList(
        cacheKey: String,
        collectionGroup: String,
        ttlMs: Long = DEFAULT_SESSION_TTL_MS,
        queryProvider: () -> Query,
        mapper: (QuerySnapshot) -> List<T>,
        onError: (Throwable) -> Unit = {}
    ): Flow<List<T>> = observeCachedQuery(
        cacheKey = cacheKey,
        collectionGroup = collectionGroup,
        ttlMs = ttlMs,
        queryProvider = queryProvider,
        mapper = mapper,
        emptyValue = emptyList(),
        onError = onError
    )

    /**
     * Observes any Firestore query result [R] (e.g., list + metadata or snapshot state wrapper)
     * via session-cached one-time `get()` + write invalidation.
     */
    fun <R> observeCachedQuery(
        cacheKey: String,
        collectionGroup: String,
        ttlMs: Long = DEFAULT_SESSION_TTL_MS,
        queryProvider: () -> Query,
        mapper: (QuerySnapshot) -> R,
        emptyValue: R,
        onError: (Throwable) -> Unit = {}
    ): Flow<R> = flow {
        val initial = fetchQueryWithCache(
            cacheKey = cacheKey,
            collectionGroup = collectionGroup,
            ttlMs = ttlMs,
            forceRefresh = false,
            queryProvider = queryProvider,
            mapper = mapper,
            emptyValue = emptyValue,
            onCachedPreview = { diskPreview -> emit(diskPreview) },
            onError = onError
        )
        emit(initial)

        refreshSignals.collect { target ->
            if (target == KEY_ALL || target == collectionGroup || target == cacheKey) {
                val refreshed = fetchQueryWithCache(
                    cacheKey = cacheKey,
                    collectionGroup = collectionGroup,
                    ttlMs = ttlMs,
                    forceRefresh = true,
                    queryProvider = queryProvider,
                    mapper = mapper,
                    emptyValue = emptyValue,
                    onCachedPreview = null,
                    onError = onError
                )
                emit(refreshed)
                if (target == KEY_ALL) {
                    _isRefreshing.value = false
                }
            }
        }
    }

    /**
     * Observes a single Firestore document via session-cached one-time `get()` + write invalidation.
     */
    fun <T> observeCachedDocument(
        cacheKey: String,
        collectionGroup: String,
        ttlMs: Long = DEFAULT_SESSION_TTL_MS,
        docRefProvider: () -> DocumentReference,
        mapper: (DocumentSnapshot?) -> T,
        onError: (Throwable) -> Unit = {}
    ): Flow<T> = flow {
        val initial = fetchDocWithCache(
            cacheKey = cacheKey,
            collectionGroup = collectionGroup,
            ttlMs = ttlMs,
            forceRefresh = false,
            docRefProvider = docRefProvider,
            mapper = mapper,
            onError = onError
        )
        emit(initial)

        refreshSignals.collect { target ->
            if (target == KEY_ALL || target == collectionGroup || target == cacheKey) {
                val refreshed = fetchDocWithCache(
                    cacheKey = cacheKey,
                    collectionGroup = collectionGroup,
                    ttlMs = ttlMs,
                    forceRefresh = true,
                    docRefProvider = docRefProvider,
                    mapper = mapper,
                    onError = onError
                )
                emit(refreshed)
                if (target == KEY_ALL) {
                    _isRefreshing.value = false
                }
            }
        }
    }

    internal suspend fun <T> fetchListWithCache(
        cacheKey: String,
        collectionGroup: String,
        ttlMs: Long,
        forceRefresh: Boolean,
        queryProvider: () -> Query,
        mapper: (QuerySnapshot) -> List<T>,
        onCachedPreview: (suspend (List<T>) -> Unit)? = null,
        onError: (Throwable) -> Unit = {}
    ): List<T> = fetchQueryWithCache(
        cacheKey = cacheKey,
        collectionGroup = collectionGroup,
        ttlMs = ttlMs,
        forceRefresh = forceRefresh,
        queryProvider = queryProvider,
        mapper = mapper,
        emptyValue = emptyList(),
        onCachedPreview = onCachedPreview,
        onError = onError
    )

    @Suppress("UNCHECKED_CAST")
    internal suspend fun <R> fetchQueryWithCache(
        cacheKey: String,
        collectionGroup: String,
        ttlMs: Long,
        forceRefresh: Boolean,
        queryProvider: () -> Query,
        mapper: (QuerySnapshot) -> R,
        emptyValue: R,
        onCachedPreview: (suspend (R) -> Unit)? = null,
        onError: (Throwable) -> Unit = {}
    ): R {
        val now = System.currentTimeMillis()
        val cachedEntry = entries[cacheKey]
        if (!forceRefresh && cachedEntry != null && !cachedEntry.invalidated && (now - cachedEntry.fetchedAtMs) < ttlMs) {
            return cachedEntry.data as R
        }

        return mutexFor(cacheKey).withLock {
            val recheckNow = System.currentTimeMillis()
            val insideLockEntry = entries[cacheKey]
            if (!forceRefresh && insideLockEntry != null && !insideLockEntry.invalidated &&
                (recheckNow - insideLockEntry.fetchedAtMs) < ttlMs
            ) {
                return@withLock insideLockEntry.data as R
            }

            val query = queryProvider()
            val diskCachedResult: R? = runCatching {
                val cacheSnap = query.get(Source.CACHE).await()
                if (!cacheSnap.isEmpty) mapper(cacheSnap) else null
            }.getOrNull()

            if (diskCachedResult != null) {
                onCachedPreview?.invoke(diskCachedResult)
            }

            // If offline or quota-exhausted cooldown is active, NEVER hit server!
            if (!FirestoreCacheConfigurator.isOnlineNow() || FirestoreCacheConfigurator.isQuotaCooldownActive()) {
                val resolved = diskCachedResult ?: (insideLockEntry?.data as? R) ?: emptyValue
                entries[cacheKey] = CacheEntry(
                    data = resolved,
                    fetchedAtMs = recheckNow,
                    collectionGroup = collectionGroup,
                    invalidated = false
                )
                return@withLock resolved
            }

            return@withLock try {
                val serverSnap = withTimeout(NETWORK_GET_TIMEOUT_MS) {
                    query.get(Source.DEFAULT).await()
                }
                val mapped = mapper(serverSnap)
                val ts = System.currentTimeMillis()
                entries[cacheKey] = CacheEntry(
                    data = mapped,
                    fetchedAtMs = ts,
                    collectionGroup = collectionGroup,
                    invalidated = false
                )
                _lastSyncMillis.value = ts
                mapped
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                val fallback = diskCachedResult ?: (insideLockEntry?.data as? R) ?: emptyValue
                entries[cacheKey] = CacheEntry(fallback, recheckNow, collectionGroup, invalidated = false)
                fallback
            } catch (e: Exception) {
                if (FirestoreCacheConfigurator.isQuotaExceededThrowable(e)) {
                    FirestoreCacheConfigurator.markQuotaExceeded()
                } else {
                    Log.w(TAG, "Cached query [$cacheKey] fallback to local cache: ${e.message}")
                }
                onError(e)
                val fallback = diskCachedResult ?: (insideLockEntry?.data as? R) ?: emptyValue
                entries[cacheKey] = CacheEntry(fallback, recheckNow, collectionGroup, invalidated = false)
                fallback
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    internal suspend fun <T> fetchDocWithCache(
        cacheKey: String,
        collectionGroup: String,
        ttlMs: Long,
        forceRefresh: Boolean,
        docRefProvider: () -> DocumentReference,
        mapper: (DocumentSnapshot?) -> T,
        onError: (Throwable) -> Unit = {}
    ): T {
        val now = System.currentTimeMillis()
        val cachedEntry = entries[cacheKey]
        if (!forceRefresh && cachedEntry != null && !cachedEntry.invalidated && (now - cachedEntry.fetchedAtMs) < ttlMs) {
            return cachedEntry.data as T
        }

        return mutexFor(cacheKey).withLock {
            val recheckNow = System.currentTimeMillis()
            val insideLockEntry = entries[cacheKey]
            if (!forceRefresh && insideLockEntry != null && !insideLockEntry.invalidated &&
                (recheckNow - insideLockEntry.fetchedAtMs) < ttlMs
            ) {
                return@withLock insideLockEntry.data as T
            }

            val docRef = docRefProvider()
            val diskCachedSnap: DocumentSnapshot? = runCatching {
                docRef.get(Source.CACHE).await()
            }.getOrNull()

            if (!FirestoreCacheConfigurator.isOnlineNow() || FirestoreCacheConfigurator.isQuotaCooldownActive()) {
                val resolved = mapper(diskCachedSnap)
                entries[cacheKey] = CacheEntry(resolved, recheckNow, collectionGroup, invalidated = false)
                return@withLock resolved
            }

            return@withLock try {
                val snap = withTimeout(NETWORK_GET_TIMEOUT_MS) {
                    docRef.get(Source.DEFAULT).await()
                }
                val mapped = mapper(snap)
                val ts = System.currentTimeMillis()
                entries[cacheKey] = CacheEntry(mapped, ts, collectionGroup, invalidated = false)
                _lastSyncMillis.value = ts
                mapped
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                val fallback = mapper(diskCachedSnap)
                entries[cacheKey] = CacheEntry(fallback, recheckNow, collectionGroup, invalidated = false)
                fallback
            } catch (e: Exception) {
                if (FirestoreCacheConfigurator.isQuotaExceededThrowable(e)) {
                    FirestoreCacheConfigurator.markQuotaExceeded()
                } else {
                    Log.w(TAG, "Cached doc [$cacheKey] fallback to local cache: ${e.message}")
                }
                onError(e)
                val fallback = mapper(diskCachedSnap)
                entries[cacheKey] = CacheEntry(fallback, recheckNow, collectionGroup, invalidated = false)
                fallback
            }
        }
    }

    /**
     * Result container for cursor-based Firestore pagination (`startAfter(lastCursor)`).
     */
    data class FirestorePageResult<T>(
        val items: List<T> = emptyList(),
        val lastCursor: DocumentSnapshot? = null,
        val hasMore: Boolean = false
    )

    /**
     * Fetches a single bounded page of size [pageSize] using Firestore cursor pagination.
     * Requests `pageSize + 1` documents so [FirestorePageResult.hasMore] is determined
     * deterministically with zero extra queries. Offline-safe & quota-cooldown-aware.
     */
    suspend fun <T> fetchPaginatedPage(
        cacheKey: String,
        collectionGroup: String,
        pageSize: Int = 40,
        cursor: DocumentSnapshot? = null,
        ttlMs: Long = DEFAULT_SESSION_TTL_MS,
        queryProvider: () -> Query,
        docListMapper: (List<DocumentSnapshot>) -> List<T>,
        onError: (Throwable) -> Unit = {}
    ): FirestorePageResult<T> {
        val safePageSize = pageSize.coerceIn(1, 200)
        val fullKey = if (cursor == null) "page0_$cacheKey" else "page_${cursor.id}_$cacheKey"
        if (cursor == null) {
            val cached = entries[fullKey]
            @Suppress("UNCHECKED_CAST")
            if (cached != null && !cached.invalidated && (System.currentTimeMillis() - cached.fetchedAtMs) < ttlMs) {
                (cached.data as? FirestorePageResult<T>)?.let { return it }
            }
        }

        val pagedQuery = queryProvider().let { base ->
            if (cursor != null) base.startAfter(cursor) else base
        }.limit((safePageSize + 1).toLong())

        val snap: QuerySnapshot? = if (!FirestoreCacheConfigurator.isOnlineNow() || FirestoreCacheConfigurator.isQuotaCooldownActive()) {
            runCatching { pagedQuery.get(Source.CACHE).await() }.getOrNull()
        } else {
            try {
                withTimeout(NETWORK_GET_TIMEOUT_MS) {
                    pagedQuery.get(Source.DEFAULT).await()
                }
            } catch (ce: CancellationException) {
                if (ce !is TimeoutCancellationException) throw ce
                runCatching { pagedQuery.get(Source.CACHE).await() }.getOrNull()
            } catch (e: Exception) {
                if (FirestoreCacheConfigurator.isQuotaExceededThrowable(e)) {
                    FirestoreCacheConfigurator.markQuotaExceeded()
                } else {
                    Log.w(TAG, "Paginated fetch [$cacheKey] fallback to cache: ${e.message}")
                }
                onError(e)
                runCatching { pagedQuery.get(Source.CACHE).await() }.getOrNull()
            }
        }

        val docs = snap?.documents.orEmpty()
        val hasMore = docs.size > safePageSize
        val pageDocs = if (hasMore) docs.take(safePageSize) else docs
        val mapped = docListMapper(pageDocs)
        val result = FirestorePageResult(
            items = mapped,
            lastCursor = pageDocs.lastOrNull(),
            hasMore = hasMore
        )
        if (cursor == null && snap != null) {
            val ts = System.currentTimeMillis()
            entries[fullKey] = CacheEntry(result, ts, collectionGroup, invalidated = false)
            _lastSyncMillis.value = ts
        }
        return result
    }
}

