package com.railtime.app.domain.provider

import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 各軌道運具（高鐵／未來台鐵）統一實作的時刻表提供者契約。
 */
interface TimetableProvider {
    val operator: RailOperator
    fun getStations(): List<Station>
    fun defaultOrigin(): Station
    fun defaultDestination(): Station
    suspend fun fetchDailyTimetable(
        origin: Station,
        destination: Station,
        date: LocalDate
    ): Result<DailyTimetableData>
}

/**
 * 運具提供者註冊中心（由 Hilt @IntoMap 注入），隔離上層與特定運具實作。
 */
@Singleton
class TimetableProviderRegistry @Inject constructor(
    private val providers: Map<RailOperator, @JvmSuppressWildcards TimetableProvider>
) {
    val availableOperators: List<RailOperator>
        get() = RailOperator.entries.filter { it in providers }

    fun getProvider(operator: RailOperator): TimetableProvider =
        providers[operator] ?: error("No TimetableProvider registered for operator: $operator")

    fun getStations(operator: RailOperator): List<Station> = getProvider(operator).getStations()

    fun findStation(stationId: StationId): Station? {
        val op = RailOperator.fromCode(stationId.operatorCode)
        return providers[op]?.getStations()?.firstOrNull { it.id == stationId }
    }
}
