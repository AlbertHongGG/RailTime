package com.railtime.app.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "timetable_cache")
data class TimetableCacheEntity(
    @PrimaryKey val cacheKey: String,
    val operatorCode: String,
    val originStationId: String,
    val destinationStationId: String,
    val serviceDateIso: String,
    val payloadJson: String,
    val fetchedAtEpochMillis: Long
)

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

@Entity(tableName = "widget_configs")
data class WidgetConfigEntity(
    @PrimaryKey val appWidgetId: Int,
    val operatorCode: String,
    val originStationId: String,
    val destinationStationId: String,
    val displayCount: Int,
    val themeStyleName: String,
    val showNonReservedCar: Boolean,
    val customTitle: String?
)

@Entity(tableName = "api_logs")
data class ApiLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long,
    val method: String,
    val url: String,
    val statusCode: Int,
    val durationMs: Long,
    val requestSummary: String,
    val responseSummary: String,
    val isSuccess: Boolean
)
