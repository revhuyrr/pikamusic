package com.music.pikamusic.data.api

import com.music.pikamusic.data.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap

/**
 * SponsorBlock segment (in seconds) returned by https://sponsor.ajay.app/api/skipSegments.
 */
data class SponsorSegment(
    val startSec: Double,
    val endSec: Double,
    val category: String,
    val uuid: String,
) {
    val startMs: Long get() = (startSec * 1000.0).toLong()
    val endMs: Long get() = (endSec * 1000.0).toLong()
}

/**
 * Lightweight SponsorBlock API client (inspired by KawaiiMusic / SimpMusic) to fetch
 * non-music, sponsor, intro, and outro segments for a YouTube videoId.
 */
object SponsorBlockClient {
    private val cache = ConcurrentHashMap<String, List<SponsorSegment>>()
    private val json = Json { ignoreUnknownKeys = true }

    private val categoriesQuery =
        """["sponsor","intro","outro","selfpromo","interaction","music_offtopic"]"""

    suspend fun getSegments(videoId: String): List<SponsorSegment> {
        if (videoId.isBlank()) return emptyList()
        cache[videoId]?.let { return it }

        val segments = withContext(Dispatchers.IO) {
            runCatching {
                val url =
                    "https://sponsor.ajay.app/api/skipSegments?videoID=$videoId&categories=$categoriesQuery"
                val request = Request.Builder().url(url).get().build()
                Http.transportClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyList()
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) return@use emptyList()
                    json.parseToJsonElement(body).jsonArray.mapNotNull { el ->
                        val obj = el.jsonObject
                        val seg = obj["segment"]?.jsonArray ?: return@mapNotNull null
                        if (seg.size < 2) return@mapNotNull null
                        val start = seg[0].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
                        val end = seg[1].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
                        val category = obj["category"]?.jsonPrimitive?.content ?: "sponsor"
                        val uuid = obj["UUID"]?.jsonPrimitive?.content ?: "$start-$end"
                        if (end > start) SponsorSegment(start, end, category, uuid) else null
                    }
                }
            }.getOrDefault(emptyList())
        }
        cache[videoId] = segments
        return segments
    }
}
