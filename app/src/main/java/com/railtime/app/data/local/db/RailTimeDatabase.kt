package com.railtime.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteRouteEntity::class,
        WidgetConfigEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class RailTimeDatabase : RoomDatabase() {
    abstract fun favoriteRouteDao(): FavoriteRouteDao
    abstract fun widgetConfigDao(): WidgetConfigDao
}
