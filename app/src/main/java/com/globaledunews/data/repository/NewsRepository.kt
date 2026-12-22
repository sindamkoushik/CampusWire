package com.globaledunews.data.repository

import android.content.Context
import coil.ImageLoader
import coil.request.ImageRequest
import com.globaledunews.BuildConfig
import com.globaledunews.data.local.SourceRegistrySeeder
import com.globaledunews.data.local.dao.ArticleDao
import com.globaledunews.data.local.dao.BookmarkDao
import com.globaledunews.data.local.dao.SourceDao
import com.globaledunews.data.local.entity.ArticleEntity
import com.globaledunews.data.local.entity.BookmarkEntity
import com.globaledunews.data.local.entity.SourceType
import com.globaledunews.data.local.entity.VerificationStatus
import com.globaledunews.data.preferences.UserPreferencesRepository
import com.globaledunews.data.remote.FeedFetchResult
import com.globaledunews.data.remote.FeedNetworkClient
import com.globaledunews.data.remote.GdeltNewsClient
import com.globaledunews.di.OptionalBackendApi
import com.globaledunews.domain.verification.DeduplicationEngine
import com.globaledunews.domain.verification.TopicClassifier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class SyncReport(
    val fetchedCount: Int,
    val newPrimaryStories: Int,
    val newPrimaryArticles: List<ArticleEntity> = emptyList(),
    val failedSources: List<String>
)

