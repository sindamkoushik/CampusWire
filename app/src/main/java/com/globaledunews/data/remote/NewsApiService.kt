package com.globaledunews.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class BackendArticleDto(
    val id: String,
    val title: String,
    val summary: String,
    val content: String = "",
    val sourceName: String,
    val sourceUrl: String,
    val sourceType: String = "MEDIA",
    val sourceTier: Int = 2,
    val publicationDate: Long,
    val retrievalDate: Long,
    val url: String,
    val imageUrl: String? = null,
    val language: String = "en",
    val country: String = "GLOBAL",
    val region: String = "Global",
    val institutionName: String = "",
    val categoryTags: List<String> = emptyList(),
    val location: String = "",
    val verificationStatus: String = "UNVERIFIED",
    val duplicateGroupId: String? = null
)

@Serializable
data class BackendNewsResponse(
    val items: List<BackendArticleDto>,
    val total: Int = 0,
    val page: Int = 1
)

/**
 * Optional REST backend API contract. Used when BACKEND_BASE_URL is configured in local.properties;
 * otherwise the app falls back to direct on-device RSS/Atom aggregation.
 */
interface NewsApiService {
    @GET("news")
    suspend fun getNews(
        @Query("country") country: String? = null,
        @Query("region") region: String? = null,
        @Query("category") category: String? = null,
        @Query("language") language: String? = null,
        @Query("since") sinceIso: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 20
    ): BackendNewsResponse

    @GET("news/{id}")
    suspend fun getArticle(@Path("id") id: String): BackendArticleDto

    @GET("search")
    suspend fun search(
        @Query("q") query: String,
        @Query("page") page: Int = 1
    ): BackendNewsResponse
}
