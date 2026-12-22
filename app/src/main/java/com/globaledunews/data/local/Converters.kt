package com.globaledunews.data.local

import androidx.room.TypeConverter
import com.globaledunews.data.local.entity.SourceType
import com.globaledunews.data.local.entity.VerificationStatus

class Converters {
    @TypeConverter
    fun fromStringList(list: List<String>): String = list.joinToString(separator = "||")

    @TypeConverter
    fun toStringList(raw: String): List<String> =
        if (raw.isBlank()) emptyList() else raw.split("||").filter { it.isNotBlank() }

    @TypeConverter
    fun fromVerificationStatus(status: VerificationStatus): String = status.name

    @TypeConverter
    fun toVerificationStatus(name: String): VerificationStatus =
        runCatching { VerificationStatus.valueOf(name) }.getOrDefault(VerificationStatus.UNVERIFIED)

    @TypeConverter
    fun fromSourceType(type: SourceType): String = type.name

    @TypeConverter
    fun toSourceType(name: String): SourceType =
        runCatching { SourceType.valueOf(name) }.getOrDefault(SourceType.MEDIA)
}
