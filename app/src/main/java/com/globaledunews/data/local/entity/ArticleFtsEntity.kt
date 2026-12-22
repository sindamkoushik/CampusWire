package com.globaledunews.data.local.entity

import androidx.room.Entity
import androidx.room.Fts4

@Fts4(contentEntity = ArticleEntity::class)
@Entity(tableName = "articles_fts")
data class ArticleFtsEntity(
    val title: String,
    val summary: String,
    val content: String,
    val sourceName: String,
    val institutionName: String
)
