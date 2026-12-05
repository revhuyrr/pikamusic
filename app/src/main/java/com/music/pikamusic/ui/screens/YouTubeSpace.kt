package com.music.pikamusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.pikamusic.data.api.ReturnYouTubeDislikeClient
import com.music.pikamusic.data.api.YouTubeVoteStats
import com.music.pikamusic.data.model.Account
import com.music.pikamusic.data.settings.AppSettings
import com.music.pikamusic.data.youtube.SavedYouTubeChannel
import com.music.pikamusic.data.youtube.YouTubeAccountStore
import com.music.pikamusic.data.youtube.YouTubeChannelItem
import com.music.pikamusic.data.youtube.YouTubeRepository
import com.music.pikamusic.data.youtube.YouTubeVideoItem
import com.music.pikamusic.ui.components.IosSwitch
import com.music.pikamusic.ui.components.PillSegmentedControl
import com.music.pikamusic.ui.components.SearchField
import com.music.pikamusic.ui.components.lightweightLiquidGlass
import com.music.pikamusic.ui.components.pikaPressScale
import kotlinx.coroutines.launch

/**
 * Separate YouTube Space inside PikaMusic: own navigation (Home, Subscriptions, Library, Search),
 * own YouTube Video Player (Media3 ExoPlayer + TextureView), and per-account persisted progress.
 */
@Composable
fun YouTubeSpace(
    account: Account?,
    signedIn: Boolean,
    onOpenAccountSelector: () -> Unit,
    onSignInYouTube: () -> Unit,
    onExitToPikaMusic: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeVideo by remember { mutableStateOf<YouTubeVideoItem?>(null) }

    BackHandler(enabled = activeVideo != null || selectedTab != 0) {
        if (activeVideo != null) {
            activeVideo = null
        } else if (selectedTab != 0) {
            selectedTab = 0
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar for YouTube Space
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .pikaPressScale()
                        .lightweightLiquidGlass(RoundedCornerShape(24.dp), MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = onExitToPikaMusic)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFFFF0033),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "YouTube",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "• Switch",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .pikaPressScale()
                        .clip(CircleShape)
                        .lightweightLiquidGlass(CircleShape, MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = onOpenAccountSelector),
                    contentAlignment = Alignment.Center,
                ) {
                    if (account?.thumbnailUrl != null) {
                        AsyncImage(
                            model = account.thumbnailUrl,
                            contentDescription = "Account",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Account",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            // Tab content
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "youtubeSpaceTabs",
                ) { tab ->
                    when (tab) {
                        0 -> YouTubeHomeTab(onPlayVideo = { activeVideo = it })
                        1 -> YouTubeSubscriptionsTab(
                            signedIn = signedIn,
                            onSignInYouTube = onSignInYouTube,
                            onPlayVideo = { activeVideo = it },
                        )
                        2 -> YouTubeLibraryTab(
                            account = account,
                            signedIn = signedIn,
                            onSignInYouTube = onSignInYouTube,
                            onPlayVideo = { activeVideo = it },
                        )
                        else -> YouTubeSearchTab(onPlayVideo = { activeVideo = it })
                    }
                }
            }
        }

        // Liquid Glass bottom navigation pill for YouTube Space
        YouTubeBottomBar(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
        )

        // Full Video Player overlay
        activeVideo?.let { video ->
            YouTubeVideoPlayerSheet(
                initialVideo = video,
                onSelectVideo = { activeVideo = it },
                onClose = { activeVideo = null },
            )
        }
    }
}

