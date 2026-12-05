package com.music.pikamusic.data.youtube

import com.music.pikamusic.data.innertube.StreamResolver
import com.music.pikamusic.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabExtractor
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

data class YouTubeVideoItem(
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String?,
    val durationSeconds: Long,
    val viewCount: Long,
    val uploadedText: String?,
    val channelUrl: String? = null,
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

data class YouTubeChannelItem(
    val channelId: String,
    val name: String,
    val url: String,
    val avatarUrl: String?,
    val subscriberCount: Long = -1L,
)

data class YouTubeVideoQuality(
    val resolution: String,
    val height: Int,
    val videoUrl: String,
    val audioUrl: String?,
    val isVideoOnly: Boolean,
)

data class YouTubePlaybackInfo(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelId: String,
    val channelUrl: String,
    val channelAvatarUrl: String?,
    val subscriberCount: Long,
    val viewCount: Long,
    val likeCount: Long,
    val description: String,
    val qualities: List<YouTubeVideoQuality>,
    val relatedVideos: List<YouTubeVideoItem>,
)

/**
 * YouTube browse, search, channels, and full video+audio stream extraction
 * powered by NewPipeExtractor (from NewPipe 0.29.3).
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

    suspend fun searchChannels(query: String): List<YouTubeChannelItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        StreamResolver.ensureNewPipeInitialized()
        runCatching {
            val yt = ServiceList.YouTube
            val extractor = yt.getSearchExtractor(trimmed, listOf("channels"), "")
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<ChannelInfoItem>()
                .mapNotNull { ch ->
                    val url = ch.url ?: return@mapNotNull null
                    val id = url.substringAfterLast("/").ifBlank { url }
                    YouTubeChannelItem(
                        channelId = id,
                        name = ch.name.orEmpty().ifBlank { "Channel" },
                        url = url,
                        avatarUrl = ch.thumbnails.lastOrNull()?.url,
                        subscriberCount = ch.subscriberCount,
                    )
                }
        }.getOrDefault(emptyList())
    }

    suspend fun loadChannelVideos(channelUrl: String): List<YouTubeVideoItem> = withContext(Dispatchers.IO) {
        if (channelUrl.isBlank()) return@withContext emptyList()
        StreamResolver.ensureNewPipeInitialized()
        runCatching {
            val yt = ServiceList.YouTube
            val info = ChannelInfo.getInfo(yt, channelUrl)
            val tabLink = info.tabs.firstOrNull() ?: return@runCatching emptyList()
            val tabExtractor: ChannelTabExtractor = yt.getChannelTabExtractor(tabLink)
            tabExtractor.fetchPage()
            tabExtractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull(::toVideoItem)
        }.getOrDefault(emptyList())
    }

    suspend fun getVideoPlaybackInfo(videoId: String): YouTubePlaybackInfo? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        StreamResolver.ensureNewPipeInitialized()
        runCatching {
            val url = "https://www.youtube.com/watch?v=$videoId"
            val info = StreamInfo.getInfo(ServiceList.YouTube, url)

            val bestAudio = info.audioStreams
                .filter { !it.content.isNullOrBlank() }
                .maxByOrNull { it.averageBitrate }
                ?.content

            val dashQualities = if (bestAudio != null) {
                info.videoOnlyStreams
                    .filter { !it.content.isNullOrBlank() && it.height in 240..1080 }
                    .groupBy { it.height }
                    .mapNotNull { (height, streams) ->
                        val picked = streams.maxByOrNull { it.bitrate } ?: return@mapNotNull null
                        YouTubeVideoQuality(
                            resolution = "${height}p",
                            height = height,
                            videoUrl = picked.content,
                            audioUrl = bestAudio,
                            isVideoOnly = true,
                        )
                    }
            } else {
                emptyList()
            }

            val muxedQualities = info.videoStreams
                .filter { !it.content.isNullOrBlank() && it.height >= 240 }
                .groupBy { it.height }
                .mapNotNull { (height, streams) ->
                    val picked = streams.firstOrNull() ?: return@mapNotNull null
                    YouTubeVideoQuality(
                        resolution = "${height}p",
                        height = height,
                        videoUrl = picked.content,
                        audioUrl = null,
                        isVideoOnly = false,
                    )
                }

            val mergedByHeight = LinkedHashMap<Int, YouTubeVideoQuality>()
            (dashQualities + muxedQualities)
                .sortedByDescending { it.height }
                .forEach { q ->
                    mergedByHeight.putIfAbsent(q.height, q)
                }

            val related = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull(::toVideoItem)

            YouTubePlaybackInfo(
                videoId = videoId,
                title = info.name.orEmpty().ifBlank { "YouTube Video" },
                channelName = info.uploaderName.orEmpty().ifBlank { "YouTube" },
                channelId = info.uploaderUrl.orEmpty().substringAfterLast("/"),
                channelUrl = info.uploaderUrl.orEmpty(),
                channelAvatarUrl = info.uploaderAvatars.lastOrNull()?.url,
                subscriberCount = info.uploaderSubscriberCount,
                viewCount = info.viewCount,
                likeCount = info.likeCount,
                description = info.description?.content.orEmpty(),
                qualities = mergedByHeight.values.toList(),
                relatedVideos = related,
            )
        }.getOrNull()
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
            channelUrl = item.uploaderUrl,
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
