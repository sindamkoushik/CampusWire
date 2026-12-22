package com.globaledunews.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class VerificationStatus {
    VERIFIED,
    UNVERIFIED
}

enum class SourceType {
    UNIVERSITY,
    SCHOOL,
    GOVT,
    MEDIA,
    RESEARCH
}

@Entity(
    tableName = "articles",
    indices = [
        Index(value = ["url"], unique = true),
        Index(value = ["publicationDate"]),
        Index(value = ["duplicateGroupId"]),
        Index(value = ["country"]),
        Index(value = ["language"])
    ]
)
data class ArticleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val summary: String,
    val content: String,
    val originalExcerpt: String,
    val sourceId: String,
    val sourceName: String,
    val sourceUrl: String,
    val sourceType: SourceType,
    val sourceTier: Int, // 1 = Official/Major, 2 = Regional/Edu-Media, 3 = Unverified
    val isOfficialAnnouncement: Boolean,
    val publicationDate: Long, // Epoch millis
    val retrievalDate: Long,   // Epoch millis
    val url: String,
    val imageUrl: String?,
    val language: String,
    val country: String,
    val region: String,
    val institutionName: String,
    val categoryTags: List<String>,
    val location: String,
    val verificationStatus: VerificationStatus,
    val duplicateGroupId: String,
    val isClusterPrimary: Boolean = true,
    val corroboratingSources: List<String> = emptyList(),
    val isRead: Boolean = false,
    val isArchived: Boolean = false
)
