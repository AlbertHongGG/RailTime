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

    @GET("api/basic/v3/Rail/TRA/DailyTrainTimetable/TrainNo/{trainNo}/TrainDate/{trainDate}")
    suspend fun getTrainTimetableByTrainNo(
        @Path("trainNo") trainNo: String,
        @Path("trainDate") trainDateIso: String,
        @Query("\$format") format: String = "JSON"
    ): TdxTraDailyTimetableResponseDto

    @GET("api/basic/v3/Rail/TRA/ODFare/{origin}/to/{dest}")
    suspend fun getOdFare(
        @Path("origin") originStationId: String,
        @Path("dest") destStationId: String,
        @Query("\$format") format: String = "JSON"
    ): TdxTraOdFareResponseDto
}
