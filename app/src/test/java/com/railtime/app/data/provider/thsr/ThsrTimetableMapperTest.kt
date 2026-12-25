package com.railtime.app.data.provider.thsr

import com.railtime.app.domain.model.FareCabin
import com.railtime.app.domain.model.StopSegmentRole
import com.railtime.app.domain.model.TrainExtras
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ThsrTimetableMapperTest {

    private val mapper = ThsrTimetableMapper()

    @Test
    fun `maps southbound trains, excludes previous-day departed cross-night train, and parses typed fares`() {
        val origin = ThsrStationCatalog.findByCode("TaiPei")!!
        val dest = ThsrStationCatalog.findByCode("TaiNan")!!
        val requestedDate = LocalDate.of(2026, 12, 25)

        val response = ThsrSearchResponseDto(
            success = true,
            data = ThsrSearchDataDto(
                departureTable = ThsrDepartureTableDto(
                    trainItems = listOf(
                        ThsrTrainItemDto(
                            trainNumber = "1269",
                            departureDate = "12/24",
                            departureTime = "22:30",
                            destinationTime = "23:59",
                            duration = "01:29",
                            nonReservedCar = "10-12",
                            isCrossNight = true,
                            runDate = "2026/12/24",
                            departureTimeOrder = "22:30",
                            destinationTimeOrder = "23:59"
                        ),
                        ThsrTrainItemDto(
                            trainNumber = "0803",
                            departureTime = "06:26",
                            destinationTime = "08:26",
                            duration = "02:00",
                            nonReservedCar = "8-12",
                            discounts = listOf(
                                ThsrDiscountDto("d1", "大學生", "75折", "#2977b1", "75")
                            ),
                            isCrossNight = false,
                            runDate = "2026/12/25",
                            departureTimeOrder = "06:26",
                            destinationTimeOrder = "08:26",
                            stationInfo = listOf(
                                ThsrStationInfoDto("01", "南港", "06:15", true, "orange"),
                                ThsrStationInfoDto("02", "台北", "06:26", true, "purple"),
                                ThsrStationInfoDto("03", "板橋", "06:34", true, "dark_green"),
                                ThsrStationInfoDto("04", "桃園", "", false, "light_green"),
                                ThsrStationInfoDto("07", "台中", "07:20", true, "pink"),
                                ThsrStationInfoDto("11", "台南", "08:26", true, "brown"),
                                ThsrStationInfoDto("12", "左營", "08:40", true, "blue")
                            )
                        )
                    )
                ),
                priceTable = ThsrPriceTableDto(
                    coach = listOf("\$1350", "\$675"),
                    business = listOf("\$2,230", "\$1,115"),
                    unreserved = listOf("\$1305", "\$650")
                )
            )
        )

        val result = mapper.map(response, origin, dest, requestedDate)

        assertEquals(1, result.services.size)
        val train = result.services.first()
        assertEquals("0803", train.trainNumber)
        assertEquals(LocalDateTime.of(2026, 12, 25, 6, 26), train.departureDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 25, 8, 26), train.arrivalDateTime)

        val rolesByCode = train.stops.associate { it.station.code to it.segmentRole }
        assertEquals(StopSegmentRole.BEFORE_BOARDING, rolesByCode["NanGang"])
        assertEquals(StopSegmentRole.BOARDING, rolesByCode["TaiPei"])
        assertEquals(StopSegmentRole.ALIGHTING, rolesByCode["TaiNan"])
        assertEquals(StopSegmentRole.AFTER_ALIGHTING, rolesByCode["ZuoYing"])
        assertEquals(listOf("板橋", "台中"), train.intermediateStoppingStops.map { it.station.nameZh })

        val extras = train.extras as TrainExtras.Thsr
        assertEquals("8-12", extras.nonReservedCar)
        assertEquals("75折", extras.discounts.first().valueLabel)

        assertEquals(3, result.fares.size)
        assertEquals(FareCabin.STANDARD, result.fares[0].cabin)
        assertEquals(1350, result.fares[0].fullPrice)
        assertEquals(FareCabin.BUSINESS, result.fares[1].cabin)
        assertEquals(2230, result.fares[1].fullPrice)
        assertEquals(FareCabin.UNRESERVED, result.fares[2].cabin)
        assertEquals(1305, result.fares[2].fullPrice)
    }

    @Test
    fun `normalizes northbound stop sequence descending from Zuoying to Nangang`() {
        val origin = ThsrStationCatalog.findByCode("TaiNan")!!
        val dest = ThsrStationCatalog.findByCode("TaiPei")!!
        val requestedDate = LocalDate.of(2026, 12, 25)

        val response = ThsrSearchResponseDto(
            success = true,
            data = ThsrSearchDataDto(
                departureTable = ThsrDepartureTableDto(
                    trainItems = listOf(
                        ThsrTrainItemDto(
                            trainNumber = "0802",
                            departureTime = "07:00",
                            destinationTime = "08:45",
                            duration = "01:45",
                            runDate = "2026/12/25",
                            stationInfo = listOf(
                                ThsrStationInfoDto("01", "南港", "08:55", true),
                                ThsrStationInfoDto("02", "台北", "08:45", true),
                                ThsrStationInfoDto("07", "台中", "07:50", true),
                                ThsrStationInfoDto("11", "台南", "07:00", true),
                                ThsrStationInfoDto("12", "左營", "06:45", true)
                            )
                        )
                    )
                )
            )
        )

        val result = mapper.map(response, origin, dest, requestedDate)
        val stops = result.services.first().stops
        assertEquals(listOf("左營", "台南", "台中", "台北", "南港"), stops.map { it.station.nameZh })
        assertEquals(StopSegmentRole.BOARDING, stops[1].segmentRole)
        assertEquals(StopSegmentRole.ALIGHTING, stops[3].segmentRole)
    }
}
