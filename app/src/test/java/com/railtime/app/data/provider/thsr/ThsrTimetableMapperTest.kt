package com.railtime.app.data.provider.thsr

import com.railtime.app.domain.model.StopSegmentRole
import com.railtime.app.domain.model.TrainExtras
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ThsrTimetableMapperTest {

    private val mapper = ThsrTimetableMapper()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false }

    @Test
    fun `maps southbound train, cross-night filtering, stops roles, discounts and fares accurately`() {
        val sampleJson = """
            {
              "success": true,
              "message": "",
              "data": {
                "DepartureTable": {
                  "TrainItem": [
                    {
                      "TrainNumber": "1269",
                      "DepartureDate": "12/24",
                      "DepartureTime": "22:30",
                      "DestinationTime": "23:59",
                      "Duration": "01:29",
                      "NonReservedCar": "10-12",
                      "IsNonReservedDesignated": false,
                      "Discount": [],
                      "Note": "",
                      "StationInfo": [],
                      "IsCrossNight": true,
                      "RunDate": "2026/12/24",
                      "DepartureTime_Order": "22:30",
                      "DestinationTime_Order": "23:59"
                    },
                    {
                      "TrainNumber": "0803",
                      "DepartureDate": "",
                      "DepartureTime": "06:26",
                      "DestinationTime": "08:26",
                      "Duration": "02:00",
                      "NonReservedCar": "8-12",
                      "IsNonReservedDesignated": false,
                      "Discount": [
                        {
                          "Id": "d1",
                          "Name": "大學生",
                          "Value": "75折",
                          "Color": "#2977b1",
                          "Discount": "75"
                        }
                      ],
                      "Note": "",
                      "StationInfo": [
                        {"StationNo":"01","StationName":"南港","DepartureTime":"06:15","Show":true,"ColorClass":"orange"},
                        {"StationNo":"02","StationName":"台北","DepartureTime":"06:26","Show":true,"ColorClass":"purple"},
                        {"StationNo":"03","StationName":"板橋","DepartureTime":"06:34","Show":true,"ColorClass":"dark_green"},
                        {"StationNo":"04","StationName":"桃園","DepartureTime":"","Show":false,"ColorClass":"light_green"},
                        {"StationNo":"07","StationName":"台中","DepartureTime":"07:20","Show":true,"ColorClass":"pink"},
                        {"StationNo":"11","StationName":"台南","DepartureTime":"08:26","Show":true,"ColorClass":"brown"},
                        {"StationNo":"12","StationName":"左營","DepartureTime":"08:40","Show":true,"ColorClass":"blue"}
                      ],
                      "IsCrossNight": false,
                      "RunDate": "2026/12/25",
                      "DepartureTime_Order": "06:26",
                      "DestinationTime_Order": "08:26"
                    }
                  ]
                },
                "PriceTable": {
                  "Coach": ["${'$'}1350", "${'$'}675"],
                  "Business": ["${'$'}2230", "${'$'}1115"],
                  "Unreserved": ["${'$'}1305", "${'$'}650"]
                }
              }
            }
        """.trimIndent()

        val dto = json.decodeFromString<ThsrSearchResponseDto>(sampleJson)
        val origin = ThsrStationCatalog.findByCode("TaiPei")!!
        val destination = ThsrStationCatalog.findByCode("TaiNan")!!
        val date = LocalDate.of(2026, 12, 25)

        val result = mapper.map(dto, origin, destination, date, Instant.parse("2026-12-25T00:00:00Z"))

        // Train 1269 departed on 12/24 22:30 -> excluded from 12/25 schedule
        assertEquals(1, result.services.size)
        val train = result.services.first()
        assertEquals("0803", train.trainNumber)
        assertEquals(LocalDateTime.of(2026, 12, 25, 6, 26), train.departureDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 25, 8, 26), train.arrivalDateTime)
        assertEquals(120L, train.duration.toMinutes())
        assertFalse(train.isCrossNight)

        // Verify stop roles
        assertEquals(StopSegmentRole.BEFORE_BOARDING, train.stops[0].segmentRole) // 南港
        assertEquals(StopSegmentRole.BOARDING, train.stops[1].segmentRole)        // 台北
        assertEquals(StopSegmentRole.IN_JOURNEY, train.stops[2].segmentRole)      // 板橋
        assertFalse(train.stops[3].isStopping)                                     // 桃園 (pass-through)
        assertEquals(StopSegmentRole.ALIGHTING, train.stops[5].segmentRole)       // 台南
        assertEquals(StopSegmentRole.AFTER_ALIGHTING, train.stops[6].segmentRole) // 左營
        assertEquals(2, train.intermediateStoppingStops.size)                      // 板橋 + 台中

        val extras = train.extras as TrainExtras.Thsr
        assertEquals("8-12", extras.nonReservedCar)
        assertEquals(1, extras.discounts.size)
        assertEquals("大學生", extras.discounts.first().name)

        // Verify parsed fares
        assertEquals(3, result.fares.size)
        assertEquals(1350, result.fares[0].fullPrice)
        assertEquals(675, result.fares[0].concessionPrice)
        assertEquals(2230, result.fares[1].fullPrice)
        assertEquals(1305, result.fares[2].fullPrice)
    }

    @Test
    fun `retains post-midnight boarding train using DepartureTime_Order 24xx and orders northbound stops`() {
        val sampleJson = """
            {
              "success": true,
              "data": {
                "DepartureTable": {
                  "TrainItem": [
                    {
                      "TrainNumber": "1269",
                      "DepartureTime": "00:01",
                      "DestinationTime": "00:15",
                      "Duration": "00:14",
                      "IsCrossNight": true,
                      "RunDate": "2026/12/24",
                      "DepartureTime_Order": "24:01",
                      "DestinationTime_Order": "24:15",
                      "StationInfo": [
                        {"StationNo":"01","StationName":"南港","DepartureTime":"22:20","Show":true},
                        {"StationNo":"11","StationName":"台南","DepartureTime":"00:01","Show":true},
                        {"StationNo":"12","StationName":"左營","DepartureTime":"00:15","Show":true}
                      ]
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val dto = json.decodeFromString<ThsrSearchResponseDto>(sampleJson)
        val tainan = ThsrStationCatalog.findByCode("TaiNan")!!
        val zuoying = ThsrStationCatalog.findByCode("ZuoYing")!!
        val result = mapper.map(dto, tainan, zuoying, LocalDate.of(2026, 12, 25), Instant.EPOCH)

        assertEquals(1, result.services.size)
        val train = result.services.first()
        assertEquals(LocalDateTime.of(2026, 12, 25, 0, 1), train.departureDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 25, 0, 15), train.arrivalDateTime)

        // Test northbound reverse stop ordering
        val northboundResult = mapper.map(
            response = dto,
            origin = zuoying,
            destination = tainan,
            requestedDate = LocalDate.of(2026, 12, 25),
            fetchedAt = Instant.EPOCH
        )
        val nbStops = northboundResult.services.first().stops
        assertEquals("左營", nbStops[0].station.nameZh)
        assertEquals(StopSegmentRole.BOARDING, nbStops[0].segmentRole)
        assertEquals("台南", nbStops[1].station.nameZh)
        assertEquals(StopSegmentRole.ALIGHTING, nbStops[1].segmentRole)
        assertEquals("南港", nbStops[2].station.nameZh)
        assertEquals(StopSegmentRole.AFTER_ALIGHTING, nbStops[2].segmentRole)
        assertTrue(nbStops[1].departureTime == LocalTime.of(0, 1))
    }
}
