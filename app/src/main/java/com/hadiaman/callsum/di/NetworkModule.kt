package com.hadiaman.callsum.di

import com.hadiaman.callsum.data.remote.CallAnalyzer
import com.hadiaman.callsum.data.remote.GeminiBaseUrl
import com.hadiaman.callsum.data.remote.GeminiCallAnalyzer
import com.hadiaman.callsum.data.remote.GeminiClient
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NetworkModule {

    @Binds
    abstract fun bindCallAnalyzer(impl: GeminiCallAnalyzer): CallAnalyzer

    companion object {
        @Provides
        @Singleton
        fun provideJson(): Json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            coerceInputValues = true
        }

        @Provides
        @Singleton
        fun provideOkHttp(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            // Uploading and analysing an hour-long call can take minutes.
            .writeTimeout(5, TimeUnit.MINUTES)
            .readTimeout(5, TimeUnit.MINUTES)
            .build()

        @Provides
        @GeminiBaseUrl
        fun provideGeminiBaseUrl(): HttpUrl = GeminiClient.DEFAULT_BASE_URL.toHttpUrl()
    }
}
