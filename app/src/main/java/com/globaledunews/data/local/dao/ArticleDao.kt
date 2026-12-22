package com.globaledunews.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.globaledunews.data.local.entity.ArticleEntity
import com.globaledunews.data.local.entity.VerificationStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ArticleDao {

    @Query(
        """
        SELECT * FROM articles
        WHERE isArchived = 0 AND isClusterPrimary = 1
        ORDER BY publicationDate DESC
        LIMIT :limit OFFSET :offset
        """
    )
    fun observeLatestFeed(limit: Int = 100, offset: Int = 0): Flow<List<ArticleEntity>>

    @Query(
        """
        SELECT articles.* FROM articles
        JOIN articles_fts ON articles.rowid = articles_fts.rowid
        WHERE articles_fts MATCH :ftsQuery
          AND articles.isArchived = 0
          AND articles.isClusterPrimary = 1
        ORDER BY articles.publicationDate DESC
        LIMIT 100
        """
    )
    fun searchArticlesFts(ftsQuery: String): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<ArticleEntity?>

    @Query("SELECT * FROM articles WHERE duplicateGroupId = :groupId ORDER BY sourceTier ASC, publicationDate ASC")
    fun observeCluster(groupId: String): Flow<List<ArticleEntity>>

    @Query(
        """
        SELECT * FROM articles
        WHERE isArchived = 0
          AND isClusterPrimary = 1
          AND verificationStatus = 'VERIFIED'
          AND publicationDate >= :sinceEpochMs
        ORDER BY publicationDate DESC
        LIMIT :limit
        """
    )
    fun observeDailyDigest(sinceEpochMs: Long, limit: Int = 20): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE isArchived = 0 ORDER BY publicationDate DESC LIMIT 500")
    suspend fun getRecentArticlesForDeduplication(): List<ArticleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(articles: List<ArticleEntity>)

    @Query("UPDATE articles SET isRead = :isRead WHERE id = :id")
    suspend fun setRead(id: String, isRead: Boolean)

    @Query(
        """
        UPDATE articles
        SET verificationStatus = :status, corroboratingSources = :corroboratingSources
        WHERE duplicateGroupId = :groupId
        """
    )
    suspend fun updateClusterVerification(
        groupId: String,
        status: VerificationStatus,
        corroboratingSources: List<String>
    )

    @Query(
        """
        UPDATE articles
        SET isArchived = 1
        WHERE publicationDate < :cutoffEpochMs
          AND id NOT IN (SELECT articleId FROM bookmarks)
        """
    )
    suspend fun archiveStaleArticles(cutoffEpochMs: Long)

    @Query("SELECT COUNT(*) FROM articles WHERE isArchived = 0")
    suspend fun countActive(): Int
}
