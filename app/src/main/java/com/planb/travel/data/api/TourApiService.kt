package com.planb.travel.data.api

import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Query

interface TourApiService {
    @GET("B551011/KorService1/locationBasedList1")
    fun getLocationBasedList(
        @Query(value = "serviceKey", encoded = true) serviceKey: String,
        @Query("numOfRows") numOfRows: Int = 30,
        @Query("pageNo") pageNo: Int = 1,
        @Query("MobileOS") mobileOS: String = "AND",
        @Query("MobileApp") mobileApp: String = "PlanB",
        @Query("_type") type: String = "json",
        @Query("mapX") mapX: Double,
        @Query("mapY") mapY: Double,
        @Query("radius") radius: Int = 2000,
        @Query("listYN") listYN: String = "Y",
        @Query("arrange") arrange: String = "E" // E: Distance order
    ): Call<TourApiResponse>
}

// Retrofit API Response DTOs
data class TourApiResponse(
    val response: TourResponseData
)

data class TourResponseData(
    val header: TourResponseHeader,
    val body: TourResponseBody?
)

data class TourResponseHeader(
    val resultCode: String,
    val resultMsg: String
)

data class TourResponseBody(
    val items: TourResponseItems?,
    val numOfRows: Int,
    val pageNo: Int,
    val totalCount: Int
)

data class TourResponseItems(
    val item: List<TourPlaceDto>?
)

data class TourPlaceDto(
    val contentid: String,
    val contenttypeid: String,
    val title: String,
    val addr1: String?,
    val addr2: String?,
    val firstimage: String?,
    val mapx: String, // longitude
    val mapy: String, // latitude
    val dist: String? // distance in meters
)
