package com.music.pikamusic.data.youtube

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SavedYouTubeChannel(
    val channelId: String,
    val name: String,
    val url: String,
    val avatarUrl: String? = null,
    val subscriberCount: Long = -1L,
) {
    fun toChannelItem() = YouTubeChannelItem(
        channelId = channelId,
        name = name,
        url = url,
        avatarUrl = avatarUrl,
        subscriberCount = subscriberCount,
    )
}

@Serializable
data class SavedYouTubeVideo(
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String? = null,
    val durationSeconds: Long = 0L,
    val viewCount: Long = 0L,
    val uploadedText: String? = null,
    val channelUrl: String? = null,
    val watchedAtMs: Long = 0L,
    val positionMs: Long = 0L,
) {
    fun toVideoItem() = YouTubeVideoItem(
        videoId = videoId,
        title = title,
        channelName = channelName,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        viewCount = viewCount,
        uploadedText = uploadedText,
        channelUrl = channelUrl,
    )
}

/**
 * Persists YouTube Space data (Subscriptions, Watch History, Watch Later, Liked Videos,
 * and YouTube playback preferences) per signed-in YouTube/Google account so progress is preserved.
 */
object YouTubeAccountStore {
    private const val PREF_NAME = "pikamusic_youtube_space"
    private const val KEY_PAUSE_HISTORY = "yt_pause_history"
    private const val KEY_AUTOPLAY_NEXT = "yt_autoplay_next"
    private const val KEY_DEFAULT_QUALITY = "yt_default_quality"
    private const val KEY_PREFERRED_AUDIO_LANG = "yt_preferred_audio_lang"

    @PublishedApi internal val json = Json { ignoreUnknownKeys = true }
    @PublishedApi internal lateinit var prefs: SharedPreferences
    private var accountKey: String = "guest"

    private val _subscriptions = MutableStateFlow<List<SavedYouTubeChannel>>(emptyList())
    val subscriptions = _subscriptions.asStateFlow()

    private val _watchHistory = MutableStateFlow<List<SavedYouTubeVideo>>(emptyList())
    val watchHistory = _watchHistory.asStateFlow()

    private val _watchLater = MutableStateFlow<List<SavedYouTubeVideo>>(emptyList())
    val watchLater = _watchLater.asStateFlow()

    private val _likedVideos = MutableStateFlow<List<SavedYouTubeVideo>>(emptyList())
    val likedVideos = _likedVideos.asStateFlow()

    private val _pauseHistory = MutableStateFlow(false)
    val pauseHistory = _pauseHistory.asStateFlow()

    private val _autoPlayNext = MutableStateFlow(true)
    val autoPlayNext = _autoPlayNext.asStateFlow()

    private val _defaultQualityHeight = MutableStateFlow(720)
    val defaultQualityHeight = _defaultQualityHeight.asStateFlow()

    private val _preferredAudioLanguage = MutableStateFlow("default")
    val preferredAudioLanguage = _preferredAudioLanguage.asStateFlow()

    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory = _searchHistory.asStateFlow()

    fun init(context: Context, initialAccountId: String? = null) {
        if (!::prefs.isInitialized) {
            prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            _pauseHistory.value = prefs.getBoolean(KEY_PAUSE_HISTORY, false)
            _autoPlayNext.value = prefs.getBoolean(KEY_AUTOPLAY_NEXT, true)
            _defaultQualityHeight.value = prefs.getInt(KEY_DEFAULT_QUALITY, 720)
            _preferredAudioLanguage.value = prefs.getString(KEY_PREFERRED_AUDIO_LANG, "default") ?: "default"
        }
        setAccountKey(initialAccountId)
    }

    fun setAccountKey(accountId: String?) {
        accountKey = accountId?.takeIf { it.isNotBlank() } ?: "guest"
        if (!::prefs.isInitialized) return
        _subscriptions.value = readList("subs_$accountKey")
        _watchHistory.value = readList("history_$accountKey")
        _watchLater.value = readList("watchlater_$accountKey")
        _likedVideos.value = readList("liked_$accountKey")
        _searchHistory.value = readList("search_$accountKey")
    }

    fun isSubscribed(channelId: String): Boolean =
        _subscriptions.value.any { it.channelId == channelId }

    fun toggleSubscribe(channel: SavedYouTubeChannel) {
        val current = _subscriptions.value
        val updated = if (current.any { it.channelId == channel.channelId }) {
            current.filterNot { it.channelId == channel.channelId }
        } else {
            listOf(channel) + current
        }
        _subscriptions.value = updated
        writeList("subs_$accountKey", updated)
    }

