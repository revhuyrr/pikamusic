package com.music.pikamusic.ui.screens

import android.content.Context
import android.telephony.TelephonyManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.music.pikamusic.data.youtube.YouTubeChannelDetail
import com.music.pikamusic.data.youtube.YouTubeChannelItem
import com.music.pikamusic.data.youtube.YouTubeRepository
import com.music.pikamusic.data.youtube.YouTubeVideoItem
import com.music.pikamusic.ui.components.IosSwitch
import com.music.pikamusic.ui.components.PillSegmentedControl
import com.music.pikamusic.ui.components.SearchField
import com.music.pikamusic.ui.components.lightweightLiquidGlass
import com.music.pikamusic.ui.components.pikaPressScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private data class ChannelTarget(val url: String, val name: String)

/**
 * Separate YouTube Space inside PikaMusic: own navigation (Home, Subscriptions, Library, Search),
 * country-aware suggestions, signed-in Gmail feeds, Channel pages, search autocomplete,
 * and full Media3 video player.
 */
@Composable
fun YouTubeSpace(
    account: Account?,
    signedIn: Boolean,
    hazeState: HazeState,
    onOpenAccountSelector: () -> Unit,
    onSignInYouTube: () -> Unit,
    onExitToPikaMusic: () -> Unit,
) {
    val context = LocalContext.current
    val detectedCountry = remember(context) { detectUserCountry(context) }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeVideo by remember { mutableStateOf<YouTubeVideoItem?>(null) }
    var activeChannel by remember { mutableStateOf<ChannelTarget?>(null) }

    BackHandler(enabled = activeVideo != null || activeChannel != null || selectedTab != 0) {
        when {
            activeVideo != null -> activeVideo = null
            activeChannel != null -> activeChannel = null
            selectedTab != 0 -> selectedTab = 0
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
        ) {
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

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = detectedCountry.first,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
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
            }

            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "youtubeSpaceTabs",
                ) { tab ->
                    when (tab) {
                        0 -> YouTubeHomeTab(
                            countryCode = detectedCountry.first,
                            countryName = detectedCountry.second,
                            signedIn = signedIn,
                            onPlayVideo = { activeVideo = it },
                            onOpenChannel = { url, name -> activeChannel = ChannelTarget(url, name) },
                        )
                        1 -> YouTubeSubscriptionsTab(
                            signedIn = signedIn,
                            onSignInYouTube = onSignInYouTube,
                            onPlayVideo = { activeVideo = it },
                            onOpenChannel = { url, name -> activeChannel = ChannelTarget(url, name) },
                        )
                        2 -> YouTubeLibraryTab(
                            account = account,
                            signedIn = signedIn,
                            onSignInYouTube = onSignInYouTube,
                            onPlayVideo = { activeVideo = it },
                            onOpenChannel = { url, name -> activeChannel = ChannelTarget(url, name) },
                        )
                        else -> YouTubeSearchTab(
                            onPlayVideo = { activeVideo = it },
                            onOpenChannel = { url, name -> activeChannel = ChannelTarget(url, name) },
                        )
                    }
                }
            }
        }

        // High-contrast bottom navigation bar for YouTube Space
        YouTubeBottomBar(
            selectedTab = selectedTab,
            onSelectTab = {
                activeChannel = null
                selectedTab = it
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
        )

        // Channel Page overlay
        activeChannel?.let { target ->
            YouTubeChannelSheet(
                channelUrl = target.url,
                channelName = target.name,
                onBack = { activeChannel = null },
                onPlayVideo = { activeVideo = it },
            )
        }

        // Full Video Player overlay
        activeVideo?.let { video ->
            YouTubeVideoPlayerSheet(
                initialVideo = video,
                onSelectVideo = { activeVideo = it },
                onOpenChannel = { url, name ->
                    activeVideo = null
                    activeChannel = ChannelTarget(url, name)
                },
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
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val barBg = if (isLight) Color(0xFFF4F4F8).copy(alpha = 0.94f) else Color(0xFF18181F).copy(alpha = 0.94f)
    val borderCol = if (isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.12f)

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
            .clip(RoundedCornerShape(30.dp))
            .background(barBg)
            .border(0.75.dp, borderCol, RoundedCornerShape(30.dp))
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
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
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
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun YouTubeHomeTab(
    countryCode: String,
    countryName: String,
    signedIn: Boolean,
    onPlayVideo: (YouTubeVideoItem) -> Unit,
    onOpenChannel: (String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val watchHistory by YouTubeAccountStore.watchHistory.collectAsStateWithLifecycle()
    val searchHistory by YouTubeAccountStore.searchHistory.collectAsStateWithLifecycle()
    val subscriptions by YouTubeAccountStore.subscriptions.collectAsStateWithLifecycle()

    var selectedCategory by rememberSaveable { mutableIntStateOf(0) }
    var videos by remember { mutableStateOf<List<YouTubeVideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val categories = remember {
        listOf(
            "All",
            "For You",
            "From Searches",
            "Subscriptions",
            "Trending",
            "Music",
            "Gaming",
            "Podcasts",
        )
    }

    fun mergeFeeds(vararg lists: List<YouTubeVideoItem>, excludeIds: Set<String> = emptySet()): List<YouTubeVideoItem> {
        val seen = HashSet<String>(excludeIds)
        val result = ArrayList<YouTubeVideoItem>()
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (list in lists) {
                val item = list.getOrNull(i) ?: continue
                if (seen.add(item.videoId)) {
                    result.add(item)
                }
            }
        }
        return result
    }

    suspend fun loadPersonalized(prioritizePersonal: Boolean): List<YouTubeVideoItem> = coroutineScope {
        val recentWatchedIds = watchHistory.take(4).map { it.videoId }.toSet()
        val searchQueries = searchHistory.take(2).ifEmpty {
            watchHistory.take(2).mapNotNull { item ->
                item.title.split(" ").filter { it.length > 3 }.take(3).joinToString(" ").takeIf { it.isNotBlank() }
            }
        }
        val subChannels = subscriptions.take(2)
        val extraWatchChannel = watchHistory.firstOrNull { hist ->
            val url = hist.channelUrl
            !url.isNullOrBlank() && subChannels.none { it.url == url }
        }

        val homeDeferred = async { YouTubeRepository.loadHomeFeed(countryCode) }
        val searchDeferreds = searchQueries.map { q ->
            async { runCatching { YouTubeRepository.searchVideos(q, "videos") }.getOrDefault(emptyList()) }
        }
        val subDeferreds = subChannels.map { ch ->
            async { runCatching { YouTubeRepository.loadChannelVideos(ch.url) }.getOrDefault(emptyList()) }
        }
        val signedInSubsDeferred = async {
            if (signedIn && subChannels.isEmpty()) {
                runCatching { YouTubeRepository.loadSignedInSubscriptions().videos }.getOrDefault(emptyList())
            } else emptyList()
        }
        val watchChannelDeferred = async {
            extraWatchChannel?.channelUrl?.let { url ->
                runCatching { YouTubeRepository.loadChannelVideos(url) }.getOrDefault(emptyList())
            } ?: emptyList()
        }

        val homeBase = homeDeferred.await()
        val searchFeeds = searchDeferreds.awaitAll().flatten()
        val subFeeds = subDeferreds.awaitAll().flatten() + signedInSubsDeferred.await()
        val watchFeed = watchChannelDeferred.await()

        val merged = if (prioritizePersonal) {
            mergeFeeds(searchFeeds, subFeeds, watchFeed, homeBase, excludeIds = recentWatchedIds)
        } else {
            mergeFeeds(homeBase, searchFeeds, subFeeds, watchFeed, excludeIds = recentWatchedIds)
        }
        merged.ifEmpty { homeBase }
    }

    fun load(idx: Int) {
        scope.launch {
            loading = true
            videos = when (idx) {
                0 -> loadPersonalized(prioritizePersonal = false)
                1 -> loadPersonalized(prioritizePersonal = true)
                2 -> {
                    val queries = searchHistory.take(3)
                    if (queries.isEmpty()) {
                        YouTubeRepository.loadHomeFeed(countryCode)
                    } else {
                        coroutineScope {
                            val lists = queries.map { q ->
                                async { runCatching { YouTubeRepository.searchVideos(q, "videos") }.getOrDefault(emptyList()) }
                            }.awaitAll()
                            mergeFeeds(*lists.toTypedArray())
                        }
                    }
                }
                3 -> coroutineScope {
                    val localLists = subscriptions.take(4).map { ch ->
                        async { runCatching { YouTubeRepository.loadChannelVideos(ch.url) }.getOrDefault(emptyList()) }
                    }.awaitAll()
                    val remote = if (signedIn) {
                        runCatching { YouTubeRepository.loadSignedInSubscriptions().videos }.getOrDefault(emptyList())
                    } else emptyList()
                    mergeFeeds(*localLists.toTypedArray(), remote)
                }
                4 -> YouTubeRepository.loadTrending(countryCode = countryCode)
                5 -> YouTubeRepository.searchVideos("official music video $countryName", "videos")
                6 -> YouTubeRepository.searchVideos("gaming $countryName", "videos")
                else -> YouTubeRepository.searchVideos("podcast $countryName", "videos")
            }
            loading = false
        }
    }

    LaunchedEffect(countryCode, signedIn) { load(selectedCategory) }

    val hasPersonalSignals = searchHistory.isNotEmpty() || watchHistory.isNotEmpty() || subscriptions.isNotEmpty()
    val subtitleText = when (selectedCategory) {
        1 -> if (hasPersonalSignals) "Tailored from your watches, searches & subs • $countryName" else "For You in $countryName ($countryCode)"
        2 -> if (searchHistory.isNotEmpty()) "Based on searches: ${searchHistory.take(3).joinToString(", ")}" else "Search videos to personalize this feed"
        3 -> if (subscriptions.isNotEmpty() || signedIn) "Latest from your subscribed channels" else "Subscribe to channels to see uploads here"
        else -> if (hasPersonalSignals) "Personalized for you • $countryName ($countryCode)" else "Suggested in $countryName ($countryCode)"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                items(categories.indices.toList()) { idx ->
                    val selected = idx == selectedCategory
                    Box(
                        modifier = Modifier
                            .pikaPressScale()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            )
                            .clickable {
                                selectedCategory = idx
                                load(idx)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = categories[idx],
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        item {
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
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
                YouTubeFeedCard(
                    video = video,
                    onClick = { onPlayVideo(video) },
                    onOpenChannel = {
                        video.channelUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            onOpenChannel(url, video.channelName)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun YouTubeSubscriptionsTab(
    signedIn: Boolean,
    onSignInYouTube: () -> Unit,
    onPlayVideo: (YouTubeVideoItem) -> Unit,
    onOpenChannel: (String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val localSubs by YouTubeAccountStore.subscriptions.collectAsStateWithLifecycle()
    var remoteChannels by remember { mutableStateOf<List<YouTubeChannelItem>>(emptyList()) }
    var remoteVideos by remember { mutableStateOf<List<YouTubeVideoItem>>(emptyList()) }
    var selectedChannel by remember { mutableStateOf<SavedYouTubeChannel?>(null) }
    var channelVideos by remember { mutableStateOf<List<YouTubeVideoItem>>(emptyList()) }
    var loadingVideos by remember { mutableStateOf(false) }

    var channelQuery by rememberSaveable { mutableStateOf("") }
    var searchedChannels by remember { mutableStateOf<List<YouTubeChannelItem>>(emptyList()) }
    var searchingChannels by remember { mutableStateOf(false) }

    LaunchedEffect(signedIn) {
        if (signedIn) {
            loadingVideos = true
            val res = YouTubeRepository.loadSignedInSubscriptions()
            remoteChannels = res.channels
            remoteVideos = res.videos
            loadingVideos = false
        }
    }

    val mergedChannels = remember(localSubs, remoteChannels) {
        val map = LinkedHashMap<String, SavedYouTubeChannel>()
        localSubs.forEach { map[it.channelId] = it }
        remoteChannels.forEach { ch ->
            map.putIfAbsent(
                ch.channelId,
                SavedYouTubeChannel(ch.channelId, ch.name, ch.url, ch.avatarUrl, ch.subscriberCount),
            )
        }
        map.values.toList()
    }

    val displayedVideos = if (selectedChannel != null) channelVideos else remoteVideos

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
                        Text("Sign in with Gmail / YouTube", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("Load all your subscribed YouTube channels & feed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                placeholder = "Find YouTube channels…",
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
                val isSub = localSubs.any { it.channelId == ch.channelId }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .lightweightLiquidGlass(RoundedCornerShape(14.dp), MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onOpenChannel(ch.url, ch.name) }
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

        if (mergedChannels.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Subscribed Channels (${mergedChannels.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (selectedChannel != null && remoteVideos.isNotEmpty()) {
                        Text(
                            text = "All",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { selectedChannel = null },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(mergedChannels, key = { it.channelId }) { ch ->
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
                            if (!ch.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ch.avatarUrl,
                                    contentDescription = ch.name,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .border(if (active) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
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
        } else if (!loadingVideos) {
            item {
                Text(
                    text = "No subscriptions yet — sign in with Gmail or search a channel above!",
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
            items(displayedVideos, key = { it.videoId }) { video ->
                YouTubeFeedCard(
                    video = video,
                    onClick = { onPlayVideo(video) },
                    onOpenChannel = {
                        video.channelUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            onOpenChannel(url, video.channelName)
                        }
                    },
                )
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
    onOpenChannel: (String, String) -> Unit,
) {
    val localHistory by YouTubeAccountStore.watchHistory.collectAsStateWithLifecycle()
    val watchLater by YouTubeAccountStore.watchLater.collectAsStateWithLifecycle()
    val liked by YouTubeAccountStore.likedVideos.collectAsStateWithLifecycle()
    val pauseHistory by YouTubeAccountStore.pauseHistory.collectAsStateWithLifecycle()
    val autoPlayNext by YouTubeAccountStore.autoPlayNext.collectAsStateWithLifecycle()
    val defaultQuality by YouTubeAccountStore.defaultQualityHeight.collectAsStateWithLifecycle()
    val preferredAudioLang by YouTubeAccountStore.preferredAudioLanguage.collectAsStateWithLifecycle()
    val sponsorBlockEnabled by AppSettings.sponsorBlockEnabled.collectAsStateWithLifecycle()

    var remoteHistory by remember { mutableStateOf<List<YouTubeVideoItem>>(emptyList()) }
    LaunchedEffect(signedIn) {
        if (signedIn) {
            remoteHistory = YouTubeRepository.loadSignedInHistory()
        }
    }

    val mergedHistory = remember(localHistory, remoteHistory) {
        val map = LinkedHashMap<String, YouTubeVideoItem>()
        localHistory.forEach { map[it.videoId] = it.toVideoItem() }
        remoteHistory.forEach { map.putIfAbsent(it.videoId, it) }
        map.values.toList()
    }

    var section by rememberSaveable { mutableIntStateOf(0) }
    val sections = remember { listOf("History", "Watch Later", "Liked", "Options") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
                        text = if (signedIn) (account?.name ?: "YouTube Account") else "Guest (Sign in with Gmail to sync)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${mergedHistory.size} watched • ${watchLater.size} saved • ${liked.size} liked",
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
                if (mergedHistory.isNotEmpty()) {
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
                                Text("Clear local history", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    items(mergedHistory, key = { "h_${it.videoId}" }) { item ->
                        YouTubeFeedCard(
                            video = item,
                            onClick = { onPlayVideo(item) },
                            onOpenChannel = {
                                item.channelUrl?.takeIf { it.isNotBlank() }?.let { onOpenChannel(it, item.channelName) }
                            },
                        )
                    }
                } else {
                    item { EmptyLibraryNote("No watch history yet") }
                }
            }
            1 -> {
                if (watchLater.isNotEmpty()) {
                    items(watchLater, key = { "wl_${it.videoId}" }) { item ->
                        val v = item.toVideoItem()
                        YouTubeFeedCard(
                            video = v,
                            onClick = { onPlayVideo(v) },
                            onOpenChannel = {
                                v.channelUrl?.takeIf { it.isNotBlank() }?.let { onOpenChannel(it, v.channelName) }
                            },
                        )
                    }
                } else {
                    item { EmptyLibraryNote("No Watch Later videos saved") }
                }
            }
            2 -> {
                if (liked.isNotEmpty()) {
                    items(liked, key = { "lk_${it.videoId}" }) { item ->
                        val v = item.toVideoItem()
                        YouTubeFeedCard(
                            video = v,
                            onClick = { onPlayVideo(v) },
                            onOpenChannel = {
                                v.channelUrl?.takeIf { it.isNotBlank() }?.let { onOpenChannel(it, v.channelName) }
                            },
                        )
                    }
                } else {
                    item { EmptyLibraryNote("No liked videos yet") }
                }
            }
            else -> {
                item {
                    val qualities = listOf(1080, 720, 480, 360)
                    val audioLangs = listOf(
                        "Default" to "default",
                        "English" to "en",
                        "Hindi" to "hi",
                        "Spanish" to "es",
                        "Japanese" to "ja",
                    )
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
                        Text("Preferred Audio Language", style = MaterialTheme.typography.titleSmall)
                        PillSegmentedControl(
                            options = audioLangs.map { it.first },
                            selectedIndex = audioLangs.indexOfFirst { it.second == preferredAudioLang }.coerceAtLeast(0),
                            onSelect = { YouTubeAccountStore.setPreferredAudioLanguage(audioLangs[it].second) },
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
    onOpenChannel: (String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var results by remember { mutableStateOf<List<YouTubeVideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var showSuggestions by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.isBlank()) {
            suggestions = emptyList()
            showSuggestions = false
            return@LaunchedEffect
        }
        delay(220L)
        suggestions = YouTubeRepository.getSearchSuggestions(query)
        showSuggestions = suggestions.isNotEmpty()
    }

    fun submitSearch(term: String) {
        if (term.isBlank()) return
        query = term
        showSuggestions = false
        YouTubeAccountStore.recordSearch(term)
        scope.launch {
            loading = true
            results = YouTubeRepository.searchVideos(term, "videos")
            loading = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SearchField(
                query = query,
                onQueryChange = {
                    query = it
                    showSuggestions = it.isNotBlank()
                },
                onSubmit = { submitSearch(query) },
                placeholder = "Search YouTube videos…",
                modifier = Modifier
                    .fillMaxWidth()
                    .lightweightLiquidGlass(RoundedCornerShape(14.dp), MaterialTheme.colorScheme.surfaceVariant),
            )
        }

        if (showSuggestions && suggestions.isNotEmpty()) {
            items(suggestions) { suggestion ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pikaPressScale()
                        .lightweightLiquidGlass(RoundedCornerShape(12.dp), MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { submitSearch(suggestion) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (loading) {
            item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            items(results, key = { it.videoId }) { video ->
                YouTubeFeedCard(
                    video = video,
                    onClick = { onPlayVideo(video) },
                    onOpenChannel = {
                        video.channelUrl?.takeIf { it.isNotBlank() }?.let { onOpenChannel(it, video.channelName) }
                    },
                )
            }
        }
    }
}

@Composable
private fun YouTubeChannelSheet(
    channelUrl: String,
    channelName: String,
    onBack: () -> Unit,
    onPlayVideo: (YouTubeVideoItem) -> Unit,
) {
    var detail by remember(channelUrl) { mutableStateOf<YouTubeChannelDetail?>(null) }
    var loading by remember(channelUrl) { mutableStateOf(true) }
    val subscriptions by YouTubeAccountStore.subscriptions.collectAsStateWithLifecycle()

    LaunchedEffect(channelUrl) {
        loading = true
        detail = YouTubeRepository.loadChannelDetail(channelUrl)
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                text = detail?.name ?: channelName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            val ch = detail
            val channelId = ch?.channelId ?: channelUrl.substringAfterLast("/")
            val isSubbed = subscriptions.any { it.channelId == channelId }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .lightweightLiquidGlass(RoundedCornerShape(18.dp), MaterialTheme.colorScheme.surfaceVariant)
                            .padding(14.dp),
                    ) {
                        if (!ch?.bannerUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = ch!!.bannerUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!ch?.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ch!!.avatarUrl,
                                    contentDescription = ch.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(56.dp).clip(CircleShape),
                                )
                            } else {
                                Box(
                                    modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ch?.name ?: channelName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if ((ch?.subscriberCount ?: -1L) > 0) {
                                    Text("${formatCompactNum(ch!!.subscriberCount)} subscribers", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .pikaPressScale()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (isSubbed) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary)
                                    .clickable {
                                        YouTubeAccountStore.toggleSubscribe(
                                            SavedYouTubeChannel(
                                                channelId = channelId,
                                                name = ch?.name ?: channelName,
                                                url = ch?.url ?: channelUrl,
                                                avatarUrl = ch?.avatarUrl,
                                                subscriberCount = ch?.subscriberCount ?: -1L,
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
                }
                items(ch?.videos.orEmpty(), key = { it.videoId }) { video ->
                    YouTubeFeedCard(
                        video = video,
                        onClick = { onPlayVideo(video) },
                        onOpenChannel = {},
                    )
                }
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
    onOpenChannel: () -> Unit,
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
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    .clickable(enabled = !video.channelUrl.isNullOrBlank(), onClick = onOpenChannel),
                contentAlignment = Alignment.Center,
            ) {
                if (!video.channelAvatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = video.channelAvatarUrl,
                        contentDescription = video.channelName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = video.channelName,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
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
                    modifier = Modifier.clickable(enabled = !video.channelUrl.isNullOrBlank(), onClick = onOpenChannel),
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

private fun detectUserCountry(context: Context): Pair<String, String> {
    val tm = runCatching { context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager }.getOrNull()
    val code = tm?.networkCountryIso?.takeIf { it.length == 2 }
        ?: tm?.simCountryIso?.takeIf { it.length == 2 }
        ?: Locale.getDefault().country.takeIf { it.length == 2 }
        ?: "US"
    val upper = code.uppercase(Locale.ROOT)
    val display = runCatching { Locale("", upper).displayCountry }.getOrNull()?.takeIf { it.isNotBlank() } ?: upper
    return upper to display
}

private fun formatCompactNum(count: Long): String = when {
    count >= 1_000_000_000 -> "%.1fB".format(count / 1_000_000_000.0)
    count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0)
    count >= 1_000 -> "%.1fK".format(count / 1_000.0)
    else -> count.toString()
}
