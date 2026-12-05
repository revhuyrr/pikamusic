package com.music.pikamusic.data.youtube

import com.music.pikamusic.data.innertube.Innertube
import com.music.pikamusic.data.innertube.StreamResolver
import com.music.pikamusic.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabExtractor
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.Locale

data class YouTubeVideoItem(
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String?,
    val durationSeconds: Long,
    val viewCount: Long,
    val uploadedText: String?,
    val channelUrl: String? = null,
    val channelAvatarUrl: String? = null,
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

data class YouTubeChannelDetail(
    val channelId: String,
    val name: String,
    val url: String,
    val avatarUrl: String?,
    val bannerUrl: String?,
    val subscriberCount: Long,
    val description: String,
    val videos: List<YouTubeVideoItem>,
)

data class YouTubeVideoQuality(
    val resolution: String,
    val height: Int,
    val videoUrl: String,
    val audioUrl: String?,
    val isVideoOnly: Boolean,
)

data class YouTubeAudioTrack(
    val trackId: String,
    val label: String,
    val languageCode: String?,
    val url: String,
    val bitrate: Int,
    val isOriginal: Boolean,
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
    val audioTracks: List<YouTubeAudioTrack>,
    val relatedVideos: List<YouTubeVideoItem>,
)

data class SignedInSubscriptionsResult(
    val channels: List<YouTubeChannelItem>,
    val videos: List<YouTubeVideoItem>,
)

/**
 * YouTube browse, search, autocomplete suggestions, channels, signed-in Gmail feeds,
 * and full video+audio stream extraction powered by NewPipeExtractor + Innertube WEB.
 */
object YouTubeRepository {

    suspend fun loadTrending(
        kioskId: String? = null,
        countryCode: String? = null,
    ): List<YouTubeVideoItem> = withContext(Dispatchers.IO) {
        StreamResolver.ensureNewPipeInitialized()
        val region = countryCode?.takeIf { it.length == 2 }?.uppercase(Locale.ROOT)
        if (region != null) {
            runCatching {
                NewPipe.setPreferredContentCountry(ContentCountry(region))
                NewPipe.setPreferredLocalization(
                    Localization(Locale.getDefault().language.ifBlank { "en" }, region),
                )
            }
        }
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
            searchVideos("trending")
        }
    }

    suspend fun loadHomeFeed(countryCode: String? = null): List<YouTubeVideoItem> = withContext(Dispatchers.IO) {
        if (!Innertube.cookie.isNullOrBlank()) {
            val root = Innertube.youtubeWebBrowse("FEwhat_to_watch", gl = countryCode)
            val videos = root?.let(::extractWebVideos).orEmpty()
            if (videos.isNotEmpty()) return@withContext videos
        }
        loadTrending(countryCode = countryCode)
    }

    suspend fun loadSignedInSubscriptions(): SignedInSubscriptionsResult = withContext(Dispatchers.IO) {
        if (Innertube.cookie.isNullOrBlank()) {
            return@withContext SignedInSubscriptionsResult(emptyList(), emptyList())
        }
        val videosRoot = Innertube.youtubeWebBrowse("FEsubscriptions")
        val channelsRoot = Innertube.youtubeWebBrowse("FEchannels")
        val videos = videosRoot?.let(::extractWebVideos).orEmpty()
        val channels = (channelsRoot?.let(::extractWebChannels).orEmpty() +
            videosRoot?.let(::extractWebChannels).orEmpty())
            .distinctBy { it.channelId }
        SignedInSubscriptionsResult(channels = channels, videos = videos)
    }

    suspend fun loadSignedInHistory(): List<YouTubeVideoItem> = withContext(Dispatchers.IO) {
        if (Innertube.cookie.isNullOrBlank()) return@withContext emptyList()
        val root = Innertube.youtubeWebBrowse("FEhistory")
        root?.let(::extractWebVideos).orEmpty()
    }

    suspend fun getSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        StreamResolver.ensureNewPipeInitialized()
        runCatching {
            ServiceList.YouTube.suggestionExtractor.suggestionList(trimmed).take(10)
        }.getOrDefault(emptyList())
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
        loadChannelDetail(channelUrl)?.videos.orEmpty()
    }

    suspend fun loadChannelDetail(channelUrl: String): YouTubeChannelDetail? = withContext(Dispatchers.IO) {
        if (channelUrl.isBlank()) return@withContext null
        StreamResolver.ensureNewPipeInitialized()
        runCatching {
            val yt = ServiceList.YouTube
            val info = ChannelInfo.getInfo(yt, channelUrl)
            val videos = runCatching {
                val tabLink = info.tabs.firstOrNull()
                if (tabLink != null) {
                    val tabExtractor: ChannelTabExtractor = yt.getChannelTabExtractor(tabLink)
                    tabExtractor.fetchPage()
                    tabExtractor.initialPage.items
                        .filterIsInstance<StreamInfoItem>()
                        .mapNotNull(::toVideoItem)
                } else {
                    emptyList()
                }
            }.getOrDefault(emptyList())

            val channelAvatar = info.avatars.lastOrNull()?.url
            YouTubeChannelDetail(
                channelId = info.id.orEmpty().ifBlank { channelUrl.substringAfterLast("/") },
                name = info.name.orEmpty().ifBlank { "Channel" },
                url = info.url.orEmpty().ifBlank { channelUrl },
                avatarUrl = channelAvatar,
                bannerUrl = info.banners.lastOrNull()?.url,
                subscriberCount = info.subscriberCount,
                description = info.description.orEmpty(),
                videos = videos.map {
                    if (it.channelAvatarUrl == null) it.copy(channelAvatarUrl = channelAvatar) else it
                },
            )
        }.getOrNull()
    }

    suspend fun getVideoPlaybackInfo(videoId: String): YouTubePlaybackInfo? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        StreamResolver.ensureNewPipeInitialized()
        runCatching {
            val url = "https://www.youtube.com/watch?v=$videoId"
            val info = StreamInfo.getInfo(ServiceList.YouTube, url)

            // Group audio streams by track/language; prefer Original track & M4A for fast seeking
            val groupedAudio = info.audioStreams
                .filter { !it.content.isNullOrBlank() }
                .groupBy { s ->
                    s.audioTrackId?.takeIf { it.isNotBlank() }
                        ?: s.audioLocale?.language?.takeIf { it.isNotBlank() }
                        ?: "original"
                }

            val audioTracks = groupedAudio.mapNotNull { (trackId, streams) ->
                val picked = streams
                    .sortedWith(
                        compareByDescending<org.schabi.newpipe.extractor.stream.AudioStream> {
                            it.format == MediaFormat.M4A
                        }.thenByDescending { it.averageBitrate },
                    )
                    .firstOrNull() ?: return@mapNotNull null
                val isOrig = picked.audioTrackType == AudioTrackType.ORIGINAL || picked.audioTrackType == null
                val langCode = picked.audioLocale?.language?.takeIf { it.isNotBlank() }
                val baseName = picked.audioTrackName?.takeIf { it.isNotBlank() }
                    ?: picked.audioLocale?.displayName?.takeIf { it.isNotBlank() }
                    ?: "Default"
                val label = if (isOrig && !baseName.contains("Original", ignoreCase = true) && groupedAudio.size > 1) {
                    "$baseName (Default)"
                } else if (isOrig && groupedAudio.size == 1) {
                    "Default"
                } else {
                    baseName
                }
                YouTubeAudioTrack(
                    trackId = trackId,
                    label = label,
                    languageCode = langCode,
                    url = picked.content,
                    bitrate = picked.averageBitrate,
                    isOriginal = isOrig,
                )
            }.sortedByDescending { it.isOriginal }

            val defaultAudioUrl = (audioTracks.firstOrNull { it.isOriginal } ?: audioTracks.firstOrNull())?.url

            val dashQualities = if (defaultAudioUrl != null) {
                info.videoOnlyStreams
                    .filter { !it.content.isNullOrBlank() && it.height in 240..1080 }
                    .groupBy { it.height }
                    .mapNotNull { (height, streams) ->
                        // Prefer MPEG_4 (H.264) for fastest hardware keyframe seeking on Android
                        val picked = streams
                            .sortedWith(
                                compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> {
                                    it.format == MediaFormat.MPEG_4
                                }.thenByDescending { it.bitrate },
                            )
                            .firstOrNull() ?: return@mapNotNull null
                        YouTubeVideoQuality(
                            resolution = "${height}p",
                            height = height,
                            videoUrl = picked.content,
                            audioUrl = defaultAudioUrl,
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

            val uploaderUrl = info.uploaderUrl.orEmpty()
            var avatarUrl = info.uploaderAvatars.lastOrNull()?.url
            if (avatarUrl.isNullOrBlank() && uploaderUrl.isNotBlank()) {
                avatarUrl = runCatching {
                    ChannelInfo.getInfo(ServiceList.YouTube, uploaderUrl).avatars.lastOrNull()?.url
                }.getOrNull()
            }

            val related = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull(::toVideoItem)

            YouTubePlaybackInfo(
                videoId = videoId,
                title = info.name.orEmpty().ifBlank { "YouTube Video" },
                channelName = info.uploaderName.orEmpty().ifBlank { "YouTube" },
                channelId = uploaderUrl.substringAfterLast("/"),
                channelUrl = uploaderUrl,
                channelAvatarUrl = avatarUrl,
                subscriberCount = info.uploaderSubscriberCount,
                viewCount = info.viewCount,
                likeCount = info.likeCount,
                description = info.description?.content.orEmpty(),
                qualities = mergedByHeight.values.toList(),
                audioTracks = audioTracks,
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
            channelAvatarUrl = item.uploaderAvatars.lastOrNull()?.url,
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

    private fun extractWebVideos(root: JsonObject): List<YouTubeVideoItem> {
        val out = LinkedHashMap<String, YouTubeVideoItem>()
        fun walk(el: JsonElement) {
            when (el) {
                is JsonObject -> {
                    val renderer = el["videoRenderer"]?.jsonObject
                        ?: el["gridVideoRenderer"]?.jsonObject
                        ?: el["compactVideoRenderer"]?.jsonObject
                    if (renderer != null) {
                        val id = renderer["videoId"]?.jsonPrimitive?.contentOrNull
                        if (!id.isNullOrBlank() && !out.containsKey(id)) {
                            val title = readText(renderer["title"]) ?: "YouTube Video"
                            val channel = readText(renderer["ownerText"])
                                ?: readText(renderer["shortBylineText"])
                                ?: readText(renderer["longBylineText"])
                                ?: "YouTube"
                            val browseId = findBrowseId(renderer["ownerText"])
                                ?: findBrowseId(renderer["shortBylineText"])
                            val thumb = renderer["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray
                                ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                                ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                            val avatar = renderer["channelThumbnailSupportedRenderers"]?.jsonObject
                                ?.get("channelThumbnailWithLinkRenderer")?.jsonObject
                                ?.get("thumbnail")?.jsonObject?.get("thumbnails")?.jsonArray
                                ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                            val durText = readText(renderer["lengthText"])
                            val uploaded = readText(renderer["publishedTimeText"])
                            out[id] = YouTubeVideoItem(
                                videoId = id,
                                title = title,
                                channelName = channel,
                                thumbnailUrl = thumb,
                                durationSeconds = parseDurationSeconds(durText),
                                viewCount = 0L,
                                uploadedText = uploaded,
                                channelUrl = browseId?.let { "https://www.youtube.com/channel/$it" },
                                channelAvatarUrl = avatar,
                            )
                        }
                    }
                    el.values.forEach(::walk)
                }
                is JsonArray -> el.forEach(::walk)
                else -> Unit
            }
        }
        walk(root)
        return out.values.toList()
    }

    private fun extractWebChannels(root: JsonObject): List<YouTubeChannelItem> {
        val out = LinkedHashMap<String, YouTubeChannelItem>()
        fun walk(el: JsonElement) {
            when (el) {
                is JsonObject -> {
                    val renderer = el["channelRenderer"]?.jsonObject
                        ?: el["gridChannelRenderer"]?.jsonObject
                        ?: el["guideEntryRenderer"]?.jsonObject
                    if (renderer != null) {
                        val browseId = renderer["channelId"]?.jsonPrimitive?.contentOrNull
                            ?: renderer["navigationEndpoint"]?.jsonObject
                                ?.get("browseEndpoint")?.jsonObject
                                ?.get("browseId")?.jsonPrimitive?.contentOrNull
                        if (!browseId.isNullOrBlank() && browseId.startsWith("UC") && !out.containsKey(browseId)) {
                            val name = readText(renderer["title"])
                                ?: readText(renderer["formattedTitle"])
                                ?: "Channel"
                            val avatar = renderer["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray
                                ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                            out[browseId] = YouTubeChannelItem(
                                channelId = browseId,
                                name = name,
                                url = "https://www.youtube.com/channel/$browseId",
                                avatarUrl = avatar?.let { if (it.startsWith("//")) "https:$it" else it },
                            )
                        }
                    }
                    el.values.forEach(::walk)
                }
                is JsonArray -> el.forEach(::walk)
                else -> Unit
            }
        }
        walk(root)
        return out.values.toList()
    }

    private fun readText(el: JsonElement?): String? {
        val obj = el as? JsonObject ?: return null
        (obj["simpleText"] as? JsonPrimitive)?.contentOrNull?.let { return it }
        val runs = obj["runs"] as? JsonArray ?: return null
        return runs.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }
            .joinToString("")
            .ifBlank { null }
    }

    private fun findBrowseId(el: JsonElement?): String? {
        val obj = el as? JsonObject ?: return null
        val runs = obj["runs"] as? JsonArray ?: return null
        for (r in runs) {
            val id = (r as? JsonObject)?.get("navigationEndpoint")?.jsonObject
                ?.get("browseEndpoint")?.jsonObject
                ?.get("browseId")?.jsonPrimitive?.contentOrNull
            if (!id.isNullOrBlank()) return id
        }
        return null
    }

    private fun parseDurationSeconds(text: String?): Long {
        if (text.isNullOrBlank()) return 0L
        val parts = text.trim().split(':').mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            1 -> parts[0]
            else -> 0L
        }
    }
}
