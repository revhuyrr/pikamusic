package com.music.pikamusic.data.api

import com.music.pikamusic.data.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap

data class YouTubeVoteStats(
    val likes: Long,
    val dislikes: Long,
    val viewCount: Long,
    val rating: Double,
)

/**
 * ReturnYouTubeDislike API client (inspired by KawaiiMusic / SimpMusic) to fetch
 * community likes/dislikes and view counts for a YouTube videoId.
 */
object ReturnYouTubeDislikeClient {
    private val cache = ConcurrentHashMap<String, YouTubeVoteStats>()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getVotes(videoId: String): YouTubeVoteStats? {
        if (videoId.isBlank()) return null
        cache[videoId]?.let { return it }

        val stats = withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://returnyoutubedislikeapi.com/votes?videoId=$videoId"
                val request = Request.Builder().url(url).get().build()
                Http.transportClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) return@use null
                    val obj = json.parseToJsonElement(body).jsonObject
                    YouTubeVoteStats(
                        likes = obj["likes"]?.jsonPrimitive?.longOrNull ?: 0L,
                        dislikes = obj["dislikes"]?.jsonPrimitive?.longOrNull ?: 0L,
                        viewCount = obj["viewCount"]?.jsonPrimitive?.longOrNull ?: 0L,
                        rating = obj["rating"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                    )
                }
            }.getOrNull()
        }
        if (stats != null) {
            cache[videoId] = stats
        }
        return stats
    }
}
