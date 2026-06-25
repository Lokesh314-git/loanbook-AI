package com.example.ai

import com.example.BuildConfig
import android.util.Log
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.squareup.moshi.Moshi
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

private const val OPENROUTER_BASE_URL = "https://openrouter.ai/api/v1/"
private const val DEFAULT_OPENROUTER_HTTP_REFERER = "https://loanbook.local"
private const val DEFAULT_OPENROUTER_APP_TITLE = "LoanBook"
private const val TAG = "OpenRouterService"

interface OpenRouterApi {
    @retrofit2.http.POST("chat/completions")
    suspend fun createChatCompletion(
        @retrofit2.http.Body request: OpenRouterChatRequest
    ): Response<OpenRouterChatResponse>
}

object OpenRouterServiceFactory {
    fun create(): OpenRouterApi {
        val apiKey = BuildConfig.OPENROUTER_API_KEY.trim()
        if (apiKey.isBlank() || apiKey.startsWith("YOUR_") || !apiKey.startsWith("sk-or-v1-")) {
            throw IllegalStateException("OPENROUTER_API_KEY is missing or invalid. It must start with sk-or-v1-.")
        }
        Log.d(TAG, "API Key Loaded: ${apiKey.isNotBlank()}")

        val headerInterceptor = Interceptor { chain ->
            val requestBuilder = chain.request().newBuilder()
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")

            val referer = BuildConfig.OPENROUTER_HTTP_REFERER.trim().takeIf {
                it.startsWith("http://") || it.startsWith("https://")
            } ?: DEFAULT_OPENROUTER_HTTP_REFERER
            if (referer.isNotBlank() && !referer.startsWith("YOUR_")) {
                requestBuilder.header("HTTP-Referer", referer)
            }
            Log.d(TAG, "HTTP-Referer configured: $referer")

            val title = BuildConfig.OPENROUTER_APP_TITLE.trim().takeIf {
                it.isNotBlank() && !it.startsWith("YOUR_")
            } ?: DEFAULT_OPENROUTER_APP_TITLE
            if (title.isNotBlank() && !title.startsWith("YOUR_")) {
                requestBuilder.header("X-Title", title)
            }
            Log.d(TAG, "OpenRouter title configured: $title")

            chain.proceed(requestBuilder.build())
        }

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(headerInterceptor)
            .addInterceptor(loggingInterceptor)
            .callTimeout(60, TimeUnit.SECONDS)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(OPENROUTER_BASE_URL)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

        return retrofit.create(OpenRouterApi::class.java)
    }
}