@Composable
private fun YouTubeBottomBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = remember {
        listOf(
            "Home" to Icons.Rounded.Home,
            "Subs" to Icons.Rounded.Subscriptions,
            "Library" to Icons.Rounded.VideoLibrary,
            "Search" to Icons.Rounded.Search,
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .lightweightLiquidGlass(RoundedCornerShape(30.dp), MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, (label, icon) ->
            val selected = index == selectedTab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .pikaPressScale()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else Color.Transparent,
                    )
                    .clickable { onSelectTab(index) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun YouTubeHomeTab(
    onPlayVideo: (YouTubeVideoItem) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var selectedCategory by rememberSaveable { mutableIntStateOf(0) }
    var videos by remember { mutableStateOf<List<YouTubeVideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val categories = remember { listOf("Trending", "Music", "Gaming", "Podcasts") }

    fun load(idx: Int) {
        scope.launch {
            loading = true
            videos = when (idx) {
                0 -> YouTubeRepository.loadTrending()
                1 -> YouTubeRepository.searchVideos("official music video", "videos")
                2 -> YouTubeRepository.searchVideos("gaming", "videos")
                else -> YouTubeRepository.searchVideos("podcast", "videos")
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load(selectedCategory) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PillSegmentedControl(
                options = categories,
                selectedIndex = selectedCategory,
                onSelect = { idx ->
                    selectedCategory = idx
                    load(idx)
                },
            )
        }
        if (loading) {
            item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            items(videos, key = { it.videoId }) { video ->
                YouTubeFeedCard(video = video, onClick = { onPlayVideo(video) })
            }
        }
    }
}

@Composable
private fun YouTubeSubscriptionsTab(
    signedIn: Boolean,
    onSignInYouTube: () -> Unit,
    onPlayVideo: (YouTubeVideoItem) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val subscriptions by YouTubeAccountStore.subscriptions.collectAsStateWithLifecycle()
    var selectedChannel by remember { mutableStateOf<SavedYouTubeChannel?>(null) }
    var channelVideos by remember { mutableStateOf<List<YouTubeVideoItem>>(emptyList()) }
    var loadingVideos by remember { mutableStateOf(false) }

    var channelQuery by rememberSaveable { mutableStateOf("") }
    var searchedChannels by remember { mutableStateOf<List<YouTubeChannelItem>>(emptyList()) }
    var searchingChannels by remember { mutableStateOf(false) }

    LaunchedEffect(subscriptions) {
        if (selectedChannel == null && subscriptions.isNotEmpty()) {
            val first = subscriptions.first()
            selectedChannel = first
            loadingVideos = true
            channelVideos = YouTubeRepository.loadChannelVideos(first.url)
            loadingVideos = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!signedIn) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pikaPressScale()
                        .lightweightLiquidGlass(RoundedCornerShape(16.dp), MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = onSignInYouTube)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.AccountCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Sign in with YouTube Account", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("Keep your subscriptions & watch history synced per account", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            SearchField(
                query = channelQuery,
                onQueryChange = { channelQuery = it },
                onSubmit = {
                    scope.launch {
                        searchingChannels = true
                        searchedChannels = YouTubeRepository.searchChannels(channelQuery)
                        searchingChannels = false
                    }
                },
                placeholder = "Find YouTube channels to subscribe…",
                modifier = Modifier
                    .fillMaxWidth()
                    .lightweightLiquidGlass(RoundedCornerShape(14.dp), MaterialTheme.colorScheme.surfaceVariant),
            )
        }

        if (searchingChannels) {
            item {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else if (searchedChannels.isNotEmpty()) {
            items(searchedChannels, key = { it.channelId }) { ch ->
                val isSub = subscriptions.any { it.channelId == ch.channelId }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .lightweightLiquidGlass(RoundedCornerShape(14.dp), MaterialTheme.colorScheme.surfaceVariant)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = ch.avatarUrl,
                        contentDescription = ch.name,
                        modifier = Modifier.size(40.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(ch.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(
                        modifier = Modifier
                            .pikaPressScale()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isSub) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary)
                            .clickable {
                                YouTubeAccountStore.toggleSubscribe(
                                    SavedYouTubeChannel(ch.channelId, ch.name, ch.url, ch.avatarUrl, ch.subscriberCount),
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (isSub) "Subscribed" else "Subscribe",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSub) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }

        if (subscriptions.isNotEmpty()) {
            item {
                Text("Your Subscribed Channels", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(subscriptions, key = { it.channelId }) { ch ->
                        val active = selectedChannel?.channelId == ch.channelId
                        Column(
                            modifier = Modifier
                                .width(76.dp)
                                .pikaPressScale()
                                .clickable {
                                    selectedChannel = ch
                                    scope.launch {
                                        loadingVideos = true
                                        channelVideos = YouTubeRepository.loadChannelVideos(ch.url)
                                        loadingVideos = false
                                    }
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AsyncImage(
                                model = ch.avatarUrl,
                                contentDescription = ch.name,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                                contentScale = ContentScale.Crop,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = ch.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Text(
                    text = "No subscriptions yet — search a channel above or tap Subscribe on any video!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }

        if (loadingVideos) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            items(channelVideos, key = { it.videoId }) { video ->
                YouTubeFeedCard(video = video, onClick = { onPlayVideo(video) })
            }
        }
    }
}

@Composable
private fun YouTubeLibraryTab(
    account: Account?,
    signedIn: Boolean,
    onSignInYouTube: () -> Unit,
    onPlayVideo: (YouTubeVideoItem) -> Unit,
) {
    val history by YouTubeAccountStore.watchHistory.collectAsStateWithLifecycle()
    val watchLater by YouTubeAccountStore.watchLater.collectAsStateWithLifecycle()
    val liked by YouTubeAccountStore.likedVideos.collectAsStateWithLifecycle()
    val pauseHistory by YouTubeAccountStore.pauseHistory.collectAsStateWithLifecycle()
    val autoPlayNext by YouTubeAccountStore.autoPlayNext.collectAsStateWithLifecycle()
    val defaultQuality by YouTubeAccountStore.defaultQualityHeight.collectAsStateWithLifecycle()
    val sponsorBlockEnabled by AppSettings.sponsorBlockEnabled.collectAsStateWithLifecycle()

    var section by rememberSaveable { mutableIntStateOf(0) }
    val sections = remember { listOf("History", "Watch Later", "Liked", "Options") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Account card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .lightweightLiquidGlass(RoundedCornerShape(16.dp), MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(enabled = !signedIn, onClick = onSignInYouTube)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (account?.thumbnailUrl != null) {
                    AsyncImage(model = account.thumbnailUrl, contentDescription = null, modifier = Modifier.size(40.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.Rounded.AccountCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (signedIn) (account?.name ?: "YouTube Account") else "Guest (Sign in to save account progress)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${history.size} watched • ${watchLater.size} saved • ${liked.size} liked",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            PillSegmentedControl(
                options = sections,
                selectedIndex = section,
                onSelect = { section = it },
            )
        }

        when (section) {
            0 -> {
                if (history.isNotEmpty()) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { YouTubeAccountStore.clearHistory() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear watch history", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    items(history, key = { "h_${it.videoId}" }) { item ->
                        YouTubeFeedCard(video = item.toVideoItem(), onClick = { onPlayVideo(item.toVideoItem()) })
                    }
                } else {
                    item { EmptyLibraryNote("No watch history yet") }
                }
            }
            1 -> {
                if (watchLater.isNotEmpty()) {
                    items(watchLater, key = { "wl_${it.videoId}" }) { item ->
                        YouTubeFeedCard(video = item.toVideoItem(), onClick = { onPlayVideo(item.toVideoItem()) })
                    }
                } else {
                    item { EmptyLibraryNote("No Watch Later videos saved") }
                }
            }
            2 -> {
                if (liked.isNotEmpty()) {
                    items(liked, key = { "lk_${it.videoId}" }) { item ->
                        YouTubeFeedCard(video = item.toVideoItem(), onClick = { onPlayVideo(item.toVideoItem()) })
                    }
                } else {
                    item { EmptyLibraryNote("No liked videos yet") }
                }
            }
            else -> {
                item {
                    val qualities = listOf(1080, 720, 480, 360)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .lightweightLiquidGlass(RoundedCornerShape(18.dp), MaterialTheme.colorScheme.surfaceVariant)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Default Video Quality", style = MaterialTheme.typography.titleSmall)
                        PillSegmentedControl(
                            options = qualities.map { "${it}p" },
                            selectedIndex = qualities.indexOf(defaultQuality).coerceAtLeast(1),
                            onSelect = { YouTubeAccountStore.setDefaultQualityHeight(qualities[it]) },
                        )
                        YouTubeOptionRow("Auto-play next video", autoPlayNext, YouTubeAccountStore::setAutoPlayNext)
                        YouTubeOptionRow("SponsorBlock auto-skip", sponsorBlockEnabled, AppSettings::setSponsorBlockEnabled)
                        YouTubeOptionRow("Pause watch history", pauseHistory, YouTubeAccountStore::setPauseHistory)
                    }
                }
            }
        }
    }
}

@Composable
private fun YouTubeSearchTab(
    onPlayVideo: (YouTubeVideoItem) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<YouTubeVideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SearchField(
                query = query,
                onQueryChange = { query = it },
                onSubmit = {
                    scope.launch {
                        loading = true
                        results = YouTubeRepository.searchVideos(query, "videos")
                        loading = false
                    }
                },
                placeholder = "Search YouTube videos…",
                modifier = Modifier
                    .fillMaxWidth()
                    .lightweightLiquidGlass(RoundedCornerShape(14.dp), MaterialTheme.colorScheme.surfaceVariant),
            )
        }
        if (loading) {
            item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            items(results, key = { it.videoId }) { video ->
                YouTubeFeedCard(video = video, onClick = { onPlayVideo(video) })
            }
        }
    }
}

@Composable
private fun YouTubeOptionRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        IosSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun EmptyLibraryNote(text: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun YouTubeFeedCard(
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
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
                    if (video.viewCount > 0) add("${formatCompactNum(video.viewCount)} views")
                    video.uploadedText?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                stats?.takeIf { it.likes > 0 || it.dislikes > 0 }?.let { vote ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Rounded.ThumbUp, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${formatCompactNum(vote.likes)}  •  ${formatCompactNum(vote.dislikes)} dislikes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

private fun formatCompactNum(count: Long): String = when {
    count >= 1_000_000_000 -> "%.1fB".format(count / 1_000_000_000.0)
    count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0)
    count >= 1_000 -> "%.1fK".format(count / 1_000.0)
    else -> count.toString()
}
