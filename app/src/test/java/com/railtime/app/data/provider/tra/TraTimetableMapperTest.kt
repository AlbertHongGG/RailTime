package com.railtime.app.data.provider.tra

import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.StopSegmentRole
import com.railtime.app.domain.model.TraTrainCategory
import com.railtime.app.domain.model.TraTripLine
import com.railtime.app.domain.model.TrainExtras
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class TraTimetableMapperTest {

    private val mapper = TraTimetableMapper()

    private fun station(code: String, name: String) = Station(
        id = StationId.of(RailOperator.TRA, code),
        operator = RailOperator.TRA,
        code = code,
        stationNo = code,
        nameZh = name,
        nameEn = code,
        sortOrder = 0
    )

    private val taipei = station("1000", "台北")
    private val banqiao = station("1020", "板橋")
    private val taichung = station("3300", "台中")
    private val kaohsiung = station("4400", "高雄")
    private val pingtung = station("5000", "屏東")

    @Test
    fun `sorts trains by departure time, handles cross-night, and formats clean primary badge`() {
        val date = LocalDate.of(2026, 12, 26)
        val response = TdxTraDailyTimetableResponseDto(
            trainTimetables = listOf(
                TdxTraTrainTimetableDto(
                    trainInfo = TdxTraTrainInfoDto(
                        trainNo = "281",
                        trainTypeCode = "3",
                        trainTypeName = TdxLocalizedNameDto("自強(推拉式自強號且無自行車車廂)"),
                        tripLine = 1,
                        extraTrainFlag = 1,
                        suspendedFlag = 0
                    ),
                    stopTimes = listOf(
                        TdxTraStopTimeDto(1, "1000", TdxLocalizedNameDto("臺北"), "19:30", "19:30"),
                        TdxTraStopTimeDto(2, "4400", TdxLocalizedNameDto("高雄"), "00:21", "00:25")
                    )
                ),
                TdxTraTrainTimetableDto(
                    trainInfo = TdxTraTrainInfoDto(
                        trainNo = "111",
                        trainTypeCode = "11",
                        trainTypeName = TdxLocalizedNameDto("自強(3000)(EMU3000 型電車)"),
                        tripLine = 1,
                        extraTrainFlag = 0,
                        suspendedFlag = 0
                    ),
                    stopTimes = listOf(
                        TdxTraStopTimeDto(1, "1000", TdxLocalizedNameDto("臺北"), "08:00", "08:00"),
                        TdxTraStopTimeDto(2, "4400", TdxLocalizedNameDto("高雄"), "12:04", "12:06")
                    )
                )
            )
        )

        val mapped = mapper.mapDailyTimetable(response, taipei, kaohsiung, date)
        assertEquals(listOf("111", "281"), mapped.services.map { it.trainNumber })

        val train111 = mapped.services[0]
        val ex111 = train111.extras as TrainExtras.Tra
        assertEquals(TraTrainCategory.EMU3000, ex111.category)
        assertEquals(TraTripLine.MOUNTAIN, ex111.tripLine)
        assertEquals("山線 · 新自強 111", ex111.primaryBadge(RailOperator.TRA, "111"))
        assertEquals(null, ex111.secondaryBadge)

        val train281 = mapped.services[1]
        assertTrue(train281.isCrossNight)
        assertEquals(LocalDateTime.of(2026, 12, 27, 0, 21), train281.arrivalDateTime)
        assertEquals("加開", train281.extras.secondaryBadge)
    }

    @Test
    fun `maps full stop detail with boarding and alighting segment roles`() {
        val date = LocalDate.of(2026, 12, 26)
        val od = mapper.mapDailyTimetable(
            TdxTraDailyTimetableResponseDto(
                listOf(
                    TdxTraTrainTimetableDto(
                        trainInfo = TdxTraTrainInfoDto(trainNo = "111", trainTypeCode = "11", tripLine = 1),
                        stopTimes = listOf(
                            TdxTraStopTimeDto(1, "1020", TdxLocalizedNameDto("板橋"), "08:09", "08:10"),
                            TdxTraStopTimeDto(2, "4400", TdxLocalizedNameDto("高雄"), "12:04", "12:06")
                        )
                    )
                )
            ),
            origin = banqiao,
            destination = kaohsiung,
            requestedDate = date
        ).services.first()

        val detailResp = TdxTraDailyTimetableResponseDto(
            listOf(
                TdxTraTrainTimetableDto(
                    trainInfo = TdxTraTrainInfoDto(trainNo = "111"),
                    stopTimes = listOf(
                        TdxTraStopTimeDto(1, "1000", TdxLocalizedNameDto("臺北"), "08:00", "08:00"),
                        TdxTraStopTimeDto(2, "1020", TdxLocalizedNameDto("板橋"), "08:09", "08:10"),
                        TdxTraStopTimeDto(3, "3300", TdxLocalizedNameDto("臺中"), "10:00", "10:02"),
                        TdxTraStopTimeDto(4, "4400", TdxLocalizedNameDto("高雄"), "12:04", "12:06"),
                        TdxTraStopTimeDto(5, "5000", TdxLocalizedNameDto("屏東"), "12:25", "12:25")
                    )
                )
            )
        )
        val lookup = mapOf("1000" to taipei, "1020" to banqiao, "3300" to taichung, "4400" to kaohsiung, "5000" to pingtung)
        val detail = mapper.mapTrainDetail(od, detailResp) { lookup[it] }

        assertEquals(5, detail.stops.size)
        assertEquals(
            listOf(
                StopSegmentRole.BEFORE_BOARDING,
                StopSegmentRole.BOARDING,
                StopSegmentRole.IN_JOURNEY,
                StopSegmentRole.ALIGHTING,
                StopSegmentRole.AFTER_ALIGHTING
            ),
            detail.stops.map { it.segmentRole }
        )
    }

    @Test
    fun `deduplicates ODFare entries into 3 clean passenger tiers`() {
        val resp = TdxTraOdFareResponseDto(
            odFares = listOf(
                TdxTraOdFareDto(
                    trainType = 11,
                    fares = listOf(
                        TdxTraFareItemDto(ticketType = 1, fareClass = 1, cabinClass = 1, price = 994),
                        TdxTraFareItemDto(ticketType = 1, fareClass = 4, cabinClass = 1, price = 497)
                    )
                ),
                TdxTraOdFareDto(
                    trainType = 3,
                    fares = listOf(
                        TdxTraFareItemDto(ticketType = 1, fareClass = 1, cabinClass = 1, price = 994),
                        TdxTraFareItemDto(ticketType = 1, fareClass = 4, cabinClass = 1, price = 497)
                    )
                ),
                TdxTraOdFareDto(
                    trainType = 4,
                    fares = listOf(
                        TdxTraFareItemDto(ticketType = 1, fareClass = 1, cabinClass = 1, price = 766),
                        TdxTraFareItemDto(ticketType = 1, fareClass = 4, cabinClass = 1, price = 383)
                    )
                ),
                TdxTraOdFareDto(
                    trainType = 6,
                    fares = listOf(
                        TdxTraFareItemDto(ticketType = 1, fareClass = 1, cabinClass = 1, price = 639),
                        TdxTraFareItemDto(ticketType = 1, fareClass = 4, cabinClass = 1, price = 320)
                    )
                )
            )
        )

        val fares = mapper.mapFares(resp)
        assertEquals(3, fares.size)
        assertEquals(listOf("自強", "莒光", "區間"), fares.map { it.shortName })
        assertEquals(listOf(994, 766, 639), fares.map { it.fullPrice })
    }
}
