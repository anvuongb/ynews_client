package com.ynews.client.data.repository

import com.ynews.client.data.cache.CacheEntry
import com.ynews.client.data.cache.HnCacheStore
import com.ynews.client.data.cache.NoOpHnCacheStore
import com.ynews.client.data.model.CommentNode
import com.ynews.client.data.model.FeedType
import com.ynews.client.data.model.Story
import com.ynews.client.data.model.StoryThread
import com.ynews.client.data.model.toCommentNode
import com.ynews.client.data.model.toStory
import com.ynews.client.data.remote.HnAlgoliaApi
import com.ynews.client.data.remote.HnFirebaseApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

data class FeedPageResult(
    val stories: List<Story>,
    val hasMore: Boolean,
    val totalIds: Int,
)

class HnRepository(
    private val firebaseApi: HnFirebaseApi,
    private val algoliaApi: HnAlgoliaApi,
    private val cacheStore: HnCacheStore = NoOpHnCacheStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockMs: () -> Long = System::currentTimeMillis,
) {
    private val cacheMutex = Mutex()
    private val feedIdCache = mutableMapOf<FeedType, CacheEntry<List<Long>>>()
    private val storyCache = mutableMapOf<Long, CacheEntry<Story>>()
    private val threadCache = mutableMapOf<Long, CacheEntry<StoryThread>>()

    private val inFlightMutex = Mutex()
    private val inFlightFeedIds = mutableMapOf<FeedType, CompletableDeferred<List<Long>>>()
    private val inFlightStories = mutableMapOf<Long, CompletableDeferred<Story?>>()
    private val inFlightThreads = mutableMapOf<Long, CompletableDeferred<StoryThread>>()

    suspend fun fetchFeedPage(
        feed: FeedType,
        page: Int,
        pageSize: Int = DEFAULT_PAGE_SIZE,
        forceRefresh: Boolean = false,
    ): FeedPageResult = withContext(ioDispatcher) {
        val ids = resolveFeedIds(
            feed = feed,
            forceRefresh = forceRefresh && page == 0,
        )

        val startIndex = page * pageSize
        if (startIndex >= ids.size) {
            return@withContext FeedPageResult(
                stories = emptyList(),
                hasMore = false,
                totalIds = ids.size,
            )
        }

        val endIndex = minOf(startIndex + pageSize, ids.size)
        val slice = ids.subList(startIndex, endIndex)
        val semaphore = Semaphore(MAX_CONCURRENT_REQUESTS)

        val storiesByOrder = coroutineScope {
            slice.map { id ->
                async {
                    resolveStory(
                        id = id,
                        forceRefresh = forceRefresh,
                        semaphore = semaphore,
                    )
                }
            }.awaitAll()
        }

        FeedPageResult(
            stories = storiesByOrder.filterNotNull(),
            hasMore = endIndex < ids.size,
            totalIds = ids.size,
        )
    }

    suspend fun getCachedStory(storyId: Long): Story? = withContext(ioDispatcher) {
        loadStoryEntry(storyId)?.value
    }

    suspend fun fetchStoryThread(
        storyId: Long,
        forceRefresh: Boolean = false,
    ): StoryThread = withContext(ioDispatcher) {
        val now = clockMs()
        val cachedEntry = loadThreadEntry(storyId)
        if (cachedEntry != null) {
            val age = (now - cachedEntry.fetchedAtMs).coerceAtLeast(0L)
            val isFresh = if (forceRefresh) age < REFRESH_COOLDOWN_MS else age < THREAD_TTL_MS
            if (isFresh) {
                return@withContext cachedEntry.value
            }
        }

        return@withContext singleFlight(inFlightThreads, storyId) {
            try {
                val thread = fetchThreadFromNetwork(
                    storyId = storyId,
                    cachedStory = if (forceRefresh) null else loadStoryEntry(storyId)?.value,
                )
                val fetchedAt = clockMs()
                val storyEntry = CacheEntry(value = thread.story, fetchedAtMs = fetchedAt)
                val threadEntry = CacheEntry(value = thread, fetchedAtMs = fetchedAt)
                cacheMutex.withLock {
                    storyCache[storyId] = storyEntry
                    threadCache[storyId] = threadEntry
                }
                cacheStore.putStory(storyId, storyEntry)
                cacheStore.putThread(storyId, threadEntry)
                thread
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                cachedEntry?.value ?: throw t
            }
        }
    }

    private suspend fun resolveFeedIds(
        feed: FeedType,
        forceRefresh: Boolean,
    ): List<Long> {
        val now = clockMs()
        val cachedEntry = loadFeedIdsEntry(feed)
        if (cachedEntry != null) {
            val age = (now - cachedEntry.fetchedAtMs).coerceAtLeast(0L)
            val isFresh = if (forceRefresh) age < REFRESH_COOLDOWN_MS else age < FEED_TTL_MS
            if (isFresh) {
                return cachedEntry.value
            }
        }

        return singleFlight(inFlightFeedIds, feed) {
            try {
                val freshIds = firebaseApi.fetchStoryIds(feed)
                val entry = CacheEntry(value = freshIds, fetchedAtMs = clockMs())
                cacheMutex.withLock { feedIdCache[feed] = entry }
                cacheStore.putFeedIds(feed, entry)
                freshIds
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                cachedEntry?.value ?: throw t
            }
        }
    }

    private suspend fun resolveStory(
        id: Long,
        forceRefresh: Boolean,
        semaphore: Semaphore,
    ): Story? {
        val now = clockMs()
        val cachedEntry = loadStoryEntry(id)
        if (cachedEntry != null) {
            val age = (now - cachedEntry.fetchedAtMs).coerceAtLeast(0L)
            val isFresh = if (forceRefresh) {
                age < STORY_REFRESH_MIN_AGE_MS
            } else {
                age < STORY_TTL_MS
            }
            if (isFresh) {
                return cachedEntry.value
            }
        }

        return singleFlight(inFlightStories, id) {
            semaphore.withPermit {
                val dto = runCatchingExceptCancellation {
                    firebaseApi.fetchItem(id)
                }.getOrNull()
                val story = dto?.toStory()
                if (story != null) {
                    val entry = CacheEntry(value = story, fetchedAtMs = clockMs())
                    cacheMutex.withLock { storyCache[id] = entry }
                    cacheStore.putStory(id, entry)
                    story
                } else {
                    cachedEntry?.value
                }
            }
        }
    }

    private suspend fun fetchThreadFromNetwork(
        storyId: Long,
        cachedStory: Story?,
    ): StoryThread {
        // Primary path: single-request Algolia HN API for fast comment tree loading.
        val algoliaResult = runCatchingExceptCancellation {
            algoliaApi.fetchItemTree(storyId)
        }.getOrNull()

        if (algoliaResult != null) {
            val algoliaComments = algoliaResult.children
                .filter { it.type.isEmpty() || it.type == "comment" }
                .map { it.toCommentNode() }

            val algoliaLooksComplete = algoliaComments.isNotEmpty() ||
                (cachedStory != null && cachedStory.commentCount == 0 && cachedStory.kidIds.isEmpty())

            if (algoliaLooksComplete) {
                val mergedStory = algoliaResult.toStory(fallback = cachedStory)
                return StoryThread(
                    story = mergedStory,
                    comments = algoliaComments,
                )
            }
        }

        // Fallback path: official HN Firebase API (covers Algolia outage or brand-new unindexed stories).
        val storyDto = firebaseApi.fetchItem(storyId)
            ?: throw IOException("Story $storyId could not be loaded.")
        val story = storyDto.toStory()
            ?: cachedStory
            ?: throw IOException("Story $storyId is unavailable.")

        if (story.kidIds.isEmpty()) {
            val fallbackComments = algoliaResult?.children
                ?.filter { it.type.isEmpty() || it.type == "comment" }
                ?.map { it.toCommentNode() }
                .orEmpty()
            return StoryThread(
                story = story,
                comments = fallbackComments,
            )
        }

        val semaphore = Semaphore(MAX_CONCURRENT_REQUESTS)
        val remainingBudget = AtomicInteger(MAX_FIREBASE_FALLBACK_COMMENTS)
        val comments = fetchFirebaseComments(
            ids = story.kidIds,
            depth = 0,
            semaphore = semaphore,
            remainingBudget = remainingBudget,
        )

        return StoryThread(
            story = story,
            comments = comments,
        )
    }

    private suspend fun loadFeedIdsEntry(feed: FeedType): CacheEntry<List<Long>>? {
        cacheMutex.withLock { feedIdCache[feed] }?.let { return it }
        val fromDisk = cacheStore.getFeedIds(feed) ?: return null
        cacheMutex.withLock {
            feedIdCache[feed] = fromDisk
        }
        return fromDisk
    }

    private suspend fun loadStoryEntry(id: Long): CacheEntry<Story>? {
        cacheMutex.withLock { storyCache[id] }?.let { return it }
        val fromDisk = cacheStore.getStory(id) ?: return null
        cacheMutex.withLock {
            storyCache[id] = fromDisk
        }
        return fromDisk
    }

    private suspend fun loadThreadEntry(storyId: Long): CacheEntry<StoryThread>? {
        cacheMutex.withLock { threadCache[storyId] }?.let { return it }
        val fromDisk = cacheStore.getThread(storyId) ?: return null
        cacheMutex.withLock {
            threadCache[storyId] = fromDisk
        }
        return fromDisk
    }

    private suspend fun <K, V> singleFlight(
        inFlightMap: MutableMap<K, CompletableDeferred<V>>,
        key: K,
        block: suspend () -> V,
    ): V {
        val existing: CompletableDeferred<V>?
        val created: CompletableDeferred<V>?
        inFlightMutex.withLock {
            val current = inFlightMap[key]
            if (current != null) {
                existing = current
                created = null
            } else {
                val deferred = CompletableDeferred<V>()
                inFlightMap[key] = deferred
                existing = null
                created = deferred
            }
        }

        if (existing != null) {
            return existing.await()
        }

        val deferred = created!!
        try {
            val value = block()
            deferred.complete(value)
            return value
        } catch (t: Throwable) {
            deferred.completeExceptionally(t)
            throw t
        } finally {
            inFlightMutex.withLock {
                if (inFlightMap[key] === deferred) {
                    inFlightMap.remove(key)
                }
            }
        }
    }

    private suspend fun fetchFirebaseComments(
        ids: List<Long>,
        depth: Int,
        semaphore: Semaphore,
        remainingBudget: AtomicInteger,
    ): List<CommentNode> {
        if (ids.isEmpty() || depth > MAX_FIREBASE_FALLBACK_DEPTH || remainingBudget.get() <= 0) {
            return emptyList()
        }

        return coroutineScope {
            ids.map { id ->
                async {
                    if (remainingBudget.decrementAndGet() < 0) {
                        return@async null
                    }
                    val dto = semaphore.withPermit {
                        runCatchingExceptCancellation {
                            firebaseApi.fetchItem(id)
                        }.getOrNull()
                    } ?: return@async null

                    val children = if (dto.kids.isNotEmpty() && depth < MAX_FIREBASE_FALLBACK_DEPTH) {
                        fetchFirebaseComments(
                            ids = dto.kids,
                            depth = depth + 1,
                            semaphore = semaphore,
                            remainingBudget = remainingBudget,
                        )
                    } else {
                        emptyList()
                    }

                    CommentNode(
                        id = dto.id,
                        author = dto.by?.trim()?.ifEmpty { null },
                        textHtml = dto.text?.ifBlank { null },
                        timeSeconds = dto.time,
                        deleted = dto.deleted,
                        dead = dto.dead,
                        children = children,
                    )
                }
            }.awaitAll().filterNotNull()
        }
    }

    private inline fun <T> runCatchingExceptCancellation(block: () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 20
        const val FEED_TTL_MS = 3L * 60L * 1_000L
        const val STORY_TTL_MS = 15L * 60L * 1_000L
        const val STORY_REFRESH_MIN_AGE_MS = 60L * 1_000L
        const val THREAD_TTL_MS = 5L * 60L * 1_000L
        const val REFRESH_COOLDOWN_MS = 15L * 1_000L
        private const val MAX_CONCURRENT_REQUESTS = 6
        private const val MAX_FIREBASE_FALLBACK_DEPTH = 12
        private const val MAX_FIREBASE_FALLBACK_COMMENTS = 250
    }
}
