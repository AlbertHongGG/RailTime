package com.railtime.app.data.repository

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.data.local.cache.TimetableCacheSerializer
import com.railtime.app.data.local.db.ApiLogDao
import com.railtime.app.data.local.db.ApiLogEntity
import com.railtime.app.data.local.db.FavoriteRouteDao
import com.railtime.app.data.local.db.FavoriteRouteEntity
import com.railtime.app.data.local.db.TimetableCacheDao
import com.railtime.app.data.local.db.TimetableCacheEntity
import com.railtime.app.data.local.db.WidgetConfigDao
import com.railtime.app.data.local.db.WidgetConfigEntity
import com.railtime.app.domain.model.ApiLogEntry
import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.FavoriteRoute
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.WidgetConfig
import com.railtime.app.domain.model.WidgetThemeStyle
import com.railtime.app.domain.provider.TimetableProviderRegistry
import com.railtime.app.domain.repository.ApiLogRepository
import com.railtime.app.domain.repository.CacheStats
import com.railtime.app.domain.repository.FavoriteRouteRepository
import com.railtime.app.domain.repository.TimetableRepository
import com.railtime.app.domain.repository.WidgetConfigRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 統一時刻表倉儲：
 * - 以 `(operator, origin, destination, date)` 建立 Room 每日快取（TTL 6 小時）。
 * - 網路失敗時優雅降級至既有本地快取，確保通勤查詢與桌面小工具高度穩定。
 */
@Singleton
class TimetableRepositoryImpl @Inject constructor(
    private val registry: TimetableProviderRegistry,
    private val cacheDao: TimetableCacheDao,
    private val cacheSerializer: TimetableCacheSerializer,
    private val clockProvider: ClockProvider
) : TimetableRepository {

    companion object {
        private val CACHE_TTL: Duration = Duration.ofHours(6)
    }

    override suspend fun getDailyTimetable(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        date: LocalDate,
        forceRefresh: Boolean
    ): Result<DailyTimetableData> {
        val provider = registry.getProvider(operator)
        val origin = registry.findStation(originId)
            ?: return Result.failure(IllegalArgumentException("找不到起站: ${originId.raw}"))
        val destination = registry.findStation(destinationId)
            ?: return Result.failure(IllegalArgumentException("找不到迄站: ${destinationId.raw}"))

        val cacheKey = "${operator.code}|${origin.id.raw}|${destination.id.raw}|$date"
        val now = clockProvider.nowInstant()

        val cachedData = cacheDao.getByKey(cacheKey)?.let { entity ->
            cacheSerializer.decode(
                rawJson = entity.payloadJson,
                origin = origin,
                destination = destination,
                stationLookup = { registry.findStation(it) },
                fetchedAt = Instant.ofEpochMilli(entity.fetchedAtEpochMillis)
            )
        }

        if (!forceRefresh && cachedData != null) {
            val age = Duration.between(cachedData.fetchedAt, now)
            if (!age.isNegative && age < CACHE_TTL) {
                return Result.success(cachedData)
            }
        }

        return provider.fetchDailyTimetable(origin, destination, date).fold(
            onSuccess = { fresh ->
                cacheDao.upsert(
                    TimetableCacheEntity(
                        cacheKey = cacheKey,
                        operatorCode = operator.code,
                        originStationId = origin.id.raw,
                        destinationStationId = destination.id.raw,
                        serviceDateIso = date.toString(),
                        payloadJson = cacheSerializer.encode(fresh),
                        fetchedAtEpochMillis = fresh.fetchedAt.toEpochMilli()
                    )
                )
                cacheDao.deleteExpiredBefore(clockProvider.today().minusDays(2).toString())
                Result.success(fresh)
            },
            onFailure = { error ->
                if (cachedData != null) {
                    Result.success(cachedData)
                } else {
                    Result.failure(error)
                }
            }
        )
    }

    override suspend fun getCacheStats(): CacheStats = CacheStats(
        entryCount = cacheDao.count(),
        totalBytes = cacheDao.totalPayloadBytes()
    )

    override suspend fun clearCache() = cacheDao.clearAll()
}

