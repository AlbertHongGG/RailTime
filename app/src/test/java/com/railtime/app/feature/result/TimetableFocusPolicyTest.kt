package com.railtime.app.feature.result

import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class TimetableFocusPolicyTest {

    private val date = LocalDate.of(2026, 12, 25)
    private val taipei = Station(StationId.of(RailOperator.THSR, "TaiPei"), RailOperator.THSR, "TaiPei", "02", "台北", "Taipei", 2)
    private val tainan = Station(StationId.of(RailOperator.THSR, "TaiNan"), RailOperator.THSR, "TaiNan", "11", "台南", "Tainan", 11)

    private fun train(no: String, hour: Int, minute: Int): TrainService {
        val dep = LocalDateTime.of(date, LocalTime.of(hour, minute))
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
            stops = emptyList(),
            extras = TrainExtras.Thsr(nonReservedCar = "10-12", isNonReservedDesignated = false, discounts = emptyList(), note = "")
        )
    }

    private val sampleServices = listOf(
        train("0603", 6, 46),
        train("0615", 9, 21),
        train("0675", 19, 21),
        train("0157", 19, 31),
        train("0861", 22, 11)
    )

    @Test
    fun `today unlimited time scrolls directly to next upcoming train`() {
        val focus = TimetableFocusPolicy.resolveFocus(
            services = sampleServices,
            isToday = true,
            startTime = null,
            hideDeparted = false,
            referenceNow = LocalDateTime.of(date, LocalTime.of(19, 17))
        )
        assertEquals(2, focus.initialScrollIndex)
        assertEquals(2, focus.nextUpcomingIndex)
    }

    @Test
    fun `exact departure minute still counts as next upcoming train`() {
        val focus = TimetableFocusPolicy.resolveFocus(
            services = sampleServices,
            isToday = true,
            startTime = null,
            hideDeparted = false,
            referenceNow = LocalDateTime.of(date, LocalTime.of(19, 21))
        )
        assertEquals(2, focus.initialScrollIndex)
        assertEquals(2, focus.nextUpcomingIndex)
    }

    @Test
    fun `early morning before first train stays at index 0`() {
        val focus = TimetableFocusPolicy.resolveFocus(
            services = sampleServices,
            isToday = true,
            startTime = null,
            hideDeparted = false,
            referenceNow = LocalDateTime.of(date, LocalTime.of(5, 30))
        )
        assertEquals(0, focus.initialScrollIndex)
        assertEquals(0, focus.nextUpcomingIndex)
    }

    @Test
    fun `late night when all trains departed scrolls to last train`() {
        val focus = TimetableFocusPolicy.resolveFocus(
            services = sampleServices,
            isToday = true,
            startTime = null,
            hideDeparted = false,
            referenceNow = LocalDateTime.of(date, LocalTime.of(23, 40))
        )
        assertEquals(4, focus.initialScrollIndex)
        assertNull(focus.nextUpcomingIndex)
    }

    @Test
    fun `explicit start time keeps scroll at top while still highlighting next upcoming`() {
        val focus = TimetableFocusPolicy.resolveFocus(
            services = sampleServices,
            isToday = true,
            startTime = LocalTime.of(9, 15),
            hideDeparted = false,
            referenceNow = LocalDateTime.of(date, LocalTime.of(19, 17))
        )
        assertNull(focus.initialScrollIndex)
        assertEquals(2, focus.nextUpcomingIndex)
    }

    @Test
    fun `future date does not auto scroll or mark next upcoming`() {
        val focus = TimetableFocusPolicy.resolveFocus(
            services = sampleServices,
            isToday = false,
            startTime = null,
            hideDeparted = false,
            referenceNow = LocalDateTime.of(date.minusDays(1), LocalTime.of(19, 17))
        )
        assertNull(focus.initialScrollIndex)
        assertNull(focus.nextUpcomingIndex)
    }

    @Test
    fun `deep link highlight train takes priority for initial scroll`() {
        val focus = TimetableFocusPolicy.resolveFocus(
            services = sampleServices,
            isToday = true,
            startTime = null,
            hideDeparted = false,
            referenceNow = LocalDateTime.of(date, LocalTime.of(19, 17)),
            highlightTrainNumber = "0157"
        )
        assertEquals(3, focus.initialScrollIndex)
        assertEquals(2, focus.nextUpcomingIndex)
    }

    @Test
    fun `TrainCardUiModel preformats time, duration, departed and upcoming flags`() {
        val refNow = LocalDateTime.of(date, LocalTime.of(19, 17))
        val departedCard = TrainCardUiModel.from(
            train = sampleServices[1],
            isToday = true,
            referenceNow = refNow,
            isNextUpcoming = false
        )
        assertEquals("09:21", departedCard.departureTimeText)
        assertEquals("11:01", departedCard.arrivalTimeText)
        assertEquals("1時40分", departedCard.durationText)
        assertEquals(true, departedCard.isDeparted)
        assertEquals(false, departedCard.isNextUpcoming)

        val upcomingCard = TrainCardUiModel.from(
            train = sampleServices[2],
            isToday = true,
            referenceNow = refNow,
            isNextUpcoming = true
        )
        assertEquals("19:21", upcomingCard.departureTimeText)
        assertEquals(false, upcomingCard.isDeparted)
        assertEquals(true, upcomingCard.isNextUpcoming)
    }
}
