package com.salloum.tv.data

data class Channel(
    val id: String,
    val name: String,
    val category: String,
    val logoUrl: String,
    val streamUrl: String,
    val description: String = "",
    val isLive: Boolean = true,
    val userAgent: String? = null,
    val referer: String? = null
)

data class ChannelCategory(
    val name: String,
    val channels: List<Channel>
)
