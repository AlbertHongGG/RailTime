package com.railtime.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteRouteDao {
    @Query("SELECT * FROM favorite_routes ORDER BY createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<FavoriteRouteEntity>>

    @Query("SELECT * FROM favorite_routes WHERE operatorCode = :operatorCode ORDER BY createdAtEpochMillis DESC")
    fun observeByOperator(operatorCode: String): Flow<List<FavoriteRouteEntity>>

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
interface SearchHistoryDao {
    @Query(
        "SELECT * FROM search_history WHERE operatorCode = :operatorCode " +
            "ORDER BY lastSearchedAtEpochMillis DESC LIMIT :limit"
    )
    fun observeByOperator(operatorCode: String, limit: Int): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM search_history WHERE operatorCode = :operatorCode")
    suspend fun clearByOperator(operatorCode: String)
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
interface TimetableCacheDao {
    @Query("SELECT * FROM daily_timetable_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): DailyTimetableCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DailyTimetableCacheEntity)

    @Query("DELETE FROM daily_timetable_cache WHERE serviceDateIso < :todayIso")
    suspend fun deleteExpiredBefore(todayIso: String)

    @Query("DELETE FROM daily_timetable_cache")
    suspend fun deleteAll()
}

@Dao
interface FareCacheDao {
    @Query("SELECT * FROM fare_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): FareCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FareCacheEntity)

    @Query("DELETE FROM fare_cache")
    suspend fun deleteAll()
}
