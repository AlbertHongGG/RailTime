package com.railtime.app.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "favorite_routes",
    indices = [
        Index(
            value = ["operatorCode", "originStationId", "destinationStationId"],
            unique = true
        )
    ]
)
data class FavoriteRouteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val operatorCode: String,
    val originStationId: String,
    val destinationStationId: String,
    val createdAtEpochMillis: Long
)

@Entity(
    tableName = "search_history",
    indices = [
        Index(
            value = ["operatorCode", "originStationId", "destinationStationId"],
            unique = true
        )
    ]
)
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val operatorCode: String,
    val originStationId: String,
    val destinationStationId: String,
    val lastSearchedAtEpochMillis: Long
)

@Entity(tableName = "widget_configs")
data class WidgetConfigEntity(
    @PrimaryKey val appWidgetId: Int,
    val operatorCode: String,
    val originStationId: String,
    val destinationStationId: String,
    val displayCount: Int,
    val themeStyleName: String,
    val showSecondaryBadge: Boolean,
    val customTitle: String?
)

@Entity(
    tableName = "daily_timetable_cache",
    indices = [Index(value = ["serviceDateIso"])]
)
data class DailyTimetableCacheEntity(
    @PrimaryKey val cacheKey: String,
    val operatorCode: String,
    val originStationId: String,
    val destinationStationId: String,
    val serviceDateIso: String,
    val fetchedDateIso: String,
    val fetchedAtEpochMillis: Long,
    val payloadJson: String
)

@Entity(tableName = "fare_cache")
data class FareCacheEntity(
    @PrimaryKey val cacheKey: String,
    val operatorCode: String,
    val originStationId: String,
    val destinationStationId: String,
    val fetchedAtEpochMillis: Long,
    val payloadJson: String
)
