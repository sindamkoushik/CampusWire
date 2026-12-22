package com.globaledunews.data.remote

import com.globaledunews.data.local.entity.SourceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

sealed class FeedFetchResult {
    data class Success(
        val items: List<ParsedFeedItem>,
        val etag: String?,
        val lastModified: String?
    ) : FeedFetchResult()

    data object NotModified : FeedFetchResult()
    data class Error(val message: String, val code: Int? = null) : FeedFetchResult()
}

@Singleton
class FeedNetworkClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val parser: RssAtomParser
) {
    suspend fun fetchSource(source: SourceEntity): FeedFetchResult = withContext(Dispatchers.IO) {
        if (!source.feedUrl.startsWith("https://")) {
            return@withContext FeedFetchResult.Error("Insecure non-HTTPS feed URL rejected")
        }
        val reqBuilder = Request.Builder()
            .url(source.feedUrl)
            .header("User-Agent", "GlobalEducationNews-Android/1.0 (+https://globaledunews.example/robots)")
            .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")

        source.etag?.let { reqBuilder.header("If-None-Match", it) }
        source.lastModified?.let { reqBuilder.header("If-Modified-Since", it) }

        runCatching {
            okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
                when {
                    response.code == 304 -> FeedFetchResult.NotModified
                    !response.isSuccessful -> FeedFetchResult.Error("HTTP ${response.code}", response.code)
                    else -> {
                        val stream = response.body?.byteStream()
                            ?: return@withContext FeedFetchResult.Error("Empty response body")
                        val items = parser.parse(stream)
                        FeedFetchResult.Success(
                            items = items,
                            etag = response.header("ETag"),
                            lastModified = response.header("Last-Modified")
                        )
                    }
                }
            }
        }.getOrElse { ex ->
            FeedFetchResult.Error(ex.localizedMessage ?: "Network error")
        }
    }
}
