package com.planb.travel.data.model

data class Keyword(
    val emoji: String,
    val tag: String,
    val description: String,
    var isSelected: Boolean = false
)
