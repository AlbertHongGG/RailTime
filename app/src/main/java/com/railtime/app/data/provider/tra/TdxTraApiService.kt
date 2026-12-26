package com.railtime.app.data.provider.tra

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TdxTraApiService {

    @GET("api/basic/v3/Rail/TRA/DailyTrainTimetable/OD/{origin}/to/{dest}/{trainDate}")
    suspend fun getDailyTimetableOd(
        @Path("origin") originStationId: String,
        @Path("dest") destStationId: String,
        @Path("trainDate") trainDateIso: String,
        @Query("\$format") format: String = "JSON"
    ): TdxTraDailyTimetableResponseDto

    @GET("api/basic/v3/Rail/TRA/DailyTrainTimetable/TrainDate/{trainDate}")
    suspend fun getTrainTimetableByFilter(
        @Path("trainDate") trainDateIso: String,
        @Query("\$filter") filter: String,
        @Query("\$format") format: String = "JSON"
    ): TdxTraDailyTimetableResponseDto

    @GET("api/basic/v3/Rail/TRA/ODFare/{origin}/to/{dest}")
    suspend fun getOdFare(
        @Path("origin") originStationId: String,
        @Path("dest") destStationId: String,
        @Query("\$format") format: String = "JSON"
    ): TdxTraOdFareResponseDto
}
