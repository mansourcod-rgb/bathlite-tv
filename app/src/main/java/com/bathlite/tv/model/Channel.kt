package com.bathlite.tv.model

data class Channel(
    val id: String,
    val name: String,
    val url: String,
    val category: String,
    val shortCode: String,
    val badgeColorHex: String,
    val qualityHint: String = "HLS",
    val isCustom: Boolean = false,
    val countryCode: String = "",
    val rawGroup: String = "",
    val httpReferrer: String? = null,
    val httpUserAgent: String? = null,
    val sourceUrl: String = "",
    val tvgId: String = ""
)
