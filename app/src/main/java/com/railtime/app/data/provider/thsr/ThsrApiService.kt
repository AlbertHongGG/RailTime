package com.railtime.app.data.provider.thsr

import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.Headers
import retrofit2.http.POST

interface ThsrApiService {

    @FormUrlEncoded
    @Headers(
        "Accept: */*",
        "Accept-Language: zh-TW,zh;q=0.9,en-US;q=0.8,en;q=0.7",
        "Origin: https://www.thsrc.com.tw",
        "Referer: https://www.thsrc.com.tw/ArticleContent/a3b630bb-1066-4352-a1ef-58c7b4e8ef7c",
        "X-Requested-With: XMLHttpRequest"
    )
    @POST("TimeTable/Search")
    suspend fun searchTimetable(
        @Field("SearchType") searchType: String = "S",
        @Field("Lang") lang: String = "TW",
        @Field("StartStation") startStation: String,
        @Field("EndStation") endStation: String,
        @Field("OutWardSearchDate") outwardSearchDate: String,
        @Field("OutWardSearchTime") outwardSearchTime: String = "00:30",
        @Field("ReturnSearchDate") returnSearchDate: String,
        @Field("ReturnSearchTime") returnSearchTime: String = "23:30",
        @Field("DiscountType") discountType: String = ""
    ): ThsrSearchResponseDto
}
