package com.railtime.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WidgetScheduleStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `write read delete and orphan cleanup work cleanly`() {
        val store = WidgetScheduleStore(tempFolder.newFolder("widget_schedules"))
        val cache1 = WidgetScheduleCache(
            appWidgetId = 101,
            operatorCode = "THSR",
            originStationId = "THSR:TaiPei",
            destinationStationId = "THSR:TaiNan",
            serviceDateIso = "2026-12-25",
            trains = listOf(
                WidgetTrainItem(
                    trainNumber = "0693",
                    departureIso = "2026-12-25T21:41",
                    arrivalIso = "2026-12-25T23:26",
                    durationMinutes = 105L,
                    nonReservedCar = "9-12"
                )
            )
        )
        val cache2 = cache1.copy(appWidgetId = 202)

        store.write(cache1)
        store.write(cache2)

        val loaded = store.read(101)
        assertNotNull(loaded)
        assertEquals("2026-12-25", loaded?.serviceDateIso)
        assertTrue(loaded?.matchesRoute("THSR", "THSR:TaiPei", "THSR:TaiNan") == true)
        assertEquals(1, loaded?.trains?.size)

        store.deleteNotIn(setOf(202))
        assertNull(store.read(101))
        assertNotNull(store.read(202))

        store.delete(202)
        assertNull(store.read(202))
    }
}
