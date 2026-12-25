package com.railtime.app.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 可注入、可測試的台灣時區時間抽象層。
 * 所有跨夜班次運算、快取過期判定與小工具發車倒數皆透過此介面取得時間。
 */
interface ClockProvider {
    val zoneId: ZoneId
    fun nowInstant(): Instant
    fun nowDateTime(): LocalDateTime = LocalDateTime.ofInstant(nowInstant(), zoneId)
    fun today(): LocalDate = nowDateTime().toLocalDate()
    fun nowTime(): LocalTime = nowDateTime().toLocalTime()
}

@Singleton
class TaipeiClockProvider @Inject constructor() : ClockProvider {
    override val zoneId: ZoneId = ZoneId.of("Asia/Taipei")
    override fun nowInstant(): Instant = Instant.now()
}
