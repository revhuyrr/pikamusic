package com.music.pikamusic.ui.screens

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Environment
import android.view.TextureView
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import coil3.compose.AsyncImage
import com.music.pikamusic.data.Http
import com.music.pikamusic.data.api.ReturnYouTubeDislikeClient
import com.music.pikamusic.data.api.SponsorBlockClient
import com.music.pikamusic.data.api.SponsorSegment
import com.music.pikamusic.data.api.YouTubeVoteStats
import com.music.pikamusic.data.settings.AppSettings
import com.music.pikamusic.data.youtube.SavedYouTubeChannel
import com.music.pikamusic.data.youtube.YouTubeAccountStore
import com.music.pikamusic.data.youtube.YouTubePlaybackInfo
import com.music.pikamusic.data.youtube.YouTubeRepository
import com.music.pikamusic.data.youtube.YouTubeVideoItem
import com.music.pikamusic.data.youtube.YouTubeVideoQuality
import com.music.pikamusic.ui.components.lightweightLiquidGlass
import com.music.pikamusic.ui.components.pikaPressScale
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun YouTubeVideoPlayerSheet(
    initialVideo: YouTubeVideoItem,
    onSelectVideo: (YouTubeVideoItem) -> Unit,
    onOpenChannel: (channelUrl: String, channelName: String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val sponsorBlockEnabled by AppSettings.sponsorBlockEnabled.collectAsStateWithLifecycle()
    val defaultQuality by YouTubeAccountStore.defaultQualityHeight.collectAsStateWithLifecycle()
    val autoPlayNext by YouTubeAccountStore.autoPlayNext.collectAsStateWithLifecycle()
    val subscriptions by YouTubeAccountStore.subscriptions.collectAsStateWithLifecycle()
    val watchLater by YouTubeAccountStore.watchLater.collectAsStateWithLifecycle()
    val likedVideos by YouTubeAccountStore.likedVideos.collectAsStateWithLifecycle()

    var currentVideo by remember(initialVideo.videoId) { mutableStateOf(initialVideo) }
    var playbackInfo by remember(currentVideo.videoId) { mutableStateOf<YouTubePlaybackInfo?>(null) }
    var voteStats by remember(currentVideo.videoId) { mutableStateOf<YouTubeVoteStats?>(null) }
    var sponsorSegments by remember(currentVideo.videoId) { mutableStateOf<List<SponsorSegment>>(emptyList()) }
    var selectedQuality by remember(currentVideo.videoId) { mutableStateOf<YouTubeVideoQuality?>(null) }
    var loadingStreams by remember(currentVideo.videoId) { mutableStateOf(true) }
    var streamError by remember(currentVideo.videoId) { mutableStateOf<String?>(null) }

    var isFullscreen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var videoAspectRatio by remember { mutableFloatStateOf(16f / 9f) }
    var showDescription by remember { mutableStateOf(false) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build()
    }

    val mediaSourceFactory = remember {
        ProgressiveMediaSource.Factory(OkHttpDataSource.Factory(Http.transportClient))
    }

    // Listen to real video dimensions so rotating never stretches the video
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    if (ratio.isFinite() && ratio > 0.2f) {
                        videoAspectRatio = ratio
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            exoPlayer.release()
        }
    }

    LaunchedEffect(isFullscreen) {
        activity?.requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Load video+audio streams, SponsorBlock, and ReturnYouTubeDislike
    LaunchedEffect(currentVideo.videoId) {
        loadingStreams = true
        streamError = null
        YouTubeAccountStore.recordWatch(currentVideo, 0L)
        val info = YouTubeRepository.getVideoPlaybackInfo(currentVideo.videoId)
        playbackInfo = info
        if (info == null || info.qualities.isEmpty()) {
            streamError = "Could not load video streams"
            loadingStreams = false
            return@LaunchedEffect
        }
        val preferred = info.qualities.firstOrNull { it.height <= defaultQuality }
            ?: info.qualities.lastOrNull()
        selectedQuality = preferred
        loadingStreams = false
    }

    LaunchedEffect(currentVideo.videoId) {
        voteStats = ReturnYouTubeDislikeClient.getVotes(currentVideo.videoId)
        sponsorSegments = if (sponsorBlockEnabled) {
            SponsorBlockClient.getSegments(currentVideo.videoId)
        } else {
            emptyList()
        }
    }

    LaunchedEffect(selectedQuality) {
        val q = selectedQuality ?: return@LaunchedEffect
        val resumeAt = positionMs
        val audioUrl = q.audioUrl
        val source = if (q.isVideoOnly && !audioUrl.isNullOrBlank()) {
            val videoSource = mediaSourceFactory.createMediaSource(MediaItem.fromUri(q.videoUrl))
            val audioSource = mediaSourceFactory.createMediaSource(MediaItem.fromUri(audioUrl))
            MergingMediaSource(videoSource, audioSource)
        } else {
            mediaSourceFactory.createMediaSource(MediaItem.fromUri(q.videoUrl))
        }
        exoPlayer.setMediaSource(source)
        exoPlayer.prepare()
        if (resumeAt > 2000L) exoPlayer.seekTo(resumeAt)
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(speed) {
        exoPlayer.setPlaybackSpeed(speed)
    }

    LaunchedEffect(exoPlayer, currentVideo.videoId, sponsorSegments, sponsorBlockEnabled, autoPlayNext) {
        while (true) {
            isPlaying = exoPlayer.isPlaying
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)

            if (sponsorBlockEnabled && isPlaying && sponsorSegments.isNotEmpty()) {
                val hit = sponsorSegments.firstOrNull { positionMs in it.startMs..(it.endMs - 500L) }
                if (hit != null) {
                    exoPlayer.seekTo(hit.endMs)
                }
            }

            if (exoPlayer.playbackState == Player.STATE_ENDED && autoPlayNext) {
                val next = playbackInfo?.relatedVideos?.firstOrNull()
                if (next != null) {
                    positionMs = 0L
                    currentVideo = next
                    onSelectVideo(next)
                }
            }
            delay(400L)
        }
    }

    val speeds = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(if (isFullscreen) Modifier else Modifier.statusBarsPadding().navigationBarsPadding()),
    ) {
        // Video Surface + Controls Overlay (aspect-ratio preserved — never stretched on rotate)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.aspectRatio(16f / 9f))
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { controlsVisible = !controlsVisible },
            contentAlignment = Alignment.Center,
        ) {
            val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else (16f / 9f)
            val videoModifier = if (containerRatio > videoAspectRatio) {
                Modifier.fillMaxHeight().aspectRatio(videoAspectRatio)
            } else {
                Modifier.fillMaxWidth().aspectRatio(videoAspectRatio)
            }

            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).also { tv ->
                        exoPlayer.setVideoTextureView(tv)
                    }
                },
                update = { tv ->
                    exoPlayer.setVideoTextureView(tv)
                },
                modifier = videoModifier,
            )

            if (loadingStreams) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            if (streamError != null) {
                Text(
                    text = streamError.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f))
                        .padding(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onClose) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            selectedQuality?.let { q ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .clickable {
                                            val list = playbackInfo?.qualities.orEmpty()
                                            if (list.isNotEmpty()) {
                                                val idx = list.indexOfFirst { it.height == q.height }
                                                val next = list[(idx + 1) % list.size]
                                                selectedQuality = next
                                                YouTubeAccountStore.setDefaultQualityHeight(next.height)
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Text(q.resolution, color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .clickable {
                                        val idx = speeds.indexOf(speed)
                                        speed = speeds[(idx + 1) % speeds.size]
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text("${speed}x", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { isFullscreen = !isFullscreen }) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = "Fullscreen",
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                        ) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        IconButton(
                            onClick = { exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L) },
                        ) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                        Slider(
                            value = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                            onValueChange = { frac ->
                                if (durationMs > 0) exoPlayer.seekTo((frac * durationMs).toLong())
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(formatMs(positionMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                            Text(formatMs(durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        if (!isFullscreen) {
            val info = playbackInfo
            val channelId = info?.channelId?.takeIf { it.isNotBlank() } ?: currentVideo.channelName
            val channelUrl = info?.channelUrl?.takeIf { it.isNotBlank() } ?: currentVideo.channelUrl.orEmpty()
            val channelName = info?.channelName ?: currentVideo.channelName
            val avatarUrl = info?.channelAvatarUrl ?: currentVideo.channelAvatarUrl
            val isSubbed = subscriptions.any { it.channelId == channelId }
            val isLiked = likedVideos.any { it.videoId == currentVideo.videoId }
            val inWatchLater = watchLater.any { it.videoId == currentVideo.videoId }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = info?.title ?: currentVideo.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.clickable { showDescription = !showDescription },
                    )
                    Spacer(Modifier.height(4.dp))
                    val views = info?.viewCount ?: currentVideo.viewCount
                    val likesText = voteStats?.likes ?: info?.likeCount ?: 0L
                    val dislikesText = voteStats?.dislikes ?: 0L
                    Text(
                        text = buildList {
                            if (views > 0) add("${formatCompact(views)} views")
                            if (likesText > 0) add("${formatCompact(likesText)} likes")
                            if (dislikesText > 0) add("${formatCompact(dislikesText)} dislikes")
                            if (sponsorBlockEnabled && sponsorSegments.isNotEmpty()) {
                                add("SponsorBlock (${sponsorSegments.size})")
                            }
                        }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (showDescription && !info?.description.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = info?.description.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Channel Logo + Name (clickable to open Channel!) + Subscribe
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pikaPressScale()
                            .lightweightLiquidGlass(RoundedCornerShape(16.dp), MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(enabled = channelUrl.isNotBlank()) {
                                onOpenChannel(channelUrl, channelName)
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = channelName,
                                modifier = Modifier.size(40.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = channelName,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = channelName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if ((info?.subscriberCount ?: -1L) > 0) {
                                    "${formatCompact(info!!.subscriberCount)} subscribers • Tap to open"
                                } else {
                                    "Tap to open channel"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .pikaPressScale()
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    if (isSubbed) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary,
                                )
                                .clickable {
                                    YouTubeAccountStore.toggleSubscribe(
                                        SavedYouTubeChannel(
                                            channelId = channelId,
                                            name = channelName,
                                            url = channelUrl,
                                            avatarUrl = avatarUrl,
                                            subscriberCount = info?.subscriberCount ?: -1L,
                                        ),
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = if (isSubbed) "Subscribed" else "Subscribe",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSubbed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }

                // Quick actions: Like, Watch Later, Download Video, Quality chips
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            ActionChip(
                                icon = Icons.Rounded.ThumbUp,
                                label = if (isLiked) "Liked" else "Like",
                                active = isLiked,
                                onClick = { YouTubeAccountStore.toggleLike(currentVideo) },
                            )
                        }
                        item {
                            ActionChip(
                                icon = if (inWatchLater) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                label = if (inWatchLater) "Saved" else "Watch Later",
                                active = inWatchLater,
                                onClick = { YouTubeAccountStore.toggleWatchLater(currentVideo) },
                            )
                        }
                        item {
                            ActionChip(
                                icon = Icons.Rounded.Download,
                                label = "Download",
                                active = false,
                                onClick = {
                                    val downloadable = info?.qualities?.firstOrNull { !it.isVideoOnly }
                                        ?: selectedQuality
                                    if (downloadable != null) {
                                        enqueueVideoDownload(context, info?.title ?: currentVideo.title, downloadable.videoUrl)
                                    } else {
                                        Toast.makeText(context, "Video stream still loading…", Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                        }
                        items(info?.qualities.orEmpty()) { q ->
                            val selected = selectedQuality?.height == q.height
                            Box(
                                modifier = Modifier
                                    .pikaPressScale()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                    )
                                    .clickable {
                                        selectedQuality = q
                                        YouTubeAccountStore.setDefaultQualityHeight(q.height)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = q.resolution,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                val related = info?.relatedVideos.orEmpty()
                if (related.isNotEmpty()) {
                    item {
                        Text(
                            text = "Up Next",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    items(related, key = { it.videoId }) { rel ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pikaPressScale()
                                .lightweightLiquidGlass(RoundedCornerShape(14.dp), MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    positionMs = 0L
                                    currentVideo = rel
                                    onSelectVideo(rel)
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = rel.thumbnailUrl,
                                contentDescription = rel.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(128.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = rel.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = rel.channelName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun enqueueVideoDownload(context: Context, title: String, videoUrl: String) {
    val safeName = title.replace(Regex("[^A-Za-z0-9._ -]"), "_").take(64).ifBlank { "PikaMusic_Video" }
    runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(videoUrl))
            .setTitle(title)
            .setDescription("Downloading YouTube video via PikaMusic")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "PikaMusic/$safeName.mp4")
        dm.enqueue(request)
        Toast.makeText(context, "Downloading to Movies/PikaMusic…", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, "Download failed: ${it.message}", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun ActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .pikaPressScale()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                else MaterialTheme.colorScheme.surfaceVariant,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%d:%02d".format(mins, secs)
}

private fun formatCompact(count: Long): String = when {
    count >= 1_000_000_000 -> "%.1fB".format(count / 1_000_000_000.0)
    count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0)
    count >= 1_000 -> "%.1fK".format(count / 1_000.0)
    else -> count.toString()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
