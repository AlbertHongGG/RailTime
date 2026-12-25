package com.railtime.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteRouteEntity::class,
        WidgetConfigEntity::class,
        ApiLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class RailTimeDatabase : RoomDatabase() {
    abstract fun favoriteRouteDao(): FavoriteRouteDao
    abstract fun widgetConfigDao(): WidgetConfigDao
    abstract fun apiLogDao(): ApiLogDao
}