@Singleton
class NewsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val articleDao: ArticleDao,
    private val sourceDao: SourceDao,
    private val bookmarkDao: BookmarkDao,
    private val seeder: SourceRegistrySeeder,
    private val feedNetworkClient: FeedNetworkClient,
    private val gdeltNewsClient: GdeltNewsClient,
    private val optionalBackendApi: OptionalBackendApi,
    private val deduplicationEngine: DeduplicationEngine,
    private val preferencesRepository: UserPreferencesRepository,
    private val imageLoader: ImageLoader
) {
    fun observeFeed(limit: Int = 100): Flow<List<ArticleEntity>> =
        articleDao.observeLatestFeed(limit = limit)

    fun searchArticles(query: String): Flow<List<ArticleEntity>> {
        val sanitized = query.trim()
            .replace(Regex("[^a-zA-Z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { "$it*" }
        return if (sanitized.isBlank()) observeFeed() else articleDao.searchArticlesFts(sanitized)
    }

    fun observeArticle(id: String): Flow<ArticleEntity?> = articleDao.observeById(id)
    fun observeCluster(groupId: String): Flow<List<ArticleEntity>> = articleDao.observeCluster(groupId)

    fun observeDailyDigest(): Flow<List<ArticleEntity>> {
        val since24h = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(24)
        return articleDao.observeDailyDigest(since24h)
    }

    fun observeBookmarkedIds(): Flow<List<String>> = bookmarkDao.observeBookmarkedIds()
    fun observeBookmarkedArticles(): Flow<List<ArticleEntity>> = bookmarkDao.observeBookmarkedArticles()

    suspend fun toggleBookmark(articleId: String) {
        if (bookmarkDao.isBookmarked(articleId)) bookmarkDao.delete(articleId)
        else bookmarkDao.insert(BookmarkEntity(articleId))
    }

    suspend fun markAsRead(articleId: String, isRead: Boolean = true) {
        articleDao.setRead(articleId, isRead)
    }

    suspend fun ensureSourcesSeeded() {
        seeder.seedIfEmpty()
    }

    suspend fun refreshNews(): SyncReport = coroutineScope {
        seeder.seedIfEmpty()
        val now = System.currentTimeMillis()
        val failed = mutableListOf<String>()
        val rawIncoming = mutableListOf<ArticleEntity>()

        val backendApi = optionalBackendApi.service
        if (backendApi != null && BuildConfig.BACKEND_BASE_URL.isNotBlank()) {
            runCatching {
                val resp = backendApi.getNews(page = 1, pageSize = 50)
                resp.items.forEach { dto ->
                    rawIncoming += ArticleEntity(
                        id = dto.id,
                        title = dto.title,
                        summary = dto.summary,
                        content = dto.content,
                        originalExcerpt = dto.summary,
                        sourceId = dto.sourceName.lowercase().replace(" ", "-"),
                        sourceName = dto.sourceName,
                        sourceUrl = dto.sourceUrl,
                        sourceType = runCatching { SourceType.valueOf(dto.sourceType) }.getOrDefault(SourceType.MEDIA),
                        sourceTier = dto.sourceTier,
                        isOfficialAnnouncement = dto.sourceType == "UNIVERSITY" || dto.sourceType == "GOVT",
                        publicationDate = dto.publicationDate,
                        retrievalDate = dto.retrievalDate,
                        url = dto.url,
                        imageUrl = dto.imageUrl,
                        language = dto.language,
                        country = dto.country,
                        region = dto.region,
                        institutionName = dto.institutionName.ifBlank { dto.sourceName },
                        categoryTags = dto.categoryTags.ifEmpty { TopicClassifier.classify(dto.title, dto.summary) },
                        location = dto.location.ifBlank { dto.region },
                        verificationStatus = runCatching { VerificationStatus.valueOf(dto.verificationStatus) }
                            .getOrDefault(VerificationStatus.UNVERIFIED),
                        duplicateGroupId = dto.duplicateGroupId ?: UUID.randomUUID().toString()
                    )
                }
            }.onFailure {
                failed += "Backend API (falling back to open RSS/GDELT)"
            }
        }

        if (rawIncoming.isEmpty()) {
            val sources = sourceDao.getActiveSources()
            val rssDeferred = sources.map { source ->
                async { source to feedNetworkClient.fetchSource(source) }
            }
            val gdeltDeferred = async { gdeltNewsClient.fetchEducationNews() }

            for ((source, result) in rssDeferred.awaitAll()) {
                when (result) {
                    is FeedFetchResult.Success -> {
                        sourceDao.updateFetchMetadata(source.id, now, result.etag, result.lastModified)
                        result.items
                            .filter { TopicClassifier.isEducationNews(it.title, it.summary) }
                            .forEach { item ->
                                rawIncoming += ArticleEntity(
                                    id = UUID.nameUUIDFromBytes(item.link.toByteArray()).toString(),
                                    title = item.title,
                                    summary = item.summary.ifBlank { "Published by ${source.name}. Tap to read the original announcement." },
                                    content = item.originalExcerpt,
                                    originalExcerpt = item.originalExcerpt,
                                    sourceId = source.id,
                                    sourceName = source.name,
                                    sourceUrl = source.feedUrl,
                                    sourceType = source.type,
                                    sourceTier = source.trustTier,
                                    isOfficialAnnouncement = source.type == SourceType.UNIVERSITY || source.type == SourceType.GOVT,
                                    publicationDate = item.publishedAtEpochMs,
                                    retrievalDate = now,
                                    url = item.link,
                                    imageUrl = item.imageUrl,
                                    language = source.language,
                                    country = source.country,
                                    region = source.region,
                                    institutionName = source.name,
                                    categoryTags = TopicClassifier.classify(item.title, item.summary),
                                    location = source.region,
                                    verificationStatus = if (source.trustTier == 1) VerificationStatus.VERIFIED else VerificationStatus.UNVERIFIED,
                                    duplicateGroupId = ""
                                )
                            }
                    }
                    is FeedFetchResult.NotModified -> {
                        sourceDao.updateFetchMetadata(source.id, now, source.etag, source.lastModified)
                    }
                    is FeedFetchResult.Error -> {
                        failed += "${source.name}: ${result.message}"
                    }
                }
            }

            // Supplement with keyless open-source GDELT 2.0 global education index
            rawIncoming += gdeltDeferred.await()
        }

        val existing = articleDao.getRecentArticlesForDeduplication()
        val processed = deduplicationEngine.processBatch(rawIncoming, existing)
        if (processed.isNotEmpty()) {
            articleDao.upsertAll(processed)
        }

        val cutoff30Days = now - TimeUnit.DAYS.toMillis(30)
        articleDao.archiveStaleArticles(cutoff30Days)
        preferencesRepository.setLastSyncTimestamp(now)

        val prefs = preferencesRepository.preferencesFlow.first()
        if (prefs.offlineDownloadMode && !prefs.lowBandwidthMode) {
            processed.filter { it.isClusterPrimary && !it.imageUrl.isNullOrBlank() }
                .take(25)
                .forEach { article ->
                    imageLoader.enqueue(ImageRequest.Builder(context).data(article.imageUrl).build())
                }
        }

        val newPrimaries = processed.filter { it.isClusterPrimary }
        SyncReport(
            fetchedCount = rawIncoming.size,
            newPrimaryStories = newPrimaries.size,
            newPrimaryArticles = newPrimaries,
            failedSources = failed
        )
    }
}
