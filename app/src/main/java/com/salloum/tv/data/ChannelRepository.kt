package com.salloum.tv.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID

object ChannelRepository {

    private val client = OkHttpClient()

    // Active Arabic IPTV playlist URL provided by user
    var playlistUrl: String = "https://iptv-org.github.io/iptv/languages/ara.m3u"

    private val allowedCategories = listOf("mbc", "روتانا", "BeIN Sports", "رياضه", "اخبار", "افلام", "مسلسلات", "كارتون", "العراقيه", "ديني", "طبخ")

    private var cachedChannels: List<Channel> = emptyList()

    // Channels added manually by the user (always shown, never fetched from the playlist)
    private val manualChannels: List<Channel> = listOf(
        Channel(
            id = "manual-spacetoon",
            name = "سبيستون",
            category = "كارتون",
            logoUrl = "android.resource://com.salloum.tv/drawable/spacetoon_logo",
            streamUrl = "https://cartoony.net/api/sp/live/c320cfcb-92ab-43a7-a7dd-148aa07cfbfc/playlist.m3u8?path=%2Fchannels%2F8bc1fd94-c5cc-40a9-b174-4ba6eb44684b%2Fmaster6000000.m3u8%253Bsession%3D8bc1fd94-c5cc-40a9-b174-4ba6eb44684b",
            description = "بث مباشر (كارتون)"
        )
    )

    val sampleChannels: List<Channel>
        get() = manualChannels + cachedChannels

    suspend fun refreshChannels(): List<ChannelCategory> {
        if (playlistUrl.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    val request = Request.Builder().url(playlistUrl).build()
                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val body = response.body?.string()
                            if (!body.isNullOrBlank()) {
                                val parsed = parseM3U(body)
                                cachedChannels = parsed
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("ChannelRepository", "Failed to fetch remote playlist", e)
                }
            }
        }
        return getCategories()
    }

    fun getCategories(): List<ChannelCategory> {
        val grouped = (manualChannels + cachedChannels)
            .filter { it.category in allowedCategories }
            .groupBy { it.category }

        return allowedCategories.map { catName ->
            ChannelCategory(
                name = catName,
                channels = grouped[catName] ?: emptyList()
            )
        }.filter { it.channels.isNotEmpty() }
    }

    private fun parseM3U(content: String): List<Channel> {
        val channels = mutableListOf<Channel>()
        val lines = content.lines()
        var currentName = ""
        var currentLogo = ""
        var currentGroup = ""
        var currentUserAgent: String? = null
        var currentReferer: String? = null

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXTINF:")) {
                currentName = extractAttribute(trimmed, ",") ?: "قناة"
                currentLogo = extractAttribute(trimmed, "tvg-logo=\"") ?: "https://picsum.photos/seed/default/300/300"
                currentGroup = extractAttribute(trimmed, "group-title=\"") ?: ""

                val ua = extractAttribute(trimmed, "user-agent=\"") ?: extractAttribute(trimmed, "http-user-agent=\"")
                if (ua != null) currentUserAgent = ua

                if (currentName.contains(",")) {
                    currentName = currentName.substringAfterLast(",").trim()
                }
            } else if (trimmed.startsWith("#EXTVLCOPT:")) {
                val opt = trimmed.substringAfter("#EXTVLCOPT:")
                if (opt.startsWith("http-user-agent=", true) || opt.startsWith("user-agent=", true)) {
                    currentUserAgent = opt.substringAfter("=").trim()
                } else if (opt.startsWith("http-referrer=", true) || opt.startsWith("referer=", true)) {
                    currentReferer = opt.substringAfter("=").trim()
                }
            } else if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                val mappedCategory = normalizeCategory(currentGroup, currentName)
                if (mappedCategory != null) {
                    channels.add(
                        Channel(
                            id = UUID.randomUUID().toString(),
                            name = currentName,
                            category = mappedCategory,
                            logoUrl = currentLogo,
                            streamUrl = trimmed,
                            description = "بث مباشر ($mappedCategory)",
                            userAgent = currentUserAgent,
                            referer = currentReferer
                        )
                    )
                }
                currentName = ""
                currentLogo = ""
                currentGroup = ""
                currentUserAgent = null
                currentReferer = null
            }
        }
        return channels
    }

    private fun normalizeCategory(group: String, channelName: String): String? {
        val cleanGroup = group.trim()
        val combined = "$cleanGroup $channelName".lowercase()
        return when {
            combined.contains("mbc") -> "mbc"
            combined.contains("روتانا") || combined.contains("rotana") -> "روتانا"
            combined.contains("bein") -> "BeIN Sports"
            combined.contains("sport") || combined.contains("رياض") -> "رياضه"
            combined.contains("news") || combined.contains("اخبار") || combined.contains("أخبار") || combined.contains("الجزيرة") || combined.contains("العربية") -> "اخبار"
            combined.contains("movie") || combined.contains("aflam") || combined.contains("افلام") || combined.contains("أفلام") || combined.contains("سينما") -> "افلام"
            combined.contains("series") || combined.contains("drama") || combined.contains("مسلسلات") -> "مسلسلات"
            combined.contains("kids") || combined.contains("cartoon") || combined.contains("كارتون") || combined.contains("اطفال") || combined.contains("أطفال") || combined.contains("سبيس تون") -> "كارتون"
            combined.contains("iraq") || combined.contains("عراق") || combined.contains("العراقية") -> "العراقيه"
            combined.contains("quran") || combined.contains("islam") || combined.contains("ديني") || combined.contains("قرآن") || combined.contains("اسلامي") -> "ديني"
            combined.contains("cook") || combined.contains("طبخ") || combined.contains("مطبخ") || combined.contains("food") -> "طبخ"
            else -> null
        }
    }

    private fun extractAttribute(text: String, delimiter: String): String? {
        if (delimiter == ",") {
            return text.substringAfterLast(",", "").trim().ifEmpty { null }
        }
        val startIndex = text.indexOf(delimiter)
        if (startIndex == -1) return null
        val startVal = startIndex + delimiter.length
        val endIndex = text.indexOf("\"", startVal)
        if (endIndex == -1) return null
        return text.substring(startVal, endIndex)
    }
}
