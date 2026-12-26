package com.railtime.app.data.local.cache

import com.railtime.app.domain.model.DailyTimetable
import com.railtime.app.domain.model.FareOption
import com.railtime.app.domain.model.RailOperator
import com.railtime.app.domain.model.Station
import com.railtime.app.domain.model.StationId
import com.railtime.app.domain.model.StopSegmentRole
import com.railtime.app.domain.model.StopTime
import com.railtime.app.domain.model.TraTrainCategory
import com.railtime.app.domain.model.TraTripLine
import com.railtime.app.domain.model.TrainExtras
import com.railtime.app.domain.model.TrainService
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Serializable
internal data class CachedTimetablePayload(
    val services: List<CachedTrainService>,
    val fares: List<CachedFareOption> = emptyList()
)

@Serializable
internal data class CachedTrainService(
    val trainNumber: String,
    val departureIso: String,
    val arrivalIso: String,
    val durationMinutes: Long,
    val isCrossNight: Boolean,
    val stops: List<CachedStopTime>,
    val extras: CachedTrainExtras
)

@Serializable
internal data class CachedStopTime(
    val stationId: String,
    val arrivalTime: String? = null,
    val departureTime: String? = null,
    val isStopping: Boolean,
    val segmentRole: String
)

@Serializable
internal sealed interface CachedTrainExtras {
    @Serializable
    @SerialName("thsr")
    data class Thsr(
        val nonReservedCar: String,
        val isNonReservedDesignated: Boolean,
        val note: String
    ) : CachedTrainExtras

    @Serializable
    @SerialName("tra")
    data class Tra(
        val category: String,
        val tripLineCode: Int,
        val isSuspended: Boolean,
        val isExtraTrain: Boolean,
        val note: String
    ) : CachedTrainExtras
}

@Serializable
internal data class CachedFareOption(
    val tierId: String,
    val displayName: String,
    val shortName: String,
    val displayOrder: Int,
    val fullPrice: Int,
    val concessionPrice: Int
)

internal fun DailyTimetable.toCachePayload(): CachedTimetablePayload = CachedTimetablePayload(
    services = services.map { it.toCached() },
    fares = fares.map { it.toCached() }
)

internal fun CachedTimetablePayload.toDomain(
    operator: RailOperator,
    origin: Station,
    destination: Station,
    serviceDate: LocalDate,
    fetchedAtEpochMillis: Long,
    stationLookup: (StationId) -> Station?
): DailyTimetable {
    val domainServices = services.mapNotNull { cached ->
        val dep = runCatching { LocalDateTime.parse(cached.departureIso) }.getOrNull() ?: return@mapNotNull null
        val arr = runCatching { LocalDateTime.parse(cached.arrivalIso) }.getOrNull() ?: return@mapNotNull null
        val stops = cached.stops.mapNotNull { stop ->
            val st = stationLookup(StationId(stop.stationId)) ?: return@mapNotNull null
            val role = runCatching { StopSegmentRole.valueOf(stop.segmentRole) }
                .getOrDefault(StopSegmentRole.IN_JOURNEY)
            StopTime(
                station = st,
                arrivalTime = stop.arrivalTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
                departureTime = stop.departureTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
                isStopping = stop.isStopping,
                segmentRole = role
            )
        }
        TrainService(
            operator = operator,
            trainNumber = cached.trainNumber,
            serviceDate = serviceDate,
            departureDateTime = dep,
            arrivalDateTime = arr,
            duration = Duration.ofMinutes(cached.durationMinutes.coerceAtLeast(0L)),
            isCrossNight = cached.isCrossNight,
            originStation = origin,
            destinationStation = destination,
            stops = stops,
            extras = cached.extras.toDomain()
        )
    }

    return DailyTimetable(
        operator = operator,
        originStation = origin,
        destinationStation = destination,
        serviceDate = serviceDate,
        services = domainServices,
        fares = fares.map { it.toDomain() },
        fetchedAtEpochMillis = fetchedAtEpochMillis
    )
}

internal fun FareOption.toCached(): CachedFareOption = CachedFareOption(
    tierId = tierId,
    displayName = displayName,
    shortName = shortName,
    displayOrder = displayOrder,
    fullPrice = fullPrice,
    concessionPrice = concessionPrice
)

internal fun CachedFareOption.toDomain(): FareOption = FareOption(
    tierId = tierId,
    displayName = displayName,
    shortName = shortName,
    displayOrder = displayOrder,
    fullPrice = fullPrice,
    concessionPrice = concessionPrice
)

private fun TrainService.toCached(): CachedTrainService = CachedTrainService(
    trainNumber = trainNumber,
    departureIso = departureDateTime.toString(),
    arrivalIso = arrivalDateTime.toString(),
    durationMinutes = duration.toMinutes().coerceAtLeast(0L),
    isCrossNight = isCrossNight,
    stops = stops.map {
        CachedStopTime(
            stationId = it.station.id.raw,
            arrivalTime = it.arrivalTime?.toString(),
            departureTime = it.departureTime?.toString(),
            isStopping = it.isStopping,
            segmentRole = it.segmentRole.name
        )
    },
    extras = when (val ex = extras) {
        is TrainExtras.Thsr -> CachedTrainExtras.Thsr(
            nonReservedCar = ex.nonReservedCar,
            isNonReservedDesignated = ex.isNonReservedDesignated,
            note = ex.note
        )
        is TrainExtras.Tra -> CachedTrainExtras.Tra(
            category = ex.category.name,
            tripLineCode = ex.tripLine.code,
            isSuspended = ex.isSuspended,
            isExtraTrain = ex.isExtraTrain,
            note = ex.note
        )
    }
)

private fun CachedTrainExtras.toDomain(): TrainExtras = when (this) {
    is CachedTrainExtras.Thsr -> TrainExtras.Thsr(
        nonReservedCar = nonReservedCar,
        isNonReservedDesignated = isNonReservedDesignated,
        note = note
    )
    is CachedTrainExtras.Tra -> TrainExtras.Tra(
        category = TraTrainCategory.fromNameOrDefault(category),
        tripLine = TraTripLine.fromCode(tripLineCode),
        isSuspended = isSuspended,
        isExtraTrain = isExtraTrain,
        note = note
    )
}
