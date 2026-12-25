package com.railtime.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TimetableCacheDao {
    @Query("SELECT * FROM timetable_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): TimetableCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TimetableCacheEntity)

    @Query("DELETE FROM timetable_cache WHERE serviceDateIso < :cutoffDateIso")
    suspend fun deleteExpiredBefore(cutoffDateIso: String)

    @Query("SELECT COUNT(*) FROM timetable_cache")
    suspend fun count(): Int

    @Query("SELECT COALESCE(SUM(LENGTH(payloadJson)), 0) FROM timetable_cache")
    suspend fun totalPayloadBytes(): Long

    @Query("DELETE FROM timetable_cache")
    suspend fun clearAll()
}

@Dao
interface FavoriteRouteDao {
    @Query("SELECT * FROM favorite_routes ORDER BY createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<FavoriteRouteEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: FavoriteRouteEntity)

    @Query(
        "DELETE FROM favorite_routes WHERE operatorCode = :operatorCode " +
            "AND originStationId = :originId AND destinationStationId = :destinationId"
    )
    suspend fun deleteByRoute(operatorCode: String, originId: String, destinationId: String)

    @Query("DELETE FROM favorite_routes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface WidgetConfigDao {
    @Query("SELECT * FROM widget_configs ORDER BY appWidgetId ASC")
    fun observeAll(): Flow<List<WidgetConfigEntity>>

    @Query("SELECT * FROM widget_configs ORDER BY appWidgetId ASC")
    suspend fun getAll(): List<WidgetConfigEntity>

    @Query("SELECT * FROM widget_configs WHERE appWidgetId = :appWidgetId LIMIT 1")
    suspend fun getById(appWidgetId: Int): WidgetConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WidgetConfigEntity)

    @Query("DELETE FROM widget_configs WHERE appWidgetId = :appWidgetId")
    suspend fun deleteById(appWidgetId: Int)

    @Query("DELETE FROM widget_configs WHERE appWidgetId NOT IN (:activeIds)")
    suspend fun deleteNotIn(activeIds: List<Int>)

    @Query("DELETE FROM widget_configs")
    suspend fun deleteAll()
}

@Dao
interface ApiLogDao {
    @Query("SELECT * FROM api_logs ORDER BY timestampMillis DESC LIMIT 150")
    fun observeLatest(): Flow<List<ApiLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ApiLogEntity)

    @Query("DELETE FROM api_logs WHERE id NOT IN (SELECT id FROM api_logs ORDER BY timestampMillis DESC LIMIT 150)")
    suspend fun trimOldLogs()

    @Query("DELETE FROM api_logs")
    suspend fun clearAll()
}