@Singleton
class FavoriteRouteRepositoryImpl @Inject constructor(
    private val dao: FavoriteRouteDao,
    private val clockProvider: ClockProvider
) : FavoriteRouteRepository {

    override fun observeFavorites(): Flow<List<FavoriteRoute>> = dao.observeAll().map { entities ->
        entities.map {
            FavoriteRoute(
                id = it.id,
                operator = RailOperator.fromCode(it.operatorCode),
                originStationId = StationId(it.originStationId),
                destinationStationId = StationId(it.destinationStationId),
                createdAtEpochMillis = it.createdAtEpochMillis
            )
        }
    }

    override suspend fun addFavorite(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId
    ) {
        dao.insert(
            FavoriteRouteEntity(
                operatorCode = operator.code,
                originStationId = originId.raw,
                destinationStationId = destinationId.raw,
                createdAtEpochMillis = clockProvider.nowInstant().toEpochMilli()
            )
        )
    }

    override suspend fun removeFavorite(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId
    ) {
        dao.deleteByRoute(operator.code, originId.raw, destinationId.raw)
    }

    override suspend fun removeFavoriteById(id: Long) = dao.deleteById(id)
}

@Singleton
class WidgetConfigRepositoryImpl @Inject constructor(
    private val dao: WidgetConfigDao
) : WidgetConfigRepository {

    override fun observeAll(): Flow<List<WidgetConfig>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getAll(): List<WidgetConfig> =
        dao.getAll().map { it.toDomain() }

    override suspend fun getByWidgetId(appWidgetId: Int): WidgetConfig? =
        dao.getById(appWidgetId)?.toDomain()

    override suspend fun upsert(config: WidgetConfig) {
        dao.upsert(
            WidgetConfigEntity(
                appWidgetId = config.appWidgetId,
                operatorCode = config.operator.code,
                originStationId = config.originStationId.raw,
                destinationStationId = config.destinationStationId.raw,
                displayCount = config.displayCount.coerceIn(2, 6),
                themeStyleName = config.themeStyle.name,
                showNonReservedCar = config.showNonReservedCar,
                customTitle = config.customTitle?.takeIf { it.isNotBlank() }
            )
        )
    }

    override suspend fun deleteByWidgetId(appWidgetId: Int) = dao.deleteById(appWidgetId)

    override suspend fun deleteNotIn(activeIds: Set<Int>) {
        if (activeIds.isEmpty()) {
            dao.deleteAll()
        } else {
            dao.deleteNotIn(activeIds.toList())
        }
    }

    private fun WidgetConfigEntity.toDomain() = WidgetConfig(
        appWidgetId = appWidgetId,
        operator = RailOperator.fromCode(operatorCode),
        originStationId = StationId(originStationId),
        destinationStationId = StationId(destinationStationId),
        displayCount = displayCount,
        themeStyle = WidgetThemeStyle.fromName(themeStyleName),
        showNonReservedCar = showNonReservedCar,
        customTitle = customTitle
    )
}

@Singleton
class ApiLogRepositoryImpl @Inject constructor(
    private val dao: ApiLogDao
) : ApiLogRepository {

    override fun observeLogs(): Flow<List<ApiLogEntry>> = dao.observeLatest().map { list ->
        list.map {
            ApiLogEntry(
                id = it.id,
                timestampMillis = it.timestampMillis,
                method = it.method,
                url = it.url,
                statusCode = it.statusCode,
                durationMs = it.durationMs,
                requestSummary = it.requestSummary,
                responseSummary = it.responseSummary,
                isSuccess = it.isSuccess
            )
        }
    }

    override suspend fun record(entry: ApiLogEntry) {
        dao.insert(
            ApiLogEntity(
                timestampMillis = entry.timestampMillis,
                method = entry.method,
                url = entry.url,
                statusCode = entry.statusCode,
                durationMs = entry.durationMs,
                requestSummary = entry.requestSummary,
                responseSummary = entry.responseSummary,
                isSuccess = entry.isSuccess
            )
        )
        dao.trimOldLogs()
    }

    override suspend fun clearAll() = dao.clearAll()
}
