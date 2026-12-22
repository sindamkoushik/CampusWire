package com.globaledunews.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.globaledunews.data.local.entity.ArticleEntity
import com.globaledunews.data.local.entity.BookmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT articleId FROM bookmarks")
    fun observeBookmarkedIds(): Flow<List<String>>

    @Query(
        """
        SELECT articles.* FROM articles
        INNER JOIN bookmarks ON articles.id = bookmarks.articleId
        ORDER BY bookmarks.bookmarkedAt DESC
        """
    )
    fun observeBookmarkedArticles(): Flow<List<ArticleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE articleId = :articleId")
    suspend fun delete(articleId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE articleId = :articleId)")
    suspend fun isBookmarked(articleId: String): Boolean
}
