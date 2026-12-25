package com.railtime.app.data.provider.thsr

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ThsrSearchResponseDto(
    @SerialName("success") val success: Boolean = false,
    @SerialName("message") val message: String? = null,
    @SerialName("data") val data: ThsrSearchDataDto? = null
)

@Serializable
data class ThsrSearchDataDto(
    @SerialName("DepartureTable") val departureTable: ThsrDepartureTableDto? = null,
    @SerialName("PriceTable") val priceTable: ThsrPriceTableDto? = null
)

@Serializable
data class ThsrDepartureTableDto(
    @SerialName("Title") val title: ThsrTitleDto? = null,
    @SerialName("TrainItem") val trainItems: List<ThsrTrainItemDto> = emptyList()
)

@Serializable
data class ThsrTitleDto(
    @SerialName("StartStationName") val startStationName: String? = null,
    @SerialName("EndStationName") val endStationName: String? = null,
    @SerialName("TitleSplit1") val titleSplit1: String? = null,
    @SerialName("TitleSplit2") val titleSplit2: String? = null
)

@Serializable
data class ThsrTrainItemDto(
    @SerialName("TrainNumber") val trainNumber: String = "",
    @SerialName("DepartureDate") val departureDate: String? = null,
    @SerialName("DepartureTime") val departureTime: String = "",
    @SerialName("DestinationTime") val destinationTime: String = "",
    @SerialName("DestinationDate") val destinationDate: String? = null,
    @SerialName("Duration") val duration: String = "",
    @SerialName("NonReservedCar") val nonReservedCar: String? = null,
    @SerialName("IsNonReservedDesignated") val isNonReservedDesignated: Boolean = false,
    @SerialName("Discount") val discounts: List<ThsrDiscountDto> = emptyList(),
    @SerialName("Note") val note: String? = null,
    @SerialName("Sequence") val sequence: Int = 0,
    @SerialName("StationInfo") val stationInfo: List<ThsrStationInfoDto> = emptyList(),
    @SerialName("IsCrossNight") val isCrossNight: Boolean = false,
    @SerialName("RunDate") val runDate: String? = null,
    @SerialName("DepartureTime_Order") val departureTimeOrder: String? = null,
    @SerialName("DestinationTime_Order") val destinationTimeOrder: String? = null
)

@Serializable
data class ThsrDiscountDto(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("Value") val value: String = "",
    @SerialName("Color") val color: String = "",
    @SerialName("Discount") val discount: String = ""
)

@Serializable
data class ThsrStationInfoDto(
    @SerialName("StationNo") val stationNo: String = "",
    @SerialName("StationName") val stationName: String = "",
    @SerialName("DepartureTime") val departureTime: String? = null,
    @SerialName("Show") val show: Boolean = false,
    @SerialName("ColorClass") val colorClass: String? = null
)

@Serializable
data class ThsrPriceTableDto(
    @SerialName("Coach") val coach: List<String> = emptyList(),
    @SerialName("Business") val business: List<String> = emptyList(),
    @SerialName("Unreserved") val unreserved: List<String> = emptyList()
)
