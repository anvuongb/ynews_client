package com.ynews.client.data

import com.ynews.client.data.cache.CacheEntry
import com.ynews.client.data.cache.FileHnCacheStore
import com.ynews.client.data.model.CommentNode
import com.ynews.client.data.model.FeedType
import com.ynews.client.data.model.Story
import com.ynews.client.data.model.StoryThread
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileHnCacheStoreTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private fun sampleStory(id: Long) = Story(
        id = id,
        title = "Story $id",
        url = "https://example.com/$id",
        domain = "example.com",
        author = "alice",
        score = 42,
        timeSeconds = 1_700_000_000L,
        commentCount = 2,
        textHtml = null,
        kidIds = listOf(100L),
        type = "story",
    )

    @Test
    fun `persists feed ids, stories, and threads across store instances`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val rootDir = tempFolder.newFolder("hn_cache")
        val writer = FileHnCacheStore(rootDir, json, ioDispatcher = dispatcher)

        writer.putFeedIds(FeedType.TOP, CacheEntry(listOf(10L, 20L, 30L), fetchedAtMs = 123L))
        writer.putStory(10L, CacheEntry(sampleStory(10L), fetchedAtMs = 456L))
        val thread = StoryThread(
            story = sampleStory(10L),
            comments = listOf(
                CommentNode(
                    id = 100L,
                    author = "bob",
                    textHtml = "<p>Hello",
                    timeSeconds = 1_700_000_010L,
                    deleted = false,
                    dead = false,
                    children = emptyList(),
                ),
            ),
        )
        writer.putThread(10L, CacheEntry(thread, fetchedAtMs = 789L))

        val reader = FileHnCacheStore(rootDir, json, ioDispatcher = dispatcher)
        assertEquals(CacheEntry(listOf(10L, 20L, 30L), 123L), reader.getFeedIds(FeedType.TOP))
        assertEquals(CacheEntry(sampleStory(10L), 456L), reader.getStory(10L))
        assertEquals(CacheEntry(thread, 789L), reader.getThread(10L))
    }

    @Test
    fun `deletes corrupt cache files gracefully`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val rootDir = tempFolder.newFolder("hn_corrupt")
        val storiesDir = File(rootDir, "stories").apply { mkdirs() }
        val badFile = File(storiesDir, "99.json").apply { writeText("{not valid json") }

        val store = FileHnCacheStore(rootDir, json, ioDispatcher = dispatcher)
        assertNull(store.getStory(99L))
        assertFalse(badFile.exists())
    }

    @Test
    fun `prunes oldest entries beyond configured limits`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val rootDir = tempFolder.newFolder("hn_prune")
        val store = FileHnCacheStore(
            rootDir = rootDir,
            json = json,
            maxStories = 2,
            maxThreads = 1,
            ioDispatcher = dispatcher,
        )

        store.putStory(1L, CacheEntry(sampleStory(1L), 1L))
        File(rootDir, "stories/1.json").setLastModified(1_000L)
        store.putStory(2L, CacheEntry(sampleStory(2L), 2L))
        File(rootDir, "stories/2.json").setLastModified(2_000L)
        store.putStory(3L, CacheEntry(sampleStory(3L), 3L))
        File(rootDir, "stories/3.json").setLastModified(3_000L)

        val remainingStories = File(rootDir, "stories").listFiles { f -> f.extension == "json" }
            ?.map { it.name }?.toSet()
        assertEquals(setOf("2.json", "3.json"), remainingStories)

        val thread1 = StoryThread(sampleStory(1L), emptyList())
        val thread2 = StoryThread(sampleStory(2L), emptyList())
        store.putThread(1L, CacheEntry(thread1, 1L))
        File(rootDir, "threads/1.json").setLastModified(1_000L)
        store.putThread(2L, CacheEntry(thread2, 2L))
        File(rootDir, "threads/2.json").setLastModified(2_000L)

        val remainingThreads = File(rootDir, "threads").listFiles { f -> f.extension == "json" }
            ?.map { it.name }?.toSet()
        assertEquals(setOf("2.json"), remainingThreads)
    }
}
