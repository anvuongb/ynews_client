package com.ynews.client.data.remote

import com.ynews.client.data.model.FeedType
import com.ynews.client.data.model.FirebaseItemDto
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

interface HnFirebaseApi {
    suspend fun fetchStoryIds(feed: FeedType): List<Long>
    suspend fun fetchItem(id: Long): FirebaseItemDto?
}

class OkHttpHnFirebaseApi(
    private val client: OkHttpClient,
    private val json: Json,
    private val baseUrl: String = DEFAULT_BASE_URL,
) : HnFirebaseApi {

    private val idListSerializer = ListSerializer(Long.serializer())

    override suspend fun fetchStoryIds(feed: FeedType): List<Long> {
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/${feed.firebasePath}.json")
            .get()
            .build()

        client.newCall(request).awaitResponse().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HN Firebase API HTTP ${response.code} for ${feed.firebasePath}")
            }
            val body = response.body?.string()?.trim()
            if (body.isNullOrEmpty() || body == "null") {
                return emptyList()
            }
            return json.decodeFromString(idListSerializer, body)
        }
    }

    override suspend fun fetchItem(id: Long): FirebaseItemDto? {
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/item/$id.json")
            .get()
            .build()

        client.newCall(request).awaitResponse().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HN Firebase API HTTP ${response.code} for item $id")
            }
            val body = response.body?.string()?.trim()
            if (body.isNullOrEmpty() || body == "null") {
                return null
            }
            return json.decodeFromString(FirebaseItemDto.serializer(), body)
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://hacker-news.firebaseio.com/v0"
    }
}
