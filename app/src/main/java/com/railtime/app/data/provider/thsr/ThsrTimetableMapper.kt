package com.railtime.app.data.provider.thsr

import com.railtime.app.domain.model.DailyTimetableData
import com.railtime.app.domain.model.DiscountBadge
import com.railtime.app.domain.model.FareCabin
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StopSegmentRole
import com.railtime.app.domain.model.StopTime
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class ThsrTimetableMapper {

    private val runDateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")

    fun map(
        response: ThsrSearchResponseDto,
        origin: Station,
        destination: Station,
        requestedDate: LocalDate
    ): DailyTimetableData {
        val data = response.data
        val rawItems = data?.departureTable?.trainItems.orEmpty()
        val isSouthbound = origin.sortOrder < destination.sortOrder

        val services = rawItems
            .mapNotNull { item ->
                mapTrainItem(
                    item = item,
                    origin = origin,
                    destination = destination,
                    requestedDate = requestedDate,
                    isSouthbound = isSouthbound
                )
            }
            .filter { it.departureDateTime.toLocalDate() == requestedDate }
            .sortedBy { it.departureDateTime }

        val fares = mapPriceTable(data?.priceTable)

        return DailyTimetableData(
            operator = RailOperator.THSR,
            originStation = origin,
            destinationStation = destination,
            serviceDate = requestedDate,
            services = services,
            fares = fares
        )
    }

    private fun mapTrainItem(
        item: ThsrTrainItemDto,
        origin: Station,
        destination: Station,
        requestedDate: LocalDate,
        isSouthbound: Boolean
    ): TrainService? {
        if (item.trainNumber.isBlank() || item.departureTime.isBlank() || item.destinationTime.isBlank()) {
            return null
        }

        val runDate = parseRunDate(item.runDate) ?: requestedDate
        val departureDateTime = resolveDateTime(
            baseDate = runDate,
            displayTime = item.departureTime,
            orderTime = item.departureTimeOrder
        ) ?: return null

        var arrivalDateTime = resolveDateTime(
            baseDate = runDate,
            displayTime = item.destinationTime,
            orderTime = item.destinationTimeOrder
        ) ?: return null

        if (arrivalDateTime.isBefore(departureDateTime)) {
            arrivalDateTime = arrivalDateTime.plusDays(1)
        }

        val duration = parseDuration(item.duration)
            ?: Duration.between(departureDateTime, arrivalDateTime).coerceAtLeast(Duration.ZERO)

        val stops = mapStops(
            rawStops = item.stationInfo,
            origin = origin,
            destination = destination,
            isSouthbound = isSouthbound
        )

        val discounts = item.discounts
            .filter { it.name.isNotBlank() || it.value.isNotBlank() }
            .map { dto ->
                DiscountBadge(
                    id = dto.id,
                    name = dto.name,
                    valueLabel = dto.value,
                    colorHex = dto.color.ifBlank { "#2977b1" },
                    discountRate = dto.discount
                )
            }

        return TrainService(
            operator = RailOperator.THSR,
            trainNumber = item.trainNumber.trim(),
            serviceDate = requestedDate,
            departureDateTime = departureDateTime,
            arrivalDateTime = arrivalDateTime,
            duration = duration,
            isCrossNight = item.isCrossNight || arrivalDateTime.toLocalDate().isAfter(departureDateTime.toLocalDate()),
            originStation = origin,
            destinationStation = destination,
            stops = stops,
            extras = TrainExtras.Thsr(
                nonReservedCar = item.nonReservedCar.orEmpty().trim(),
                isNonReservedDesignated = item.isNonReservedDesignated,
                discounts = discounts,
                note = item.note.orEmpty().trim()
            )
        )
    }

    private fun mapStops(
        rawStops: List<ThsrStationInfoDto>,
        origin: Station,
        destination: Station,
        isSouthbound: Boolean
    ): List<StopTime> {
        val paired = rawStops.mapNotNull { dto ->
            val station = ThsrStationCatalog.findByNo(dto.stationNo)
                ?: ThsrStationCatalog.findByNameZh(dto.stationName)
                ?: return@mapNotNull null
            station to dto
        }

        val ordered = if (isSouthbound) {
            paired.sortedBy { it.first.sortOrder }
        } else {
            paired.sortedByDescending { it.first.sortOrder }
        }

        val originIdx = ordered.indexOfFirst { it.first.id == origin.id }
        val destIdx = ordered.indexOfFirst { it.first.id == destination.id }

        return ordered.mapIndexed { index, (station, dto) ->
            val role = when {
                originIdx == -1 || destIdx == -1 -> StopSegmentRole.IN_JOURNEY
                index < originIdx -> StopSegmentRole.BEFORE_BOARDING
                index == originIdx -> StopSegmentRole.BOARDING
                index < destIdx -> StopSegmentRole.IN_JOURNEY
                index == destIdx -> StopSegmentRole.ALIGHTING
                else -> StopSegmentRole.AFTER_ALIGHTING
            }
            val parsedTime = parseLocalTime(dto.departureTime)
            StopTime(
                station = station,
                departureTime = parsedTime,
                isStopping = dto.show && parsedTime != null,
                segmentRole = role,
                colorClass = dto.colorClass.orEmpty()
            )
        }
    }

    private fun mapPriceTable(priceTable: ThsrPriceTableDto?): List<FareOption> {
        if (priceTable == null) return emptyList()
        val result = mutableListOf<FareOption>()
        parseFareOption(FareCabin.STANDARD, priceTable.coach)?.let { result.add(it) }
        parseFareOption(FareCabin.BUSINESS, priceTable.business)?.let { result.add(it) }
        parseFareOption(FareCabin.UNRESERVED, priceTable.unreserved)?.let { result.add(it) }
        return result
    }

    private fun parseFareOption(cabin: FareCabin, values: List<String>): FareOption? {
        if (values.isEmpty()) return null
        val full = parsePrice(values.getOrNull(0)) ?: return null
        val concession = parsePrice(values.getOrNull(1)) ?: (full / 2)
        return FareOption(cabin = cabin, fullPrice = full, concessionPrice = concession)
    }

    private fun parsePrice(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        return raw.filter { it.isDigit() }.toIntOrNull()
    }

    private fun parseRunDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(raw.trim(), runDateFormatter) }.getOrNull()
    }

    internal fun resolveDateTime(
        baseDate: LocalDate,
        displayTime: String,
        orderTime: String?
    ): LocalDateTime? {
        if (!orderTime.isNullOrBlank()) {
            val parts = orderTime.trim().split(":")
            if (parts.size == 2) {
                val rawHour = parts[0].toIntOrNull()
                val minute = parts[1].toIntOrNull()
                if (rawHour != null && minute != null && rawHour >= 0 && minute in 0..59) {
                    val dayOffset = (rawHour / 24).toLong()
                    val hour = rawHour % 24
                    return baseDate.plusDays(dayOffset).atTime(hour, minute)
                }
            }
        }
        val localTime = parseLocalTime(displayTime) ?: return null
        return baseDate.atTime(localTime)
    }

    private fun parseLocalTime(raw: String?): LocalTime? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return LocalTime.of(hour, minute)
    }

    private fun parseDuration(raw: String?): Duration? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.trim().split(":")
        if (parts.size != 2) return null
        val hours = parts[0].toLongOrNull() ?: return null
        val minutes = parts[1].toLongOrNull() ?: return null
        return Duration.ofHours(hours).plusMinutes(minutes)
    }
}
