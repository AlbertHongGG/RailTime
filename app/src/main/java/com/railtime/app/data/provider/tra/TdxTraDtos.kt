package com.railtime.app.data.provider.tra

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TdxLocalizedNameDto(
    @SerialName("Zh_tw") val zhTw: String = "",
    @SerialName("En") val en: String = ""
)

@Serializable
data class TdxTraDailyTimetableResponseDto(
    @SerialName("TrainTimetables") val trainTimetables: List<TdxTraTrainTimetableDto> = emptyList()
)

@Serializable
data class TdxTraTrainTimetableDto(
    @SerialName("TrainInfo") val trainInfo: TdxTraTrainInfoDto = TdxTraTrainInfoDto(),
    @SerialName("StopTimes") val stopTimes: List<TdxTraStopTimeDto> = emptyList()
)

@Serializable
data class TdxTraTrainInfoDto(
    @SerialName("TrainNo") val trainNo: String = "",
    @SerialName("Direction") val direction: Int = 0,
    @SerialName("TrainTypeID") val trainTypeId: String = "",
    @SerialName("TrainTypeCode") val trainTypeCode: String = "",
    @SerialName("TrainTypeName") val trainTypeName: TdxLocalizedNameDto = TdxLocalizedNameDto(),
    @SerialName("TripLine") val tripLine: Int = 0,
    @SerialName("ExtraTrainFlag") val extraTrainFlag: Int = 0,
    @SerialName("SuspendedFlag") val suspendedFlag: Int = 0,
    @SerialName("ServiceType") val serviceType: Int = 0,
    @SerialName("Note") val note: String = ""
)

@Serializable
data class TdxTraStopTimeDto(
    @SerialName("StopSequence") val stopSequence: Int = 0,
    @SerialName("StationID") val stationId: String = "",
    @SerialName("StationName") val stationName: TdxLocalizedNameDto = TdxLocalizedNameDto(),
    @SerialName("ArrivalTime") val arrivalTime: String = "",
    @SerialName("DepartureTime") val departureTime: String = "",
    @SerialName("SuspendedFlag") val suspendedFlag: Int = 0
)

@Serializable
data class TdxTraOdFareResponseDto(
    @SerialName("ODFares") val odFares: List<TdxTraOdFareDto> = emptyList()
)

@Serializable
data class TdxTraOdFareDto(
    @SerialName("OriginStationID") val originStationId: String = "",
    @SerialName("DestinationStationID") val destinationStationId: String = "",
    @SerialName("TrainType") val trainType: Int = 0,
    @SerialName("Fares") val fares: List<TdxTraFareItemDto> = emptyList()
)

@Serializable
data class TdxTraFareItemDto(
    @SerialName("TicketType") val ticketType: Int = 0,
    @SerialName("FareClass") val fareClass: Int = 0,
    @SerialName("CabinClass") val cabinClass: Int = 0,
    @SerialName("Price") val price: Int = 0
)
