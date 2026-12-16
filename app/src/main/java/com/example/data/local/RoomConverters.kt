package com.example.data.local

import androidx.room.TypeConverter

class RoomConverters {
    @TypeConverter
    fun fromSyncStatus(status: SyncStatus): String = status.name

    @TypeConverter
    fun toSyncStatus(value: String): SyncStatus {
        return runCatching { SyncStatus.valueOf(value) }.getOrDefault(SyncStatus.NEW)
    }
}
