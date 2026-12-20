package com.ynews.client.data

import com.ynews.client.data.model.AlgoliaItemDto
import com.ynews.client.data.model.FeedType
import com.ynews.client.data.model.FirebaseItemDto
import com.ynews.client.data.remote.HnAlgoliaApi
import com.ynews.client.data.remote.HnFirebaseApi
import com.ynews.client.data.repository.HnRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class HnRepositoryTest {

    private class FakeFirebaseApi(
        var storyIdsByFeed: MutableMap<FeedType, List<Long>> = mutableMapOf(),
        val items: MutableMap<Long, FirebaseItemDto> = mutableMapOf(),
        var failFeedIds: Boolean = false,
        var failItems: Boolean = false,
    ) : HnFirebaseApi {
        var fetchStoryIdsCalls = 0
        var fetchItemCalls = 0

        override suspend fun fetchStoryIds(feed: FeedType): List<Long> {
            fetchStoryIdsCalls++
            if (failFeedIds) throw IOException("Offline")
            return storyIdsByFeed[feed].orEmpty()
        }

        override suspend fun fetchItem(id: Long): FirebaseItemDto? {
            fetchItemCalls++
            if (failItems) throw IOException("Offline")
            return items[id]
        }
    }

    private class FakeAlgoliaApi(
        var handler: suspend (Long) -> AlgoliaItemDto? = { null },
    ) : HnAlgoliaApi {
        var calls = 0

        override suspend fun fetchItemTree(id: Long): AlgoliaItemDto? {
            calls++
            return handler(id)
        }
    }

    @Test
    fun `fetchFeedPage preserves id order, paginates, and filters dead items`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val firebase = FakeFirebaseApi(
            storyIdsByFeed = mutableMapOf(
                FeedType.TOP to listOf(30L, 10L, 20L, 40L),
            ),
            items = mutableMapOf(
                30L to FirebaseItemDto(id = 30L, title = "Thirty", by = "a", score = 10),
                10L to FirebaseItemDto(id = 10L, title = "Ten", by = "b", dead = true),
                20L to FirebaseItemDto(id = 20L, title = "Twenty", by = "c", score = 20),
                40L to FirebaseItemDto(id = 40L, title = "Forty", by = "d", score = 40),
            ),
        )
        val repository = HnRepository(firebase, FakeAlgoliaApi(), ioDispatcher = dispatcher)

        val page0 = repository.fetchFeedPage(FeedType.TOP, page = 0, pageSize = 2)
        assertEquals(listOf(30L), page0.stories.map { it.id })
        assertTrue(page0.hasMore)

        val page1 = repository.fetchFeedPage(FeedType.TOP, page = 1, pageSize = 2)
        assertEquals(listOf(20L, 40L), page1.stories.map { it.id })
        assertFalse(page1.hasMore)
        assertEquals(1, firebase.fetchStoryIdsCalls)
    }

    @Test
    fun `feed and story caches serve within TTL and refresh after expiration`() = runTest {
        var nowMs = 1_000_000L
        val dispatcher = StandardTestDispatcher(testScheduler)
        val firebase = FakeFirebaseApi(
            storyIdsByFeed = mutableMapOf(FeedType.TOP to listOf(1L)),
            items = mutableMapOf(
                1L to FirebaseItemDto(id = 1L, title = "Title v1", by = "alice", score = 1),
            ),
        )
        val repository = HnRepository(
            firebaseApi = firebase,
            algoliaApi = FakeAlgoliaApi(),
            ioDispatcher = dispatcher,
            clockMs = { nowMs },
        )

        repository.fetchFeedPage(FeedType.TOP, page = 0, pageSize = 10)
        assertEquals(1, firebase.fetchStoryIdsCalls)
        assertEquals(1, firebase.fetchItemCalls)

        // Within FEED_TTL_MS (3m) and STORY_TTL_MS (15m): 0 extra calls.
        nowMs += 60_000L
        repository.fetchFeedPage(FeedType.TOP, page = 0, pageSize = 10)
        assertEquals(1, firebase.fetchStoryIdsCalls)
        assertEquals(1, firebase.fetchItemCalls)

        // After FEED_TTL_MS (3m) but still within STORY_TTL_MS (15m): feed IDs refresh, story stays cached.
        nowMs += HnRepository.FEED_TTL_MS
        firebase.items[1L] = FirebaseItemDto(id = 1L, title = "Title v2", by = "alice", score = 5)
        val afterFeedTtl = repository.fetchFeedPage(FeedType.TOP, page = 0, pageSize = 10)
        assertEquals(2, firebase.fetchStoryIdsCalls)
        assertEquals(1, firebase.fetchItemCalls)
        assertEquals("Title v1", afterFeedTtl.stories.single().title)

        // After STORY_TTL_MS (15m): story refreshes too.
        nowMs += HnRepository.STORY_TTL_MS
        val afterStoryTtl = repository.fetchFeedPage(FeedType.TOP, page = 0, pageSize = 10)
        assertEquals(3, firebase.fetchStoryIdsCalls)
        assertEquals(2, firebase.fetchItemCalls)
        assertEquals("Title v2", afterStoryTtl.stories.single().title)
    }

    @Test
    fun `forceRefresh respects cooldown and story min age`() = runTest {
        var nowMs = 1_000_000L
        val dispatcher = StandardTestDispatcher(testScheduler)
        val firebase = FakeFirebaseApi(
            storyIdsByFeed = mutableMapOf(FeedType.TOP to listOf(1L)),
            items = mutableMapOf(
                1L to FirebaseItemDto(id = 1L, title = "Old Title", by = "alice", score = 1),
            ),
        )
        val repository = HnRepository(
            firebaseApi = firebase,
            algoliaApi = FakeAlgoliaApi(),
            ioDispatcher = dispatcher,
            clockMs = { nowMs },
        )

        val first = repository.fetchFeedPage(FeedType.TOP, page = 0, pageSize = 10)
        assertEquals("Old Title", first.stories.single().title)

        // Rapid pull-to-refresh within 15s cooldown is ignored.
        nowMs += 5_000L
        firebase.items[1L] = FirebaseItemDto(id = 1L, title = "Updated Title", by = "alice", score = 50)
        val tooSoon = repository.fetchFeedPage(FeedType.TOP, page = 0, pageSize = 10, forceRefresh = true)
        assertEquals(1, firebase.fetchStoryIdsCalls)
        assertEquals(1, firebase.fetchItemCalls)
        assertEquals("Old Title", tooSoon.stories.single().title)

        // After 20s: feed IDs refresh, but story cached < 60s ago is still skipped.
        nowMs += 15_000L
        repository.fetchFeedPage(FeedType.TOP, page = 0, pageSize = 10, forceRefresh = true)
        assertEquals(2, firebase.fetchStoryIdsCalls)
        assertEquals(1, firebase.fetchItemCalls)

        // After 60s: forceRefresh fetches the updated story.
        nowMs += HnRepository.STORY_REFRESH_MIN_AGE_MS
        val refreshed = repository.fetchFeedPage(FeedType.TOP, page = 0, pageSize = 10, forceRefresh = true)
        assertEquals(3, firebase.fetchStoryIdsCalls)
        assertEquals(2, firebase.fetchItemCalls)
        assertEquals("Updated Title", refreshed.stories.single().title)
    }

    @Test
    fun `fetchStoryThread uses Algolia primary and caches thread within TTL and cooldown`() = runTest {
        var nowMs = 1_000_000L
        val dispatcher = StandardTestDispatcher(testScheduler)
        val firebase = FakeFirebaseApi()
        val algolia = FakeAlgoliaApi { id ->
            AlgoliaItemDto(
                id = id,
                type = "story",
                author = "pg",
                title = "Algolia Story",
                url = "https://www.example.com",
                points = 99,
                children = listOf(
                    AlgoliaItemDto(
                        id = 200L,
                        type = "comment",
                        author = "alice",
                        text = "<p>Great post",
                        children = listOf(
                            AlgoliaItemDto(
                                id = 201L,
                                type = "comment",
                                author = "bob",
                                text = "<p>Agreed",
                            ),
                        ),
                    ),
                ),
            )
        }
        val repository = HnRepository(
            firebaseApi = firebase,
            algoliaApi = algolia,
            ioDispatcher = dispatcher,
            clockMs = { nowMs },
        )

        val thread = repository.fetchStoryThread(100L)
        assertEquals(1, algolia.calls)
        assertEquals(0, firebase.fetchItemCalls)
        assertEquals("Algolia Story", thread.story.title)
        assertEquals("example.com", thread.story.domain)
        assertEquals(1, thread.comments.size)
        assertEquals(201L, thread.comments.single().children.single().id)

        // Re-opening within THREAD_TTL_MS uses cache (0 calls).
        nowMs += 60_000L
        repository.fetchStoryThread(100L)
        assertEquals(1, algolia.calls)

        // Rapid forceRefresh within REFRESH_COOLDOWN_MS from original fetch is still cached.
        nowMs = 1_005_000L
        repository.fetchStoryThread(100L, forceRefresh = true)
        assertEquals(1, algolia.calls)

        // After cooldown, forceRefresh hits Algolia again.
        nowMs = 1_020_000L
        repository.fetchStoryThread(100L, forceRefresh = true)
        assertEquals(2, algolia.calls)
    }

    @Test
    fun `fetchStoryThread deduplicates concurrent requests with single-flight`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val algolia = FakeAlgoliaApi { id ->
            delay(50)
            AlgoliaItemDto(
                id = id,
                type = "story",
                author = "pg",
                title = "Concurrent Story",
                children = listOf(
                    AlgoliaItemDto(id = 20L, type = "comment", author = "alice", text = "hi"),
                ),
            )
        }
        val repository = HnRepository(FakeFirebaseApi(), algolia, ioDispatcher = dispatcher)

        val results = listOf(
            async { repository.fetchStoryThread(999L) },
            async { repository.fetchStoryThread(999L) },
            async { repository.fetchStoryThread(999L) },
        ).awaitAll()

        assertEquals(1, algolia.calls)
        assertTrue(results.all { it.story.title == "Concurrent Story" })
    }

    @Test
    fun `stale cached feed and thread are returned when offline after TTL expires`() = runTest {
        var nowMs = 1_000_000L
        val dispatcher = StandardTestDispatcher(testScheduler)
        val firebase = FakeFirebaseApi(
            storyIdsByFeed = mutableMapOf(FeedType.TOP to listOf(1L)),
            items = mutableMapOf(
                1L to FirebaseItemDto(id = 1L, title = "Cached Story", by = "op", score = 10),
            ),
        )
        var algoliaOffline = false
        val algolia = FakeAlgoliaApi { id ->
            if (algoliaOffline) throw IOException("No network")
            AlgoliaItemDto(
                id = id,
                type = "story",
                author = "op",
                title = "Cached Story",
                children = listOf(
                    AlgoliaItemDto(id = 2L, type = "comment", author = "alice", text = "Cached reply"),
                ),
            )
        }
        val repository = HnRepository(
            firebaseApi = firebase,
            algoliaApi = algolia,
            ioDispatcher = dispatcher,
            clockMs = { nowMs },
        )

        repository.fetchFeedPage(FeedType.TOP, page = 0, pageSize = 10)
        repository.fetchStoryThread(1L)

        // Expire caches and go offline.
        nowMs += HnRepository.STORY_TTL_MS + 1_000L
        firebase.failFeedIds = true
        firebase.failItems = true
        algoliaOffline = true

        val staleFeed = repository.fetchFeedPage(FeedType.TOP, page = 0, pageSize = 10)
        assertEquals("Cached Story", staleFeed.stories.single().title)

        val staleThread = repository.fetchStoryThread(1L)
        assertEquals("Cached reply", staleThread.comments.single().textHtml)
    }

    @Test
    fun `fetchStoryThread falls back to Firebase when Algolia fails`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val firebase = FakeFirebaseApi(
            items = mutableMapOf(
                500L to FirebaseItemDto(
                    id = 500L,
                    type = "story",
                    title = "Firebase Story",
                    by = "op",
                    kids = listOf(501L),
                    descendants = 2,
                ),
                501L to FirebaseItemDto(
                    id = 501L,
                    type = "comment",
                    by = "alice",
                    text = "Parent comment",
                    kids = listOf(502L),
                ),
                502L to FirebaseItemDto(
                    id = 502L,
                    type = "comment",
                    by = "bob",
                    text = "Child comment",
                ),
            ),
        )
        val algolia = FakeAlgoliaApi { throw IOException("Algolia down") }
        val repository = HnRepository(firebase, algolia, ioDispatcher = dispatcher)

        val thread = repository.fetchStoryThread(500L)
        assertEquals(1, algolia.calls)
        assertEquals("Firebase Story", thread.story.title)
        assertEquals(1, thread.comments.size)
        assertEquals(501L, thread.comments.single().id)
        assertEquals(502L, thread.comments.single().children.single().id)
    }

    @Test
    fun `fetchStoryThread falls back to Firebase when Algolia returns unindexed empty comments`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val firebase = FakeFirebaseApi(
            storyIdsByFeed = mutableMapOf(FeedType.NEW to listOf(700L)),
            items = mutableMapOf(
                700L to FirebaseItemDto(
                    id = 700L,
                    type = "story",
                    title = "Brand New Story",
                    by = "newbie",
                    kids = listOf(701L),
                    descendants = 1,
                ),
                701L to FirebaseItemDto(
                    id = 701L,
                    type = "comment",
                    by = "first",
                    text = "First comment",
                ),
            ),
        )
        val algolia = FakeAlgoliaApi { id ->
            AlgoliaItemDto(
                id = id,
                type = "story",
                author = "newbie",
                title = "Brand New Story",
                children = emptyList(),
            )
        }
        val repository = HnRepository(firebase, algolia, ioDispatcher = dispatcher)

        // Prime cache so repository knows story has comments/kids.
        repository.fetchFeedPage(FeedType.NEW, page = 0)
        val thread = repository.fetchStoryThread(700L)
        assertEquals(1, thread.comments.size)
        assertEquals(701L, thread.comments.single().id)
    }
}
