package com.music.pikamusic.ui.screens

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Environment
import android.view.OrientationEventListener
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import coil3.compose.AsyncImage
import com.music.pikamusic.data.Http
import com.music.pikamusic.playback.ChunkedDataSource
import com.music.pikamusic.data.api.ReturnYouTubeDislikeClient
import com.music.pikamusic.data.api.SponsorBlockClient
import com.music.pikamusic.data.api.SponsorSegment
import com.music.pikamusic.data.api.YouTubeVoteStats
import com.music.pikamusic.data.settings.AppSettings
import com.music.pikamusic.data.youtube.SavedYouTubeChannel
import com.music.pikamusic.data.youtube.YouTubeAccountStore
import com.music.pikamusic.data.youtube.YouTubeAudioTrack
import com.music.pikamusic.data.youtube.YouTubePlaybackInfo
import com.music.pikamusic.data.youtube.YouTubeRepository
import com.music.pikamusic.data.youtube.YouTubeVideoItem
import com.music.pikamusic.data.youtube.YouTubeVideoQuality
import com.music.pikamusic.ui.components.IosSwitch
import com.music.pikamusic.ui.components.PillSegmentedControl
import com.music.pikamusic.ui.components.lightweightLiquidGlass
import com.music.pikamusic.ui.components.pikaPressScale
import kotlinx.coroutines.delay

