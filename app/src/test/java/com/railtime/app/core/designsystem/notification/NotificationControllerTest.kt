package com.railtime.app.core.designsystem.notification

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationControllerTest {

    @Test
    fun `single slot overwrites previous notification and resets dismiss countdown`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val controller = NotificationController(dispatcher = dispatcher)

        controller.showInfo("第一則通知", durationMs = 2000L)
        assertEquals("第一則通知", controller.currentNotification.value?.message)
        assertEquals(NotificationType.INFO, controller.currentNotification.value?.type)

        advanceTimeBy(1500L)
        runCurrent()
        assertEquals("第一則通知", controller.currentNotification.value?.message)

        controller.showSuccess("第二則通知", durationMs = 2000L)
        assertEquals("第二則通知", controller.currentNotification.value?.message)
        assertEquals(NotificationType.SUCCESS, controller.currentNotification.value?.type)

        // 舊通知原本在 +500ms 應退場，但被新通知取消後仍應保留
        advanceTimeBy(1000L)
        runCurrent()
        assertEquals("第二則通知", controller.currentNotification.value?.message)

        // 再經過 1000ms 達新通知總時長 2000ms 後自動退場
        advanceTimeBy(1001L)
        runCurrent()
        assertNull(controller.currentNotification.value)
    }

    @Test
    fun `recordToLog false suppresses listener while still displaying notification`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val controller = NotificationController(dispatcher = dispatcher)
        val recorded = mutableListOf<Pair<NotificationType, String>>()
        controller.addListener { type, msg -> recorded.add(type to msg) }

        controller.showSuccess("會寫入系統日誌", recordToLog = true)
        controller.showInfo("不寫入系統日誌", recordToLog = false)

        assertEquals("不寫入系統日誌", controller.currentNotification.value?.message)
        assertEquals(1, recorded.size)
        assertEquals(NotificationType.SUCCESS to "會寫入系統日誌", recorded.first())

        controller.dismiss()
        assertNull(controller.currentNotification.value)
    }
}
