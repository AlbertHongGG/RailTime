package com.railtime.app.data.provider.thsr

import com.railtime.app.core.time.ClockProvider
import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.provider.TimetableProvider
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ThsrWebTimetableProvider @Inject constructor(
    private val apiService: ThsrApiService,
    private val mapper: ThsrTimetableMapper,
    private val clockProvider: ClockProvider
) : TimetableProvider {

    private val apiDateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")

    override val operator: RailOperator = RailOperator.THSR

    override fun getStations(): List<Station> = ThsrStationCatalog.stations

    override fun defaultOrigin(): Station = ThsrStationCatalog.defaultOrigin

    override fun defaultDestination(): Station = ThsrStationCatalog.defaultDestination

    override suspend fun fetchDailyTimetable(
        origin: Station,
        destination: Station,
        date: LocalDate
    ): Result<DailyTimetableData> {
        return try {
            val dateText = date.format(apiDateFormatter)
            val response = apiService.searchTimetable(
                searchType = "S",
                lang = "TW",
                startStation = origin.code,
                endStation = destination.code,
                outwardSearchDate = dateText,
                outwardSearchTime = "00:30",
                returnSearchDate = dateText,
                returnSearchTime = "23:30",
                discountType = ""
            )

            if (!response.success) {
                return Result.failure(
                    IllegalStateException(response.message?.takeIf { it.isNotBlank() } ?: "高鐵時刻表查詢失敗")
                )
            }

            Result.success(
                mapper.map(
                    response = response,
                    origin = origin,
                    destination = destination,
                    requestedDate = date,
                    fetchedAt = clockProvider.nowInstant()
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
