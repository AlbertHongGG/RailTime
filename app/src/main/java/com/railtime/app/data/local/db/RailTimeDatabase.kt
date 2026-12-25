package com.railtime.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        TimetableCacheEntity::class,
        FavoriteRouteEntity::class,
        WidgetConfigEntity::class,
        ApiLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class RailTimeDatabase : RoomDatabase() {
    abstract fun timetableCacheDao(): TimetableCacheDao
    abstract fun favoriteRouteDao(): FavoriteRouteDao
    abstract fun widgetConfigDao(): WidgetConfigDao
    abstract fun apiLogDao(): ApiLogDao
}
