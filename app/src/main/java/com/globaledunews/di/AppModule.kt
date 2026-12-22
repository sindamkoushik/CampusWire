package com.globaledunews.di

import android.content.Context
import androidx.room.Room
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.globaledunews.BuildConfig
import com.globaledunews.data.local.AppDatabase
import com.globaledunews.data.local.SourceRegistrySeeder
import com.globaledunews.data.local.dao.ArticleDao
import com.globaledunews.data.local.dao.BookmarkDao
import com.globaledunews.data.local.dao.SourceDao
import com.globaledunews.data.remote.NewsApiService
import com.globaledunews.data.remote.RssAtomParser
import com.globaledunews.domain.verification.DeduplicationEngine
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/** Non-null Hilt wrapper around the optional self-hosted backend API. */
class OptionalBackendApi(val service: NewsApiService?)

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideOptionalBackendApi(okHttpClient: OkHttpClient, json: Json): OptionalBackendApi {
        val baseUrl = BuildConfig.BACKEND_BASE_URL.trim()
        if (baseUrl.isBlank() || !baseUrl.startsWith("https://")) return OptionalBackendApi(null)
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val service = Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(NewsApiService::class.java)
        return OptionalBackendApi(service)
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "global_edu_news.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideArticleDao(db: AppDatabase): ArticleDao = db.articleDao()
    @Provides fun provideSourceDao(db: AppDatabase): SourceDao = db.sourceDao()
    @Provides fun provideBookmarkDao(db: AppDatabase): BookmarkDao = db.bookmarkDao()

    @Provides
    @Singleton
    fun provideSourceSeeder(
        @ApplicationContext context: Context,
        sourceDao: SourceDao,
        json: Json
    ): SourceRegistrySeeder = SourceRegistrySeeder(context, sourceDao, json)

    @Provides
    @Singleton
    fun provideRssAtomParser(): RssAtomParser = RssAtomParser()

    @Provides
    @Singleton
    fun provideDeduplicationEngine(): DeduplicationEngine = DeduplicationEngine()

    @Provides
    @Singleton
    fun provideImageLoader(@ApplicationContext context: Context, okHttpClient: OkHttpClient): ImageLoader {
        return ImageLoader.Builder(context)
            .okHttpClient(okHttpClient)
            .memoryCache { MemoryCache.Builder(context).maxSizePercent(0.20).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("article_images"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
