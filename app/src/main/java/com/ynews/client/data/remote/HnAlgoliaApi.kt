package com.ynews.client.data.remote

import com.ynews.client.data.model.AlgoliaItemDto
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

interface HnAlgoliaApi {
    suspend fun fetchItemTree(id: Long): AlgoliaItemDto?
}

class OkHttpHnAlgoliaApi(
    private val client: OkHttpClient,
    private val json: Json,
    private val baseUrl: String = DEFAULT_BASE_URL,
) : HnAlgoliaApi {

    override suspend fun fetchItemTree(id: Long): AlgoliaItemDto? {
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/items/$id")
            .get()
            .build()

        client.newCall(request).awaitResponse().use { response ->
            if (response.code == 404) {
                return null
            }
            if (!response.isSuccessful) {
                throw IOException("Algolia HN API HTTP ${response.code} for item $id")
            }
            val body = response.body?.string()?.trim()
            if (body.isNullOrEmpty() || body == "null") {
                return null
            }
            return json.decodeFromString(AlgoliaItemDto.serializer(), body)
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://hn.algolia.com/api/v1"
    }
}
