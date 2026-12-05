package com.music.pikamusic.data.youtube

import com.music.pikamusic.data.innertube.StreamResolver
import com.music.pikamusic.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfoItem

data class YouTubeVideoItem(
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String?,
    val durationSeconds: Long,
    val viewCount: Long,
    val uploadedText: String?,
) {
    fun toSong(): Song = Song(
        videoId = videoId,
        title = title,
        artist = channelName,
        thumbnailUrl = thumbnailUrl,
        durationText = formatDuration(durationSeconds),
    )

    companion object {
        fun formatDuration(seconds: Long): String? {
            if (seconds <= 0L) return null
            val hrs = seconds / 3600
            val mins = (seconds % 3600) / 60
            val secs = seconds % 60
            return if (hrs > 0) {
                "%d:%02d:%02d".format(hrs, mins, secs)
            } else {
                "%d:%02d".format(mins, secs)
            }
        }
    }
}

/**
 * YouTube browse & search powered by NewPipeExtractor (from NewPipe 0.29.3),
 * adapted for PikaMusic's YouTube mode.
 */
object YouTubeRepository {

    suspend fun loadTrending(kioskId: String? = null): List<YouTubeVideoItem> = withContext(Dispatchers.IO) {
        StreamResolver.ensureNewPipeInitialized()
        runCatching {
            val yt = ServiceList.YouTube
            val extractor = if (kioskId.isNullOrBlank()) {
                yt.kioskList.defaultKioskExtractor
            } else {
                yt.kioskList.getExtractorById(kioskId, null)
            }
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull(::toVideoItem)
        }.getOrElse {
            // Fallback to a music/trending search if regional kiosk is unavailable
            searchVideos("trending music")
        }
    }

    suspend fun searchVideos(
        query: String,
        contentFilter: String = "videos",
    ): List<YouTubeVideoItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        StreamResolver.ensureNewPipeInitialized()
        runCatching {
            val yt = ServiceList.YouTube
            val filters = if (contentFilter == "all") emptyList() else listOf(contentFilter)
            val extractor = yt.getSearchExtractor(trimmed, filters, "")
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull(::toVideoItem)
        }.getOrDefault(emptyList())
    }

    private fun toVideoItem(item: StreamInfoItem): YouTubeVideoItem? {
        val videoId = extractVideoId(item.url) ?: return null
        val thumb = item.thumbnails.lastOrNull()?.url
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        return YouTubeVideoItem(
            videoId = videoId,
            title = item.name.orEmpty().ifBlank { "YouTube Video" },
            channelName = item.uploaderName.orEmpty().ifBlank { "YouTube" },
            thumbnailUrl = thumb,
            durationSeconds = item.duration,
            viewCount = item.viewCount,
            uploadedText = item.textualUploadDate,
        )
    }

    private fun extractVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val vParam = Regex("[?&]v=([A-Za-z0-9_-]{11})").find(url)?.groupValues?.getOrNull(1)
        if (vParam != null) return vParam
        val short = Regex("youtu\\.be/([A-Za-z0-9_-]{11})").find(url)?.groupValues?.getOrNull(1)
        if (short != null) return short
        val shorts = Regex("/shorts/([A-Za-z0-9_-]{11})").find(url)?.groupValues?.getOrNull(1)
        if (shorts != null) return shorts
        return null
    }
}
