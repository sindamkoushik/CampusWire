package com.globaledunews.data.remote

import com.globaledunews.data.local.entity.ArticleEntity
import com.globaledunews.data.local.entity.SourceType
import com.globaledunews.data.local.entity.VerificationStatus
import com.globaledunews.domain.verification.TopicClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class GdeltResponse(
    val articles: List<GdeltArticle> = emptyList()
)

@Serializable
private data class GdeltArticle(
    val url: String = "",
    val title: String = "",
    val seendate: String = "",
    val socialimage: String? = null,
    val domain: String = "",
    val language: String = "English",
    val sourcecountry: String = "GLOBAL"
)

/**
 * Open-source, keyless public news supplement powered by the GDELT Project 2.0 DOC API.
 * Requires zero API keys and respects our editorial tiers (items default to Tier-2 UNVERIFIED
 * unless published by a verified institutional domain or corroborated by another source).
 */
@Singleton
class GdeltNewsClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val endpoint =
        "https://api.gdeltproject.org/api/v2/doc/doc" +
            "?query=(%22university%22%20OR%20%22higher%20education%22%20OR%20%22ministry%20of%20education%22%20OR%20%22school%20board%22)" +
            "&mode=ArtList&maxrecords=20&format=json"

    suspend fun fetchEducationNews(): List<ArticleEntity> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(endpoint)
            .header("User-Agent", "GlobalEducationNews-Android/1.0 (OpenSource)")
            .build()

        runCatching {
            okHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@withContext emptyList()
                val parsed = json.decodeFromString<GdeltResponse>(body)
                val now = System.currentTimeMillis()
                parsed.articles
                    .filter { it.url.startsWith("https://") && it.title.isNotBlank() }
                    .filter { TopicClassifier.isEducationNews(it.title, "") }
                    .map { a ->
                        val isAcademicOrGov = a.domain.endsWith(".edu") || a.domain.endsWith(".ac.uk") || a.domain.endsWith(".gov")
                        ArticleEntity(
                            id = UUID.nameUUIDFromBytes(a.url.toByteArray()).toString(),
                            title = a.title.trim(),
                            summary = "Reported by ${a.domain}. Tap to read the original article.",
                            content = "",
                            originalExcerpt = "",
                            sourceId = "gdelt-${a.domain}",
                            sourceName = a.domain.ifBlank { "GDELT Open Index" },
                            sourceUrl = "https://${a.domain}",
                            sourceType = if (isAcademicOrGov) SourceType.UNIVERSITY else SourceType.MEDIA,
                            sourceTier = if (isAcademicOrGov) 1 else 2,
                            isOfficialAnnouncement = isAcademicOrGov,
                            publicationDate = parseGdeltDate(a.seendate, now),
                            retrievalDate = now,
                            url = a.url,
                            imageUrl = a.socialimage?.takeIf { it.startsWith("https://") },
                            language = if (a.language.equals("English", true)) "en" else a.language.take(2).lowercase(Locale.US),
                            country = a.sourcecountry.ifBlank { "GLOBAL" },
                            region = "Global",
                            institutionName = a.domain,
                            categoryTags = TopicClassifier.classify(a.title, ""),
                            location = a.sourcecountry.ifBlank { "Global" },
                            verificationStatus = if (isAcademicOrGov) VerificationStatus.VERIFIED else VerificationStatus.UNVERIFIED,
                            duplicateGroupId = ""
                        )
                    }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseGdeltDate(raw: String, fallback: Long): Long {
        if (raw.isBlank()) return fallback
        return runCatching {
            SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(raw)?.time ?: fallback
        }.getOrDefault(fallback)
    }
}
