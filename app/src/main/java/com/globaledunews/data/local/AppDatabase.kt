package com.globaledunews.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.globaledunews.data.local.dao.ArticleDao
import com.globaledunews.data.local.dao.BookmarkDao
import com.globaledunews.data.local.dao.SourceDao
import com.globaledunews.data.local.entity.ArticleEntity
import com.globaledunews.data.local.entity.ArticleFtsEntity
import com.globaledunews.data.local.entity.BookmarkEntity
import com.globaledunews.data.local.entity.SourceEntity
import com.globaledunews.data.local.entity.SourceType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Database(
    entities = [
        ArticleEntity::class,
        ArticleFtsEntity::class,
        SourceEntity::class,
        BookmarkEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun articleDao(): ArticleDao
    abstract fun sourceDao(): SourceDao
    abstract fun bookmarkDao(): BookmarkDao
}

@Serializable
private data class SeedSourceDto(
    val id: String,
    val name: String,
    val feedUrl: String,
    val type: String,
    val region: String,
    val country: String,
    val language: String,
    val trustTier: Int,
    val updateIntervalMinutes: Int = 60,
    val isActive: Boolean = true
)

class SourceRegistrySeeder(
    private val context: Context,
    private val sourceDao: SourceDao,
    private val json: Json
) {
    suspend fun seedIfEmpty() {
        if (sourceDao.count() > 0) return
        val raw = context.assets.open("education_sources.json").bufferedReader().use { it.readText() }
        val dtos = json.decodeFromString<List<SeedSourceDto>>(raw)
        val entities = dtos.map { dto ->
            SourceEntity(
                id = dto.id,
                name = dto.name,
                feedUrl = dto.feedUrl,
                type = runCatching { SourceType.valueOf(dto.type) }.getOrDefault(SourceType.MEDIA),
                region = dto.region,
                country = dto.country,
                language = dto.language,
                trustTier = dto.trustTier,
                updateIntervalMinutes = dto.updateIntervalMinutes,
                isActive = dto.isActive
            )
        }
        sourceDao.insertAll(entities)
    }
}
