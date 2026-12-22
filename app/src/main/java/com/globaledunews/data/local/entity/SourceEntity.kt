package com.globaledunews.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sources")
data class SourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val feedUrl: String,
    val type: SourceType,
    val region: String,
    val country: String,
    val language: String,
    val trustTier: Int,
    val updateIntervalMinutes: Int = 60,
    val lastFetched: Long = 0L,
    val etag: String? = null,
    val lastModified: String? = null,
    val isActive: Boolean = true
)