/**
 * iPhone / iOS-style YouTube Video Player powered by Media3 ExoPlayer + TextureView.
 * Supports smooth seeking (CLOSEST_SYNC + scrub-on-release), Quality & Audio Language
 * selection (defaulting to Original language), Double-Tap +/-10s, Previous/Next,
 * Loop, Share, Dislikes, SponsorBlock, Download, and Channel opening.
 */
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
    val preferredAudioLang by YouTubeAccountStore.preferredAudioLanguage.collectAsStateWithLifecycle()
    val autoPlayNext by YouTubeAccountStore.autoPlayNext.collectAsStateWithLifecycle()
    val subscriptions by YouTubeAccountStore.subscriptions.collectAsStateWithLifecycle()
    val watchLater by YouTubeAccountStore.watchLater.collectAsStateWithLifecycle()
    val likedVideos by YouTubeAccountStore.likedVideos.collectAsStateWithLifecycle()

    var currentVideo by remember(initialVideo.videoId) { mutableStateOf(initialVideo) }
    var previousVideos by remember { mutableStateOf<List<YouTubeVideoItem>>(emptyList()) }
    var playbackInfo by remember(currentVideo.videoId) { mutableStateOf<YouTubePlaybackInfo?>(null) }
    var voteStats by remember(currentVideo.videoId) { mutableStateOf<YouTubeVoteStats?>(null) }
    var sponsorSegments by remember(currentVideo.videoId) { mutableStateOf<List<SponsorSegment>>(emptyList()) }
    var selectedQuality by remember(currentVideo.videoId) { mutableStateOf<YouTubeVideoQuality?>(null) }
    var selectedAudioTrack by remember(currentVideo.videoId) { mutableStateOf<YouTubeAudioTrack?>(null) }
    var loadingStreams by remember(currentVideo.videoId) { mutableStateOf(true) }
    var streamError by remember(currentVideo.videoId) { mutableStateOf<String?>(null) }

    var isFullscreen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var showPlayerSettings by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var loopEnabled by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    // What the user asked for, as opposed to [isPlaying], which also drops while
    // buffering. The play/pause button follows this so it doesn't flicker.
    var playRequested by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(false) }
    // Set when fullscreen is left while the phone is still held sideways.
    var forcePortrait by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var scrubbingFraction by remember { mutableStateOf<Float?>(null) }
    var seekIndicatorText by remember { mutableStateOf<String?>(null) }
    var videoAspectRatio by remember { mutableFloatStateOf(16f / 9f) }
    var showDescription by remember { mutableStateOf(false) }

    val exoPlayer = remember {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 500, 1_500)
            .build()
        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
            }
    }

    // Bounded Range requests via ChunkedDataSource prevent YouTube googlevideo.com
    // from throttling continuous GETs down to ~15 KB/s and stalling mid-playback.
    val mediaSourceFactory = remember {
        val upstream = OkHttpDataSource.Factory(Http.transportClient)
        ProgressiveMediaSource.Factory(ChunkedDataSource.Factory(upstream, 1L * 1024 * 1024))
    }

    val configuration = LocalConfiguration.current
    val isPhone = configuration.smallestScreenWidthDp < 600
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    // Turning a phone sideways is fullscreen too, not only the fullscreen button.
    val immersive = isFullscreen || (isPhone && isLandscape && !forcePortrait)

    fun toggleFullscreen() {
        if (immersive) {
            isFullscreen = false
            forcePortrait = isPhone
        } else {
            forcePortrait = false
            isFullscreen = true
        }
    }

    BackHandler(enabled = immersive) { toggleFullscreen() }

    // Hide the status (notification) and navigation bars while fullscreen.
    // A swipe from the edge still brings them back briefly.
    val view = LocalView.current
    DisposableEffect(immersive, activity) {
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        if (immersive) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (immersive) controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Hand rotation back to the system once the phone is upright again.
    DisposableEffect(forcePortrait) {
        val sensor = if (forcePortrait) {
            object : OrientationEventListener(context) {
                override fun onOrientationChanged(orientation: Int) {
                    if (orientation in 0..20 || orientation in 340..359) forcePortrait = false
                }
            }.also { it.enable() }
        } else {
            null
        }
        onDispose { sensor?.disable() }
    }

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

            override fun onPlayerError(error: PlaybackException) {
                streamError = "Playback error (${error.errorCodeName}) — tap quality to retry"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            exoPlayer.release()
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, showPlayerSettings, scrubbingFraction) {
        if (controlsVisible && isPlaying && !showPlayerSettings && scrubbingFraction == null) {
            delay(3_500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(isFullscreen, forcePortrait) {
        activity?.requestedOrientation = when {
            isFullscreen -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            forcePortrait -> ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(loopEnabled) {
        exoPlayer.repeatMode = if (loopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    LaunchedEffect(seekIndicatorText) {
        if (seekIndicatorText != null) {
            delay(750L)
            seekIndicatorText = null
        }
    }

    fun playVideo(next: YouTubeVideoItem, pushHistory: Boolean = true) {
        if (pushHistory && next.videoId != currentVideo.videoId) {
            previousVideos = (listOf(currentVideo) + previousVideos).take(20)
        }
        // Drop the old stream first, or the new video resumes at its position.
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        positionMs = 0L
        durationMs = 0L
        scrubbingFraction = null
        currentVideo = next
        onSelectVideo(next)
    }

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
        val preferredQual = info.qualities.firstOrNull { it.height <= defaultQuality }
            ?: info.qualities.lastOrNull()
        val preferredAudio = if (preferredAudioLang == "default") {
            info.audioTracks.firstOrNull { it.isOriginal } ?: info.audioTracks.firstOrNull()
        } else {
            info.audioTracks.firstOrNull {
                it.languageCode.equals(preferredAudioLang, ignoreCase = true) ||
                    it.label.contains(preferredAudioLang, ignoreCase = true)
            } ?: info.audioTracks.firstOrNull { it.isOriginal } ?: info.audioTracks.firstOrNull()
        }
        selectedAudioTrack = preferredAudio
        selectedQuality = preferredQual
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

    LaunchedEffect(selectedQuality, selectedAudioTrack) {
        val q = selectedQuality ?: return@LaunchedEffect
        val resumeAt = exoPlayer.currentPosition.coerceAtLeast(positionMs)
        val audioUrl = selectedAudioTrack?.url ?: q.audioUrl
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

    LaunchedEffect(exoPlayer, currentVideo.videoId, sponsorSegments, sponsorBlockEnabled, autoPlayNext, loopEnabled) {
        while (true) {
            isPlaying = exoPlayer.isPlaying
            playRequested = exoPlayer.playWhenReady && exoPlayer.playbackState != Player.STATE_ENDED
            isBuffering = exoPlayer.playbackState == Player.STATE_BUFFERING
            if (scrubbingFraction == null) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            durationMs = exoPlayer.duration.coerceAtLeast(0L)

            if (sponsorBlockEnabled && isPlaying && sponsorSegments.isNotEmpty()) {
                val now = exoPlayer.currentPosition
                val hit = sponsorSegments.firstOrNull { now in it.startMs..(it.endMs - 500L) }
                if (hit != null) {
                    // Must be an exact seek: CLOSEST_SYNC can land on a keyframe
                    // still inside the segment, which skips again forever.
                    exoPlayer.setSeekParameters(SeekParameters.EXACT)
                    exoPlayer.seekTo(hit.endMs)
                    exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                    positionMs = hit.endMs
                    seekIndicatorText = "Skipped ${hit.category}"
                }
            }

            if (!loopEnabled && exoPlayer.playbackState == Player.STATE_ENDED && autoPlayNext) {
                val next = playbackInfo?.relatedVideos?.firstOrNull()
                if (next != null) {
                    playVideo(next)
                }
            }
            delay(350L)
        }
    }

    val speeds = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (immersive) Modifier else Modifier.statusBarsPadding().navigationBarsPadding()),
        ) {
            // iPhone / iOS-style Video Viewport
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (immersive) Modifier.fillMaxSize() else Modifier.aspectRatio(16f / 9f))
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                val jump = if (offset.x < size.width / 2f) -10_000L else 10_000L
                                val target = (exoPlayer.currentPosition + jump).coerceIn(0L, durationMs.coerceAtLeast(0L))
                                exoPlayer.seekTo(target)
                                positionMs = target
                                seekIndicatorText = if (jump < 0) "⏪ 10s" else "10s ⏩"
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else (16f / 9f)
                val videoModifier = if (containerRatio > videoAspectRatio) {
                    Modifier.fillMaxHeight().aspectRatio(videoAspectRatio)
                } else {
                    Modifier.fillMaxWidth().aspectRatio(videoAspectRatio)
                }

                AndroidView(
                    factory = { ctx -> TextureView(ctx).also { exoPlayer.setVideoTextureView(it) } },
                    update = { tv -> exoPlayer.setVideoTextureView(tv) },
                    modifier = videoModifier,
                )

                if (loadingStreams || (isBuffering && streamError == null)) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
                }

                if (streamError != null) {
                    Text(
                        text = streamError.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                // Double-tap / SponsorBlock pill badge
                seekIndicatorText?.let { badge ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 16.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(badge, color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Minimalist iOS / Apple AVPlayer Overlay Controls
                androidx.compose.animation.AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.62f),
                                        Color.Black.copy(alpha = 0.14f),
                                        Color.Black.copy(alpha = 0.72f),
                                    ),
                                ),
                            )
                            .then(if (immersive) Modifier.displayCutoutPadding() else Modifier)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        // Top bar: Minimize + Title & Channel on left, Quality badge + Settings + Fullscreen on right
                        Row(
                            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Minimize",
                                    tint = Color.White.copy(alpha = 0.90f),
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clickable(onClick = onClose),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playbackInfo?.title ?: currentVideo.title,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = playbackInfo?.channelName ?: currentVideo.channelName,
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                selectedQuality?.let { q ->
                                    val badgeLabel = when (q.height) {
                                        1080 -> "FullHD"
                                        720 -> "HD"
                                        else -> q.resolution
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .clickable { showPlayerSettings = true }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = badgeLabel,
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (immersive) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = "Fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clickable { toggleFullscreen() },
                                )
                            }
                        }

                        // Center minimalist iOS transport controls: FastRewind, Play/Pause, FastForward
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(42.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastRewind,
                                contentDescription = "Rewind 10s",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(38.dp)
                                    .pikaPressScale()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                        exoPlayer.seekTo(target)
                                        positionMs = target
                                    },
                            )
                            Icon(
                                imageVector = if (playRequested) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(48.dp)
                                    // The loading spinner takes this spot.
                                    .alpha(if (loadingStreams || isBuffering) 0f else 1f)
                                    .pikaPressScale()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                            exoPlayer.seekTo(0L)
                                            exoPlayer.play()
                                            playRequested = true
                                        } else {
                                            playRequested = !exoPlayer.playWhenReady
                                            exoPlayer.playWhenReady = playRequested
                                        }
                                    },
                            )
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = "Forward 10s",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(38.dp)
                                    .pikaPressScale()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs.coerceAtLeast(0L))
                                        exoPlayer.seekTo(target)
                                        positionMs = target
                                    },
                            )
                        }

                        // Bottom Apple-style white scrubber + elapsed / remaining time
                        Column(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                            val displayFraction = scrubbingFraction
                                ?: if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                            val displayTimeMs = if (scrubbingFraction != null && durationMs > 0) {
                                (scrubbingFraction!! * durationMs).toLong()
                            } else {
                                positionMs
                            }
                            val remainingMs = (durationMs - displayTimeMs).coerceAtLeast(0L)
                            IosScrubber(
                                fraction = displayFraction,
                                scrubbing = scrubbingFraction != null,
                                onScrub = { frac -> scrubbingFraction = frac },
                                onScrubFinished = {
                                    val targetFrac = scrubbingFraction
                                    if (targetFrac != null && durationMs > 0) {
                                        val targetMs = (targetFrac * durationMs).toLong()
                                        exoPlayer.seekTo(targetMs)
                                        positionMs = targetMs
                                    }
                                    scrubbingFraction = null
                                },
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Elapsed on the left, time left on the right, as on iPhone.
                                // Tabular digits keep the labels from jittering.
                                val timeStyle = TextStyle(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                )
                                val timeColor = Color.White.copy(alpha = if (scrubbingFraction != null) 1f else 0.72f)
                                Text(
                                    text = if (durationMs > 0) formatMs(displayTimeMs) else "--:--",
                                    color = timeColor,
                                    style = timeStyle,
                                )
                                Text(
                                    text = if (durationMs > 0) "-${formatMs(remainingMs)}" else "--:--",
                                    color = timeColor,
                                    style = timeStyle,
                                )
                            }
                        }
                    }
                }
            }

            if (!immersive) {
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
                                selectedAudioTrack?.let { add("Audio: ${it.label}") }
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
                                maxLines = 10,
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
                                    modifier = Modifier.size(42.dp).clip(CircleShape),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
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
                                        "${formatCompact(info!!.subscriberCount)} subscribers"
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

                    // All YouTube Action Buttons: Like, Dislike, Share, Save, Download, Quality & Audio
                    item {
                        val likesLabel = voteStats?.likes?.takeIf { it > 0 }?.let { formatCompact(it) } ?: "Like"
                        val dislikesLabel = voteStats?.dislikes?.takeIf { it > 0 }?.let { formatCompact(it) } ?: "Dislike"
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                ActionChip(
                                    icon = Icons.Rounded.ThumbUp,
                                    label = likesLabel,
                                    active = isLiked,
                                    onClick = { YouTubeAccountStore.toggleLike(currentVideo) },
                                )
                            }
                            item {
                                ActionChip(
                                    icon = Icons.Rounded.ThumbDown,
                                    label = dislikesLabel,
                                    active = false,
                                    onClick = {
                                        Toast.makeText(context, "Dislike count from ReturnYouTubeDislike", Toast.LENGTH_SHORT).show()
                                    },
                                )
                            }
                            item {
                                ActionChip(
                                    icon = Icons.Rounded.Share,
                                    label = "Share",
                                    active = false,
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, info?.title ?: currentVideo.title)
                                            putExtra(Intent.EXTRA_TEXT, "https://youtu.be/${currentVideo.videoId}")
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share YouTube Video"))
                                    },
                                )
                            }
                            item {
                                ActionChip(
                                    icon = if (inWatchLater) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    label = if (inWatchLater) "Saved" else "Save",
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
                            item {
                                ActionChip(
                                    icon = Icons.Rounded.Language,
                                    label = selectedAudioTrack?.label ?: "Audio",
                                    active = false,
                                    onClick = { showPlayerSettings = true },
                                )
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
                                    .clickable { playVideo(rel) }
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

        // iPhone-style Player Settings Sheet (Quality, Audio Language, Speed, Loop, Autoplay)
        if (showPlayerSettings) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { showPlayerSettings = false },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {}
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Playback Settings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    val qualities = playbackInfo?.qualities.orEmpty()
                    if (qualities.isNotEmpty()) {
                        Text("Video Quality", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PillSegmentedControl(
                            options = qualities.map { it.resolution },
                            selectedIndex = qualities.indexOfFirst { it.height == selectedQuality?.height }.coerceAtLeast(0),
                            onSelect = { idx ->
                                val picked = qualities[idx]
                                selectedQuality = picked
                                YouTubeAccountStore.setDefaultQualityHeight(picked.height)
                            },
                        )
                    }

                    val audioTracks = playbackInfo?.audioTracks.orEmpty()
                    if (audioTracks.isNotEmpty()) {
                        Text("Audio Language", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PillSegmentedControl(
                            options = audioTracks.map { it.label },
                            selectedIndex = audioTracks.indexOfFirst { it.trackId == selectedAudioTrack?.trackId }.coerceAtLeast(0),
                            onSelect = { idx ->
                                val picked = audioTracks[idx]
                                selectedAudioTrack = picked
                                YouTubeAccountStore.setPreferredAudioLanguage(
                                    if (picked.isOriginal) "default" else (picked.languageCode ?: picked.label),
                                )
                            },
                        )
                    }

                    Text("Playback Speed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PillSegmentedControl(
                        options = speeds.map { "${it}x" },
                        selectedIndex = speeds.indexOf(speed).coerceAtLeast(2),
                        onSelect = { idx -> speed = speeds[idx] },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Auto-play next video", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        IosSwitch(checked = autoPlayNext, onCheckedChange = YouTubeAccountStore::setAutoPlayNext)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Loop video", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        IosSwitch(checked = loopEnabled, onCheckedChange = { loopEnabled = it })
                    }
                }
            }
        }
    }
}

/**
 * The iOS video scrubber: a thumbless rounded bar that grows while held.
 * Tapping or dragging anywhere along it moves the position; the seek itself
 * happens on release.
 */
@Composable
private fun IosScrubber(
    fraction: Float,
    scrubbing: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
) {
    val currentOnScrub by rememberUpdatedState(onScrub)
    val currentOnFinished by rememberUpdatedState(onScrubFinished)
    val barHeight by animateDpAsState(if (scrubbing) 12.dp else 6.dp, label = "scrubberHeight")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .padding(horizontal = 4.dp)
            .semantics {
                contentDescription = "Video position"
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                setProgress { target ->
                    currentOnScrub(target.coerceIn(0f, 1f))
                    currentOnFinished()
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun fractionAt(x: Float) = (x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val down = awaitFirstDown()
                    down.consume()
                    currentOnScrub(fractionAt(down.position.x))
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        currentOnScrub(fractionAt(change.position.x))
                    }
                    currentOnFinished()
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.30f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .background(Color.White.copy(alpha = if (scrubbing) 1f else 0.85f)),
            )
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
            .clip(RoundedCornerShape(14.dp))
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