    fun recordWatch(video: YouTubeVideoItem, positionMs: Long = 0L) {
        if (_pauseHistory.value) return
        val entry = SavedYouTubeVideo(
            videoId = video.videoId,
            title = video.title,
            channelName = video.channelName,
            thumbnailUrl = video.thumbnailUrl,
            durationSeconds = video.durationSeconds,
            viewCount = video.viewCount,
            uploadedText = video.uploadedText,
            channelUrl = video.channelUrl,
            watchedAtMs = System.currentTimeMillis(),
            positionMs = positionMs,
        )
        val updated = (listOf(entry) + _watchHistory.value.filterNot { it.videoId == video.videoId }).take(150)
        _watchHistory.value = updated
        writeList("history_$accountKey", updated)
    }

    fun isInWatchLater(videoId: String): Boolean =
        _watchLater.value.any { it.videoId == videoId }

    fun toggleWatchLater(video: YouTubeVideoItem) {
        val current = _watchLater.value
        val updated = if (current.any { it.videoId == video.videoId }) {
            current.filterNot { it.videoId == video.videoId }
        } else {
            listOf(
                SavedYouTubeVideo(
                    videoId = video.videoId,
                    title = video.title,
                    channelName = video.channelName,
                    thumbnailUrl = video.thumbnailUrl,
                    durationSeconds = video.durationSeconds,
                    viewCount = video.viewCount,
                    uploadedText = video.uploadedText,
                    channelUrl = video.channelUrl,
                ),
            ) + current
        }
        _watchLater.value = updated
        writeList("watchlater_$accountKey", updated)
    }

    fun isLiked(videoId: String): Boolean =
        _likedVideos.value.any { it.videoId == videoId }

    fun toggleLike(video: YouTubeVideoItem) {
        val current = _likedVideos.value
        val updated = if (current.any { it.videoId == video.videoId }) {
            current.filterNot { it.videoId == video.videoId }
        } else {
            listOf(
                SavedYouTubeVideo(
                    videoId = video.videoId,
                    title = video.title,
                    channelName = video.channelName,
                    thumbnailUrl = video.thumbnailUrl,
                    durationSeconds = video.durationSeconds,
                    viewCount = video.viewCount,
                    uploadedText = video.uploadedText,
                    channelUrl = video.channelUrl,
                ),
            ) + current
        }
        _likedVideos.value = updated
        writeList("liked_$accountKey", updated)
    }

    fun clearHistory() {
        _watchHistory.value = emptyList()
        writeList("history_$accountKey", emptyList<SavedYouTubeVideo>())
    }

    fun setPauseHistory(value: Boolean) {
        _pauseHistory.value = value
        if (::prefs.isInitialized) prefs.edit().putBoolean(KEY_PAUSE_HISTORY, value).apply()
    }

    fun setAutoPlayNext(value: Boolean) {
        _autoPlayNext.value = value
        if (::prefs.isInitialized) prefs.edit().putBoolean(KEY_AUTOPLAY_NEXT, value).apply()
    }

    fun setDefaultQualityHeight(height: Int) {
        _defaultQualityHeight.value = height
        if (::prefs.isInitialized) prefs.edit().putInt(KEY_DEFAULT_QUALITY, height).apply()
    }

    fun setPreferredAudioLanguage(lang: String) {
        _preferredAudioLanguage.value = lang
        if (::prefs.isInitialized) prefs.edit().putString(KEY_PREFERRED_AUDIO_LANG, lang).apply()
    }

    fun recordSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank() || _pauseHistory.value) return
        val updated = (listOf(trimmed) + _searchHistory.value.filterNot { it.equals(trimmed, ignoreCase = true) }).take(20)
        _searchHistory.value = updated
        writeList("search_$accountKey", updated)
    }

    @PublishedApi
    internal fun getJson(key: String): String? =
        if (::prefs.isInitialized) prefs.getString(key, null) else null

    @PublishedApi
    internal fun putJson(key: String, raw: String) {
        if (!::prefs.isInitialized) return
        prefs.edit().putString(key, raw).apply()
    }

    private inline fun <reified T> readList(key: String): List<T> {
        val raw = getJson(key) ?: return emptyList()
        return runCatching { json.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
    }

    private inline fun <reified T> writeList(key: String, list: List<T>) {
        runCatching {
            putJson(key, json.encodeToString(list))
        }
    }
}
