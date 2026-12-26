package com.railtime.app.data.provider.thsr

import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.StopSegmentRole
import com.railtime.app.domain.model.StopTime
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import com.railtime.app.domain.provider.FilterContext
import com.railtime.app.domain.provider.TransitFilterCriteria
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ThsrFilterPolicyTest {

    private val policy = ThsrFilterPolicy()
    private val taipei = ThsrStationCatalog.findByCode("TaiPei")!!
    private val taichung = ThsrStationCatalog.findByCode("TaiZhong")!!
    private val tainan = ThsrStationCatalog.findByCode("TaiNan")!!
    private val date = LocalDate.of(2026, 12, 26)

    private fun train(no: String, hour: Int, direct: Boolean): TrainService {
        val dep = LocalDateTime.of(date, LocalTime.of(hour, 0))
        val stops = buildList {
            add(StopTime(taipei, null, dep.toLocalTime(), true, StopSegmentRole.BOARDING))
            if (!direct) {
                add(StopTime(taichung, null, dep.toLocalTime().plusMinutes(50), true, StopSegmentRole.IN_JOURNEY))
            }
            add(StopTime(tainan, null, dep.toLocalTime().plusMinutes(100), true, StopSegmentRole.ALIGHTING))
        }
        return TrainService(
            operator = RailOperator.THSR,
            trainNumber = no,
            serviceDate = date,
            departureDateTime = dep,
            arrivalDateTime = dep.plusMinutes(100),
            duration = Duration.ofMinutes(100),
            isCrossNight = false,
            originStation = taipei,
            destinationStation = tainan,
            stops = stops,
            extras = TrainExtras.Thsr("10-12", false, "")
        )
    }

    @Test
    fun `hides departed and filters direct trains according to criteria`() {
        val services = listOf(
            train("0801", 8, direct = false),
            train("0105", 11, direct = true),
            train("0805", 12, direct = false)
        )
        val ctx = FilterContext(
            serviceDate = date,
            isToday = true,
            startTime = null,
            referenceNow = LocalDateTime.of(date, LocalTime.of(10, 0))
        )

        val onlyUpcoming = policy.apply(
            services,
            TransitFilterCriteria(toggles = mapOf(ThsrFilterPolicy.KEY_HIDE_DEPARTED to true)),
            ctx
        )
        assertEquals(listOf("0105", "0805"), onlyUpcoming.map { it.trainNumber })

        val onlyDirect = policy.apply(
            services,
            TransitFilterCriteria(
                toggles = mapOf(
                    ThsrFilterPolicy.KEY_HIDE_DEPARTED to true,
                    ThsrFilterPolicy.KEY_ONLY_DIRECT to true
                )
            ),
            ctx
        )
        assertEquals(listOf("0105"), onlyDirect.map { it.trainNumber })
    }
}
