package com.planb.travel.data.model

import java.io.Serializable

data class TourPlace(
    val id: String,
    val title: String,
    val address: String,
    val imageUrl: String?,
    val latitude: Double,
    val longitude: Double,
    val contentTypeId: Int,
    val distance: Double, // in meters
    val rating: Float = 4.0f + (java.util.Random().nextFloat() * 1.0f) // Random rating 4.0 - 5.0 for premium feel
) : Serializable {
    val categoryName: String
        get() = when (contentTypeId) {
            12 -> "관광지"
            14 -> "문화시설"
            15 -> "축제/공연"
            28 -> "레포츠"
            32 -> "숙박"
            38 -> "쇼핑"
            39 -> "음식점"
            else -> "기타"
        }
}
