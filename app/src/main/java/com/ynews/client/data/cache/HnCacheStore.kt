package com.ynews.client.data.cache

import com.ynews.client.data.model.FeedType
import com.ynews.client.data.model.Story
import com.ynews.client.data.model.StoryThread
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class CacheEntry<T>(
    val value: T,
    val fetchedAtMs: Long,
)

interface HnCacheStore {
    suspend fun getFeedIds(feed: FeedType): CacheEntry<List<Long>>?
    suspend fun putFeedIds(feed: FeedType, entry: CacheEntry<List<Long>>)

    suspend fun getStory(id: Long): CacheEntry<Story>?
    suspend fun putStory(id: Long, entry: CacheEntry<Story>)

    suspend fun getThread(storyId: Long): CacheEntry<StoryThread>?
    suspend fun putThread(storyId: Long, entry: CacheEntry<StoryThread>)
}

object NoOpHnCacheStore : HnCacheStore {
    override suspend fun getFeedIds(feed: FeedType): CacheEntry<List<Long>>? = null
    override suspend fun putFeedIds(feed: FeedType, entry: CacheEntry<List<Long>>) = Unit
    override suspend fun getStory(id: Long): CacheEntry<Story>? = null
    override suspend fun putStory(id: Long, entry: CacheEntry<Story>) = Unit
    override suspend fun getThread(storyId: Long): CacheEntry<StoryThread>? = null
    override suspend fun putThread(storyId: Long, entry: CacheEntry<StoryThread>) = Unit
}

class FileHnCacheStore(
    private val rootDir: File,
    private val json: Json,
    private val maxStories: Int = DEFAULT_MAX_STORIES,
    private val maxThreads: Int = DEFAULT_MAX_THREADS,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : HnCacheStore {

    private val feedsDir = File(rootDir, "feeds")
    private val storiesDir = File(rootDir, "stories")
    private val threadsDir = File(rootDir, "threads")

    private val feedIdsEntrySerializer = CacheEntry.serializer(ListSerializer(Long.serializer()))
    private val storyEntrySerializer = CacheEntry.serializer(Story.serializer())
    private val threadEntrySerializer = CacheEntry.serializer(StoryThread.serializer())

    override suspend fun getFeedIds(feed: FeedType): CacheEntry<List<Long>>? =
        readEntry(File(feedsDir, "${feed.name}.json"), feedIdsEntrySerializer)

    override suspend fun putFeedIds(feed: FeedType, entry: CacheEntry<List<Long>>) {
        writeEntry(File(feedsDir, "${feed.name}.json"), feedIdsEntrySerializer, entry)
    }

    override suspend fun getStory(id: Long): CacheEntry<Story>? =
        readEntry(File(storiesDir, "$id.json"), storyEntrySerializer)

    override suspend fun putStory(id: Long, entry: CacheEntry<Story>) {
        writeEntry(File(storiesDir, "$id.json"), storyEntrySerializer, entry)
        pruneIfNeeded(storiesDir, maxStories)
    }

    override suspend fun getThread(storyId: Long): CacheEntry<StoryThread>? =
        readEntry(File(threadsDir, "$storyId.json"), threadEntrySerializer)

    override suspend fun putThread(storyId: Long, entry: CacheEntry<StoryThread>) {
        writeEntry(File(threadsDir, "$storyId.json"), threadEntrySerializer, entry)
        pruneIfNeeded(threadsDir, maxThreads)
    }

    private suspend fun <T> readEntry(
        file: File,
        serializer: KSerializer<CacheEntry<T>>,
    ): CacheEntry<T>? = withContext(ioDispatcher) {
        if (!file.exists()) return@withContext null
        try {
            val content = file.readText()
            if (content.isBlank()) {
                file.delete()
                return@withContext null
            }
            json.decodeFromString(serializer, content)
        } catch (_: Throwable) {
            runCatching { file.delete() }
            null
        }
    }

    private suspend fun <T> writeEntry(
        target: File,
        serializer: KSerializer<CacheEntry<T>>,
        entry: CacheEntry<T>,
    ) = withContext(ioDispatcher) {
        runCatching {
            val parent = target.parentFile
            if (parent != null && !parent.exists()) {
                parent.mkdirs()
            }
            val encoded = json.encodeToString(serializer, entry)
            val tmpFile = File(parent, "${target.name}.tmp")
            tmpFile.writeText(encoded)
            if (!tmpFile.renameTo(target)) {
                tmpFile.copyTo(target, overwrite = true)
                tmpFile.delete()
            }
        }
    }

    private suspend fun pruneIfNeeded(dir: File, maxEntries: Int) = withContext(ioDispatcher) {
        if (maxEntries <= 0) return@withContext
        val files = dir.listFiles { f -> f.isFile && f.extension == "json" } ?: return@withContext
        if (files.size <= maxEntries) return@withContext
        val excess = files.size - maxEntries
        files
            .sortedBy { it.lastModified() }
            .take(excess)
            .forEach { file -> runCatching { file.delete() } }
    }

    companion object {
        const val DEFAULT_MAX_STORIES = 400
        const val DEFAULT_MAX_THREADS = 60
    }
}
