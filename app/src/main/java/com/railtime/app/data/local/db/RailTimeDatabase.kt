package com.railtime.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FavoriteRouteEntity::class,
        WidgetConfigEntity::class,
        DailyTimetableCacheEntity::class,
        FareCacheEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class RailTimeDatabase : RoomDatabase() {
    abstract fun favoriteRouteDao(): FavoriteRouteDao
    abstract fun widgetConfigDao(): WidgetConfigDao
    abstract fun timetableCacheDao(): TimetableCacheDao
    abstract fun fareCacheDao(): FareCacheDao

    companion object {
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `search_history`")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. 重建 widget_configs 將 showNonReservedCar 更名為多運具語意 showSecondaryBadge（相容 API 26 SQLite）
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `widget_configs_new` (
                        `appWidgetId` INTEGER NOT NULL,
                        `operatorCode` TEXT NOT NULL,
                        `originStationId` TEXT NOT NULL,
                        `destinationStationId` TEXT NOT NULL,
                        `displayCount` INTEGER NOT NULL,
                        `themeStyleName` TEXT NOT NULL,
                        `showSecondaryBadge` INTEGER NOT NULL,
                        `customTitle` TEXT,
                        PRIMARY KEY(`appWidgetId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `widget_configs_new` (
                        `appWidgetId`, `operatorCode`, `originStationId`, `destinationStationId`,
                        `displayCount`, `themeStyleName`, `showSecondaryBadge`, `customTitle`
                    )
                    SELECT `appWidgetId`, `operatorCode`, `originStationId`, `destinationStationId`,
                           `displayCount`, `themeStyleName`, `showNonReservedCar`, `customTitle`
                    FROM `widget_configs`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `widget_configs`")
                db.execSQL("ALTER TABLE `widget_configs_new` RENAME TO `widget_configs`")

                // 2. 新增統一每日時刻表快取表
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_timetable_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `operatorCode` TEXT NOT NULL,
                        `originStationId` TEXT NOT NULL,
                        `destinationStationId` TEXT NOT NULL,
                        `serviceDateIso` TEXT NOT NULL,
                        `fetchedDateIso` TEXT NOT NULL,
                        `fetchedAtEpochMillis` INTEGER NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_daily_timetable_cache_serviceDateIso`
                    ON `daily_timetable_cache` (`serviceDateIso`)
                    """.trimIndent()
                )

                // 3. 新增長期票價快取表
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fare_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `operatorCode` TEXT NOT NULL,
                        `originStationId` TEXT NOT NULL,
                        `destinationStationId` TEXT NOT NULL,
                        `fetchedAtEpochMillis` INTEGER NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
