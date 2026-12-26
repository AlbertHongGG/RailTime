package com.railtime.app.data.local.cache

import com.railtime.app.data.local.db.DailyTimetableCacheEntity
import com.railtime.app.data.local.db.FareCacheDao
import com.railtime.app.data.local.db.FareCacheEntity
import com.railtime.app.data.local.db.TimetableCacheDao
import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

/**
 * 統一每日時刻表快取儲存層契約：
 * 由各 [com.railtime.app.domain.provider.TransitProvider] 自由組合使用，
 * 讓主 App 與桌面小工具共用同一份當日快取真相來源。
 */
interface LocalTimetableCacheStore {
    suspend fun get(
        operator: RailOperator,
        origin: Station,
        destination: Station,
        serviceDate: LocalDate,
        today: LocalDate,
        stationLookup: (StationId) -> Station?
    ): DailyTimetable?

    suspend fun put(
        timetable: DailyTimetable,
        today: LocalDate
    )

    suspend fun evictPastDates(today: LocalDate)
}

interface LocalFareCacheStore {
    suspend fun get(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        nowEpochMillis: Long,
        ttlMillis: Long
    ): List<FareOption>?

    suspend fun put(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        fares: List<FareOption>,
        nowEpochMillis: Long
    )
}

class RoomTimetableCacheStore(
    private val dao: TimetableCacheDao,
    private val json: Json
) : LocalTimetableCacheStore {

    override suspend fun get(
        operator: RailOperator,
        origin: Station,
        destination: Station,
        serviceDate: LocalDate,
        today: LocalDate,
        stationLookup: (StationId) -> Station?
    ): DailyTimetable? {
        val key = buildKey(operator, origin.id, destination.id, serviceDate)
        val entity = dao.getByKey(key) ?: return null
        // 僅當快取為「今日」抓取時有效；跨日後自動失效重抓一次以收錄隔夜異動與加班車
        if (entity.fetchedDateIso != today.toString()) return null

        val payload = runCatching {
            json.decodeFromString<CachedTimetablePayload>(entity.payloadJson)
        }.getOrNull() ?: return null

        return payload.toDomain(
            operator = operator,
            origin = origin,
            destination = destination,
            serviceDate = serviceDate,
            fetchedAtEpochMillis = entity.fetchedAtEpochMillis,
            stationLookup = stationLookup
        )
    }

    override suspend fun put(timetable: DailyTimetable, today: LocalDate) {
        val key = buildKey(
            timetable.operator,
            timetable.originStation.id,
            timetable.destinationStation.id,
            timetable.serviceDate
        )
        val payloadJson = json.encodeToString(timetable.toCachePayload())
        dao.upsert(
            DailyTimetableCacheEntity(
                cacheKey = key,
                operatorCode = timetable.operator.code,
                originStationId = timetable.originStation.id.raw,
                destinationStationId = timetable.destinationStation.id.raw,
                serviceDateIso = timetable.serviceDate.toString(),
                fetchedDateIso = today.toString(),
                fetchedAtEpochMillis = timetable.fetchedAtEpochMillis,
                payloadJson = payloadJson
            )
        )
    }

    override suspend fun evictPastDates(today: LocalDate) {
        dao.deleteExpiredBefore(today.toString())
    }

    companion object {
        fun buildKey(
            operator: RailOperator,
            originId: StationId,
            destinationId: StationId,
            serviceDate: LocalDate
        ): String = "${operator.code}|${originId.raw}|${destinationId.raw}|$serviceDate"
    }
}

class RoomFareCacheStore(
    private val dao: FareCacheDao,
    private val json: Json
) : LocalFareCacheStore {

    override suspend fun get(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        nowEpochMillis: Long,
        ttlMillis: Long
    ): List<FareOption>? {
        val key = buildKey(operator, originId, destinationId)
        val entity = dao.getByKey(key) ?: return null
        if (nowEpochMillis - entity.fetchedAtEpochMillis > ttlMillis) return null

        return runCatching {
            json.decodeFromString<List<CachedFareOption>>(entity.payloadJson).map { it.toDomain() }
        }.getOrNull()
    }

    override suspend fun put(
        operator: RailOperator,
        originId: StationId,
        destinationId: StationId,
        fares: List<FareOption>,
        nowEpochMillis: Long
    ) {
        if (fares.isEmpty()) return
        val key = buildKey(operator, originId, destinationId)
        val payloadJson = json.encodeToString(fares.map { it.toCached() })
        dao.upsert(
            FareCacheEntity(
                cacheKey = key,
                operatorCode = operator.code,
                originStationId = originId.raw,
                destinationStationId = destinationId.raw,
                fetchedAtEpochMillis = nowEpochMillis,
                payloadJson = payloadJson
            )
        )
    }

    companion object {
        fun buildKey(
            operator: RailOperator,
            originId: StationId,
            destinationId: StationId
        ): String = "${operator.code}|${originId.raw}|${destinationId.raw}"
    }
}
