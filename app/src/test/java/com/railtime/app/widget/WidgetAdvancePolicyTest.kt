package com.railtime.app.widget

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class WidgetAdvancePolicyTest {

    private val date = LocalDate.of(2026, 12, 25)
    private val zoneId = ZoneId.of("Asia/Taipei")

    private fun item(no: String, hour: Int, minute: Int): WidgetTrainItem {
        val dep = LocalDateTime.of(date, LocalTime.of(hour, minute))
        return WidgetTrainItem(
            trainNumber = no,
            departureIso = dep.toString(),
            arrivalIso = dep.plusMinutes(100).toString(),
            durationMinutes = 100L,
            secondaryBadge = "自由 10-12"
        )
    }

    private val sampleTrains = listOf(
        item("0603", 6, 46),
        item("0675", 19, 21),
        item("0157", 19, 31),
        item("0861", 21, 11),
        item("1691", 21, 21),
        item("0693", 21, 41),
        item("0333", 21, 56)
    )

    @Test
    fun `filterUpcoming respects displayCount of 4 and 5 without 3-row cap`() {
        val now = LocalDateTime.of(date, LocalTime.of(19, 10))
        val top4 = WidgetAdvancePolicy.filterUpcoming(sampleTrains, now, displayCount = 4)
        val top5 = WidgetAdvancePolicy.filterUpcoming(sampleTrains, now, displayCount = 5)

        assertEquals(listOf("0675", "0157", "0861", "1691"), top4.map { it.trainNumber })
        assertEquals(listOf("0675", "0157", "0861", "1691", "0693"), top5.map { it.trainNumber })
    }

    @Test
    fun `computeNextAdvanceEpochMillis schedules first upcoming departure plus one minute`() {
        val now = LocalDateTime.of(date, LocalTime.of(19, 10))
        val triggerMs = WidgetAdvancePolicy.computeNextAdvanceEpochMillis(sampleTrains, now, zoneId)
        val expectedMs = LocalDateTime.of(date, LocalTime.of(19, 22)).atZone(zoneId).toInstant().toEpochMilli()
        assertEquals(expectedMs, triggerMs)
    }

    @Test
    fun `computeNextAdvanceEpochMillis schedules next day 00_05 when all trains departed`() {
        val now = LocalDateTime.of(date, LocalTime.of(23, 30))
        val triggerMs = WidgetAdvancePolicy.computeNextAdvanceEpochMillis(sampleTrains, now, zoneId)
        val expectedMs = LocalDateTime.of(date.plusDays(1), LocalTime.of(0, 5)).atZone(zoneId).toInstant().toEpochMilli()
        assertEquals(expectedMs, triggerMs)
    }
}
