package com.ynews.client.di

import android.content.Context
import com.ynews.client.data.cache.FileHnCacheStore
import com.ynews.client.data.preferences.AppearancePreferences
import com.ynews.client.data.preferences.appearanceDataStore
import com.ynews.client.data.remote.OkHttpHnAlgoliaApi
import com.ynews.client.data.remote.OkHttpHnFirebaseApi
import com.ynews.client.data.repository.HnRepository
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    private val httpCache = Cache(
        directory = File(appContext.cacheDir, "http_cache"),
        maxSize = 10L * 1024L * 1024L,
    )

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cache(httpCache)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "YNews-Android/1.0")
                .build()
            chain.proceed(request)
        }
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    val firebaseApi = OkHttpHnFirebaseApi(
        client = okHttpClient,
        json = json,
    )

    val algoliaApi = OkHttpHnAlgoliaApi(
        client = okHttpClient,
        json = json,
    )

    private val cacheStore = FileHnCacheStore(
        rootDir = File(appContext.cacheDir, "hn_cache"),
        json = json,
    )

    val repository = HnRepository(
        firebaseApi = firebaseApi,
        algoliaApi = algoliaApi,
        cacheStore = cacheStore,
    )

    val appearancePreferences = AppearancePreferences(
        dataStore = appContext.appearanceDataStore,
    )
}
