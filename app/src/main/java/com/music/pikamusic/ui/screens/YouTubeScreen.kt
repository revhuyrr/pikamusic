package com.music.pikamusic.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.pikamusic.data.api.ReturnYouTubeDislikeClient
import com.music.pikamusic.data.api.YouTubeVoteStats
import com.music.pikamusic.data.model.Song
import com.music.pikamusic.data.youtube.YouTubeRepository
import com.music.pikamusic.data.youtube.YouTubeVideoItem
import com.music.pikamusic.ui.components.PillSegmentedControl
import com.music.pikamusic.ui.components.SearchField
import com.music.pikamusic.ui.components.lightweightLiquidGlass
import com.music.pikamusic.ui.components.pikaPressScale
import kotlinx.coroutines.launch

/**
 * YouTube Mode powered by NewPipeExtractor + ReturnYouTubeDislike API,
 * rendered with PikaMusic's own UI and Liquid Glass surfaces.
 */
@Composable
fun YouTubeScreen(
    contentPadding: PaddingValues,
    onPlayVideo: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableIntStateOf(0) }
    var videos by remember { mutableStateOf<List<YouTubeVideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    val categories = remember { listOf("Trending", "Music", "Gaming", "Podcasts") }

    fun loadCategory(index: Int) {
        scope.launch {
            loading = true
            videos = when (index) {
                0 -> YouTubeRepository.loadTrending()
                1 -> YouTubeRepository.searchVideos("official music video", "videos")
                2 -> YouTubeRepository.searchVideos("gaming highlights", "videos")
                else -> YouTubeRepository.searchVideos("music podcast interview", "videos")
            }
            loading = false
        }
    }

    fun runSearch(q: String) {
        if (q.isBlank()) {
            loadCategory(selectedCategory)
            return
        }
        scope.launch {
            loading = true
            videos = YouTubeRepository.searchVideos(q, "videos")
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadCategory(selectedCategory)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 20.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SearchField(
                query = query,
                onQueryChange = { query = it },
                onSubmit = { runSearch(query) },
                placeholder = "Search YouTube…",
                modifier = Modifier
                    .fillMaxWidth()
                    .lightweightLiquidGlass(
                        RoundedCornerShape(14.dp),
                        MaterialTheme.colorScheme.surfaceVariant,
                    ),
            )
        }

        item {
            PillSegmentedControl(
                options = categories,
                selectedIndex = selectedCategory,
                onSelect = { idx ->
                    selectedCategory = idx
                    query = ""
                    loadCategory(idx)
                },
            )
        }

        if (loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else if (videos.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No YouTube videos found",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(videos, key = { it.videoId }) { video ->
                YouTubeVideoCard(
                    video = video,
                    onClick = { onPlayVideo(video.toSong()) },
                )
            }
        }
    }
}

@Composable
private fun YouTubeVideoCard(
    video: YouTubeVideoItem,
    onClick: () -> Unit,
) {
    var stats by remember(video.videoId) { mutableStateOf<YouTubeVoteStats?>(null) }
    LaunchedEffect(video.videoId) {
        stats = ReturnYouTubeDislikeClient.getVotes(video.videoId)
    }

    val cardShape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pikaPressScale()
            .lightweightLiquidGlass(cardShape, MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black),
        ) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            val durationLabel = YouTubeVideoItem.formatDuration(video.durationSeconds)
            if (durationLabel != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                val metaParts = buildList {
                    add(video.channelName)
                    if (video.viewCount > 0) add("${formatCompactCount(video.viewCount)} views")
                    video.uploadedText?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AnimatedVisibility(
                    visible = stats != null && (stats!!.likes > 0 || stats!!.dislikes > 0),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    stats?.let { vote ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ThumbUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${formatCompactCount(vote.likes)}  •  ${formatCompactCount(vote.dislikes)} dislikes",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000_000 -> "%.1fB".format(count / 1_000_000_000.0)
    count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0)
    count >= 1_000 -> "%.1fK".format(count / 1_000.0)
    else -> count.toString()
}
