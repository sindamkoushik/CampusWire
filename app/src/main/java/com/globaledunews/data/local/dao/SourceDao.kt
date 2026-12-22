package com.globaledunews.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.globaledunews.data.local.entity.SourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SourceDao {
    @Query("SELECT * FROM sources ORDER BY trustTier ASC, name ASC")
    fun observeAll(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources WHERE isActive = 1 ORDER BY trustTier ASC")
    suspend fun getActiveSources(): List<SourceEntity>

    @Query("SELECT COUNT(*) FROM sources")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(sources: List<SourceEntity>)

    @Query("UPDATE sources SET lastFetched = :timestamp, etag = :etag, lastModified = :lastModified WHERE id = :id")
    suspend fun updateFetchMetadata(id: String, timestamp: Long, etag: String?, lastModified: String?)

    @Query("UPDATE sources SET isActive = :active WHERE id = :id")
    suspend fun setSourceActive(id: String, active: Boolean)
}
