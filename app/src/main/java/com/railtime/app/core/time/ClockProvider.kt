package com.railtime.app.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

interface ClockProvider {
    val zoneId: ZoneId
    fun nowInstant(): Instant
    fun nowDateTime(): LocalDateTime = LocalDateTime.ofInstant(nowInstant(), zoneId)
    fun today(): LocalDate = nowDateTime().toLocalDate()
    fun nowTime(): LocalTime = nowDateTime().toLocalTime()
}

class TaipeiClockProvider : ClockProvider {
    override val zoneId: ZoneId = ZoneId.of("Asia/Taipei")
    override fun nowInstant(): Instant = Instant.now()
}
