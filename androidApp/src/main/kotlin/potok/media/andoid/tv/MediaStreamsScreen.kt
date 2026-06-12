package potok.media.andoid.tv

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import potok.media.andoid.network.ApiClient
import potok.media.andoid.network.MediaCard
import potok.media.andoid.network.StreamUIItem
import potok.media.andoid.plugins.PluginManager
import potok.media.andoid.plugins.PluginStreamEpisode
import potok.media.andoid.tv.theme.PotokTheme

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun MediaStreamsScreen(
    mediaId: Int,
    mediaType: String,
    initialPluginId: String,
    apiClient: ApiClient,
    pluginManager: PluginManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var mediaDetails by remember { mutableStateOf<MediaCard?>(null) }
    var loadingMedia by remember { mutableStateOf(true) }

    val refreshButtonFocusRequester = remember { FocusRequester() }

    LaunchedEffect(loadingMedia) {
        if (!loadingMedia) {
            try {
                refreshButtonFocusRequester.requestFocus()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    var selectedSourceId by remember { mutableStateOf(initialPluginId) }
    var streams by remember { mutableStateOf<List<StreamUIItem>>(emptyList()) }
    var loadingStreams by remember { mutableStateOf(false) }
    var streamsError by remember { mutableStateOf<String?>(null) }

    var refreshTrigger by remember { mutableStateOf(0) }
    var sortOption by remember { mutableStateOf("seedersDesc") }
    var qualityFilter by remember { mutableStateOf("all") }
    var activeTracker by remember { mutableStateOf("all") }

    var sortDialogOpen by remember { mutableStateOf(false) }
    var filterDialogOpen by remember { mutableStateOf(false) }

    val trackers = remember(streams) {
        streams.mapNotNull { it.tracker }.distinct().sorted()
    }

    val filteredAndSortedStreams = remember(streams, qualityFilter, activeTracker, sortOption) {
        streams.filter { stream ->
            val matchesQuality = qualityFilter == "all" ||
                    stream.title.contains(qualityFilter, ignoreCase = true) ||
                    (stream.sizeLabel ?: "").contains(qualityFilter, ignoreCase = true)
            val matchesTracker = activeTracker == "all" || stream.tracker == activeTracker
            matchesQuality && matchesTracker
        }.sortedWith { a, b ->
            when (sortOption) {
                "seedersDesc" -> (b.seeders ?: 0).compareTo(a.seeders ?: 0)
                "sizeDesc" -> (b.sizeBytes ?: 0L).compareTo(a.sizeBytes ?: 0L)
                "sizeAsc" -> (a.sizeBytes ?: 0L).compareTo(b.sizeBytes ?: 0L)
                else -> 0
            }
        }
    }

    // Multi-file episodes selection overlay
    var selectedStreamForEpisodes by remember { mutableStateOf<StreamUIItem?>(null) }
    var torrentEpisodes by remember { mutableStateOf<List<PluginStreamEpisode>>(emptyList()) }
    var loadingEpisodes by remember { mutableStateOf(false) }

    val json = remember { Json { ignoreUnknownKeys = true } }

    BackHandler(enabled = selectedStreamForEpisodes != null || sortDialogOpen || filterDialogOpen) {
        if (selectedStreamForEpisodes != null) {
            selectedStreamForEpisodes = null
        } else if (sortDialogOpen) {
            sortDialogOpen = false
        } else if (filterDialogOpen) {
            filterDialogOpen = false
        }
    }

    // Fetch media details
    LaunchedEffect(mediaId, mediaType) {
        try {
            loadingMedia = true
            mediaDetails = apiClient.getDetail(mediaType, mediaId)
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            loadingMedia = false
        }
    }

    // Auto-select tab if initial plugin ID changes or is empty
    val sources = pluginManager.registeredSources.filter { it.supportedTypes.contains(mediaType) }
    LaunchedEffect(sources, selectedSourceId) {
        if (selectedSourceId.isEmpty() && sources.isNotEmpty()) {
            selectedSourceId = sources.first().id
        }
    }

    // Fetch streams from active plugin
    LaunchedEffect(selectedSourceId, mediaDetails, refreshTrigger) {
        val details = mediaDetails
        if (selectedSourceId.isNotEmpty() && details != null) {
            try {
                loadingStreams = true
                streamsError = null
                streams = emptyList()

                val engine = pluginManager.pluginEngine
                if (engine != null) {
                    val results = engine.search(
                        pluginId = selectedSourceId,
                        queryTitle = details.title,
                        mediaType = mediaType,
                        tmdbId = mediaId
                    )
                    streams = results
                } else {
                    streamsError = "JS Engine не инициализирован"
                }
            } catch (e: Exception) {
                streamsError = e.message ?: "Ошибка поиска раздач"
                e.printStackTrace()
            } finally {
                loadingStreams = false
            }
        }
    }

    // Play video helper
    fun playVideo(streamUrl: String, title: String, season: Int? = null, episode: Int? = null, playlistJson: String? = null) {
        pluginManager.onPlayVideoCallback?.invoke(streamUrl, title, mediaId, mediaType, season, episode, playlistJson, null)
    }

    // Handle stream click
    fun handleStreamSelection(stream: StreamUIItem) {
        val details = mediaDetails ?: return
        val engine = pluginManager.pluginEngine ?: return
        val sourceId = selectedSourceId

        coroutineScope.launch {
            try {
                loadingEpisodes = true
                
                val streamJson = json.encodeToString(StreamUIItem.serializer(), stream)
                val contextJson = buildJsonObject {
                    put("type", mediaType)
                    put("tmdbId", mediaId)
                    put("title", details.title)
                }.toString()

                val isTorrent = !stream.magnet.isNullOrEmpty() || !stream.hash.isNullOrEmpty() || (stream.rawJson?.contains("\"kind\":\"torrent\"") == true)
                if (mediaType == "tv" || isTorrent) {
                    // Fetch files from torrent
                    val resJson = engine.getEpisodes(sourceId, streamJson, contextJson)
                    val payload = json.parseToJsonElement(resJson).jsonObject
                    val epsArray = payload["episodes"]?.jsonArray ?: JsonArray(emptyList())
                    val parsedEpisodes = epsArray.map { json.decodeFromJsonElement<PluginStreamEpisode>(it) }
                    
                    if (mediaType == "movie" && parsedEpisodes.size == 1) {
                        // Exactly 1 video file in the torrent: play it immediately
                        val singleEp = parsedEpisodes[0]
                        val epJson = json.encodeToString(PluginStreamEpisode.serializer(), singleEp)
                        val pbJson = engine.getPlaybackInfo(sourceId, streamJson, epJson, contextJson)
                        val pbPayload = json.parseToJsonElement(pbJson).jsonObject
                        val streamUrl = pbPayload["streamUrl"]?.jsonPrimitive?.content ?: ""
                        val title = pbPayload["title"]?.jsonPrimitive?.content ?: details.title
                        if (streamUrl.isNotEmpty()) {
                            playVideo(streamUrl, title)
                        }
                    } else {
                        // Show files/episodes list selector
                        selectedStreamForEpisodes = stream
                        torrentEpisodes = parsedEpisodes
                    }
                } else {
                    // Movie non-torrent (online balancer): query playback info directly
                    val resJson = engine.getPlaybackInfo(sourceId, streamJson, null, contextJson)
                    val payload = json.parseToJsonElement(resJson).jsonObject
                    val streamUrl = payload["streamUrl"]?.jsonPrimitive?.content ?: ""
                    val title = payload["title"]?.jsonPrimitive?.content ?: details.title
                    if (streamUrl.isNotEmpty()) {
                        playVideo(streamUrl, title)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                loadingEpisodes = false
            }
        }
    }

    // Play selected episode helper
    fun handleEpisodePlay(episode: PluginStreamEpisode) {
        val stream = selectedStreamForEpisodes ?: return
        val details = mediaDetails ?: return
        val engine = pluginManager.pluginEngine ?: return
        val sourceId = selectedSourceId

        coroutineScope.launch {
            try {
                loadingEpisodes = true
                
                val streamJson = json.encodeToString(StreamUIItem.serializer(), stream)
                val epJson = json.encodeToString(PluginStreamEpisode.serializer(), episode)
                val contextJson = buildJsonObject {
                    put("type", mediaType)
                    put("tmdbId", mediaId)
                    put("title", details.title)
                }.toString()

                val resJson = engine.getPlaybackInfo(sourceId, streamJson, epJson, contextJson)
                val payload = json.parseToJsonElement(resJson).jsonObject
                val streamUrl = payload["streamUrl"]?.jsonPrimitive?.content ?: ""
                val title = payload["title"]?.jsonPrimitive?.content ?: "${details.title} - S${episode.season}E${episode.episode}"
                if (streamUrl.isNotEmpty()) {
                    val playlistJson = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(PluginStreamEpisode.serializer()), torrentEpisodes)
                    playVideo(streamUrl, title, episode.season, episode.episode, playlistJson)
                    selectedStreamForEpisodes = null
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                loadingEpisodes = false
            }
        }
    }

    val bgWindowColor = PotokTheme.colors.bgWindow

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgWindowColor)
    ) {
        // Backdrop cover
        mediaDetails?.let { details ->
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(details.backdropSrc ?: details.posterSrc ?: "")
                    .crossfade(true)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(20.dp)
                    .graphicsLayer { alpha = 0.25f }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    bgWindowColor
                                )
                            )
                        )
                    }
            )
        }

        Row(
            modifier = Modifier.fillMaxSize()
        ) {
            // Left sidebar: poster and movie metadata
            Column(
                modifier = Modifier
                    .width(220.dp)
                    .fillMaxHeight()
                    .background(PotokTheme.colors.bgSidebar.copy(alpha = 0.85f))
                    .padding(start = 24.dp, top = 24.dp, bottom = 24.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                mediaDetails?.let { details ->
                    val posterSrc = details.posterSrc
                    if (!posterSrc.isNullOrEmpty()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(posterSrc)
                                .crossfade(true)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.67f)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }

                    Text(
                        text = details.title,
                        color = PotokTheme.colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 20.sp
                    )

                    val origTitle = details.originalTitle ?: details.englishTitle
                    if (!origTitle.isNullOrEmpty()) {
                        Text(
                            text = origTitle,
                            color = PotokTheme.colors.textTertiary,
                            fontSize = 12.sp,
                            lineHeight = 15.sp
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val imdb = details.imdbRating
                        if (imdb != null && imdb > 0.0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .background(PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("★", color = PotokTheme.colors.warning, fontSize = 10.sp)
                                Text(
                                    text = String.format(java.util.Locale.US, "%.1f", imdb),
                                    color = PotokTheme.colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        val kp = details.kpRating
                        if (kp != null && kp > 0.0) {
                            Box(
                                modifier = Modifier
                                    .background(PotokTheme.colors.warning.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                    .border(0.5.dp, PotokTheme.colors.warning, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = String.format(java.util.Locale.US, "КП %.1f", kp),
                                    color = PotokTheme.colors.warning,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        val age = details.ageRating
                        if (!age.isNullOrEmpty()) {
                            Box(
                                modifier = Modifier
                                    .background(PotokTheme.colors.textPrimary.copy(alpha = 0.08f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = age,
                                    color = PotokTheme.colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    val overview = details.overview
                    if (!overview.isNullOrEmpty()) {
                        val overviewScrollState = rememberScrollState()
                        LaunchedEffect(overviewScrollState.maxValue) {
                            if (overviewScrollState.maxValue > 0) {
                                while (true) {
                                    delay(4000)
                                    overviewScrollState.animateScrollTo(
                                        value = overviewScrollState.maxValue,
                                        animationSpec = tween(
                                            durationMillis = overviewScrollState.maxValue * 30,
                                            easing = LinearEasing
                                        )
                                    )
                                    delay(4000)
                                    overviewScrollState.animateScrollTo(
                                        value = 0,
                                        animationSpec = tween(
                                            durationMillis = 1500,
                                            easing = EaseInOut
                                        )
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(overviewScrollState)
                        ) {
                            Text(
                                text = overview,
                                color = PotokTheme.colors.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }


            }

            // Vertical Divider
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(Color.White.copy(alpha = 0.12f))
            )

            // Right panel: Streams list
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(start = 24.dp, top = 24.dp, bottom = 24.dp, end = 24.dp)
            ) {
                // Top header row with title/count and action buttons (Refresh, Sort, Filter)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val countLabel = if (loadingStreams) {
                        "Поиск источников..."
                    } else {
                        val count = filteredAndSortedStreams.size
                        val plural = when {
                            count % 10 == 1 && count % 100 != 11 -> "источник"
                            count % 10 in 2..4 && (count % 100 < 10 || count % 100 >= 20) -> "источника"
                            else -> "источников"
                        }
                        "$count $plural"
                    }

                    Text(
                        text = countLabel,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    // Action buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Refresh Button
                        val refreshInteractionSource = remember { MutableInteractionSource() }
                        val isRefreshFocused by refreshInteractionSource.collectIsFocusedAsState()
                        val refreshContentColor = if (isRefreshFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                        Button(
                            onClick = { refreshTrigger++ },
                            interactionSource = refreshInteractionSource,
                            border = ButtonDefaults.border(
                                border = Border(
                                    border = BorderStroke(1.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.12f)),
                                    shape = RoundedCornerShape(8.dp)
                                ),
                                focusedBorder = Border(
                                    border = BorderStroke(1.dp, PotokTheme.colors.accent),
                                    shape = RoundedCornerShape(8.dp)
                                )
                            ),
                            colors = ButtonDefaults.colors(
                                containerColor = PotokTheme.colors.bgSurfaceHigh,
                                contentColor = PotokTheme.colors.textPrimary,
                                focusedContainerColor = PotokTheme.colors.accent,
                                focusedContentColor = PotokTheme.colors.textAccent
                            ),
                            shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .focusRequester(refreshButtonFocusRequester)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LucideIcon(iconName = "refresh-cw", contentDescription = "Обновить", modifier = Modifier.size(12.dp), tint = refreshContentColor)
                                Text(text = "Обновить", color = refreshContentColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        // Sort Button
                        val sortInteractionSource = remember { MutableInteractionSource() }
                        val isSortFocused by sortInteractionSource.collectIsFocusedAsState()
                        val sortContentColor = if (isSortFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                        val sortChevronColor = if (isSortFocused) PotokTheme.colors.textAccent.copy(alpha = 0.7f) else PotokTheme.colors.textSecondary
                        val sortLabel = when (sortOption) {
                            "seedersDesc" -> "По популярности"
                            "sizeDesc" -> "Сначала большие"
                            "sizeAsc" -> "Сначала маленькие"
                            else -> "Сортировка"
                        }
                        val sortIcon = when (sortOption) {
                            "seedersDesc" -> "flame"
                            "sizeDesc" -> "arrow-up-circle"
                            "sizeAsc" -> "arrow-down-circle"
                            else -> "flame"
                        }
                        Button(
                            onClick = { sortDialogOpen = true },
                            interactionSource = sortInteractionSource,
                            border = ButtonDefaults.border(
                                border = Border(
                                    border = BorderStroke(1.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.12f)),
                                    shape = RoundedCornerShape(8.dp)
                                ),
                                focusedBorder = Border(
                                    border = BorderStroke(1.dp, PotokTheme.colors.accent),
                                    shape = RoundedCornerShape(8.dp)
                                )
                            ),
                            colors = ButtonDefaults.colors(
                                containerColor = PotokTheme.colors.bgSurfaceHigh,
                                contentColor = PotokTheme.colors.textPrimary,
                                focusedContainerColor = PotokTheme.colors.accent,
                                focusedContentColor = PotokTheme.colors.textAccent
                            ),
                            shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LucideIcon(iconName = sortIcon, contentDescription = "Сортировка", modifier = Modifier.size(12.dp), tint = sortContentColor)
                                Text(text = sortLabel, color = sortContentColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                LucideIcon(iconName = "chevron-down", contentDescription = "Открыть список", modifier = Modifier.size(12.dp), tint = sortChevronColor)
                            }
                        }

                        // Filter Button
                        val filterInteractionSource = remember { MutableInteractionSource() }
                        val isFilterFocused by filterInteractionSource.collectIsFocusedAsState()
                        val filterContentColor = if (isFilterFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                        val filterChevronColor = if (isFilterFocused) PotokTheme.colors.textAccent.copy(alpha = 0.7f) else PotokTheme.colors.textSecondary
                        val isFilterActive = qualityFilter != "all" || activeTracker != "all"
                        Button(
                            onClick = { filterDialogOpen = true },
                            interactionSource = filterInteractionSource,
                            border = ButtonDefaults.border(
                                border = Border(
                                    border = BorderStroke(1.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.12f)),
                                    shape = RoundedCornerShape(8.dp)
                                ),
                                focusedBorder = Border(
                                    border = BorderStroke(1.dp, PotokTheme.colors.accent),
                                    shape = RoundedCornerShape(8.dp)
                                )
                            ),
                            colors = ButtonDefaults.colors(
                                containerColor = PotokTheme.colors.bgSurfaceHigh,
                                contentColor = PotokTheme.colors.textPrimary,
                                focusedContainerColor = PotokTheme.colors.accent,
                                focusedContentColor = PotokTheme.colors.textAccent
                            ),
                            shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LucideIcon(iconName = "filter", contentDescription = "Фильтры", modifier = Modifier.size(12.dp), tint = filterContentColor)
                                Text(text = "Фильтры", color = filterContentColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                if (isFilterActive) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(PotokTheme.colors.accent, RoundedCornerShape(3.dp))
                                    )
                                }
                                LucideIcon(iconName = "chevron-down", contentDescription = "Открыть список", modifier = Modifier.size(12.dp), tint = filterChevronColor)
                            }
                        }
                    }
                }

                val streamsStatus = when {
                    loadingStreams -> "loading"
                    streamsError != null -> "error"
                    streams.isEmpty() -> "empty"
                    filteredAndSortedStreams.isEmpty() -> "no_filtered_streams"
                    else -> "content"
                }

                Crossfade(
                    targetState = streamsStatus,
                    animationSpec = tween(durationMillis = 85),
                    label = "StreamsLoadingCrossfade"
                ) { status ->
                    when (status) {
                        "loading" -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                PremiumLoader(color = PotokTheme.colors.accent)
                            }
                        }
                        "error" -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(text = streamsError!!, color = PotokTheme.colors.error, fontSize = 14.sp)
                            }
                        }
                        "empty" -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(text = "Раздачи не найдены", color = PotokTheme.colors.textSecondary, fontSize = 14.sp)
                            }
                        }
                        "no_filtered_streams" -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(text = "Потоков не найдено. Попробуйте сменить фильтры.", color = PotokTheme.colors.textSecondary, fontSize = 14.sp)
                            }
                        }
                        "content" -> {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredAndSortedStreams) { stream ->
                                    var isFocused by remember { mutableStateOf(false) }
                                    val scale by animateFloatAsState(if (isFocused) 1.02f else 1.0f)
                                    val borderCol = if (isFocused) Color.White else Color.Transparent

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                scaleX = scale
                                                scaleY = scale
                                            }
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isFocused) PotokTheme.colors.textPrimary.copy(alpha = 0.08f)
                                                else PotokTheme.colors.textPrimary.copy(alpha = 0.04f)
                                            )
                                            .border(
                                                width = 1.5.dp,
                                                color = if (isFocused) PotokTheme.colors.accent else PotokTheme.colors.textPrimary.copy(alpha = 0.06f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .onFocusChanged { isFocused = it.isFocused }
                                            .clickable { handleStreamSelection(stream) }
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        // Top Row: Title, tags & Size badge
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                                Text(
                                                    text = stream.title,
                                                    color = if (isFocused) PotokTheme.colors.textPrimary else PotokTheme.colors.textSecondary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )

                                                if (stream.tags.isNotEmpty()) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        modifier = Modifier.padding(top = 8.dp)
                                                    ) {
                                                        stream.tags.forEach { tag ->
                                                            Box(
                                                                modifier = Modifier
                                                                    .background(PotokTheme.colors.textPrimary.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                            ) {
                                                                Text(
                                                                    text = tag.value.uppercase(),
                                                                    color = PotokTheme.colors.textSecondary,
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            val sizeText = if (!stream.sizeLabel.isNullOrEmpty()) {
                                                stream.sizeLabel
                                            } else {
                                                formatBytes(stream.sizeBytes)
                                            }
                                            if (!sizeText.isNullOrEmpty()) {
                                                Box(
                                                    modifier = Modifier
                                                        .background(PotokTheme.colors.textPrimary.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = sizeText,
                                                        color = PotokTheme.colors.textPrimary,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }

                                        // Divider
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(1.dp)
                                                .background(PotokTheme.colors.textPrimary.copy(alpha = 0.08f))
                                        )

                                        // Bottom Row: Date & Tracker on Left, Seeders & Leechers on Right
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                val pubDate = stream.publishDate
                                                if (!pubDate.isNullOrEmpty()) {
                                                    Text(
                                                        text = formatPubDate(pubDate),
                                                        color = PotokTheme.colors.textSecondary,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                                Text(
                                                    text = stream.tracker ?: "Unknown",
                                                    color = PotokTheme.colors.textSecondary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(text = "Раздают:", color = PotokTheme.colors.textSecondary, fontSize = 12.sp)
                                                    Text(
                                                        text = "${stream.seeders ?: 0}",
                                                        color = PotokTheme.colors.textPrimary,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(text = "Скачивают:", color = PotokTheme.colors.textSecondary, fontSize = 12.sp)
                                                    Text(
                                                        text = "${stream.leechers ?: 0}",
                                                        color = PotokTheme.colors.textPrimary,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Overlay dialog for TV series / multi-file episodes selector
        if (selectedStreamForEpisodes != null) {
            val focusRequester = remember { FocusRequester() }
            var selectedSeason by remember { mutableStateOf(1) }

            val uniqueSeasons = remember(torrentEpisodes) {
                torrentEpisodes.map { it.season }.distinct().sorted()
            }

            LaunchedEffect(uniqueSeasons) {
                if (uniqueSeasons.isNotEmpty() && !uniqueSeasons.contains(selectedSeason)) {
                    selectedSeason = uniqueSeasons.first()
                }
            }

            val filteredEpisodes = remember(torrentEpisodes, selectedSeason) {
                torrentEpisodes.filter { it.season == selectedSeason }
            }

            LaunchedEffect(torrentEpisodes, loadingEpisodes, selectedSeason) {
                if (!loadingEpisodes && filteredEpisodes.isNotEmpty()) {
                    try {
                        focusRequester.requestFocus()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            val completedCount = remember(torrentEpisodes, mediaDetails?.progress) {
                torrentEpisodes.count { ep ->
                    mediaDetails?.progress?.watchedEpisodes?.any { 
                        it.season == ep.season && it.number == ep.episode 
                    } == true
                }
            }
            val percentage = if (torrentEpisodes.isNotEmpty()) {
                (completedCount.toDouble() / torrentEpisodes.size.toDouble()) * 100
            } else {
                0.0
            }
            val watchedText = if (torrentEpisodes.isNotEmpty()) {
                "Просмотрено серий: $completedCount из ${torrentEpisodes.size} (${percentage.toInt()}%)"
            } else {
                "Выбор серии"
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.8f))
                    .clickable { selectedStreamForEpisodes = null },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(800.dp)
                        .height(500.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PotokTheme.colors.bgSurfaceHigh.copy(alpha = 0.85f))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .clickable(enabled = false) {}
                        .focusGroup()
                        .focusProperties { exit = { FocusRequester.Cancel } }
                        .padding(24.dp)
                ) {
                    // Header row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Back arrow
                        var isBackFocused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (isBackFocused) PotokTheme.colors.accent else Color.White.copy(alpha = 0.08f))
                                .onFocusChanged { isBackFocused = it.isFocused }
                                .focusable()
                                .clickable { selectedStreamForEpisodes = null },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("←", color = if (isBackFocused) PotokTheme.colors.textAccent else Color.White, fontSize = 16.sp)
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = selectedStreamForEpisodes?.title ?: "",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            
                            Spacer(modifier = Modifier.height(2.dp))
                            
                            // Watch progress / subtitle
                            Text(
                                text = watchedText,
                                color = PotokTheme.colors.accent, // themed accent
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        // Close button
                        var isCloseFocused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isCloseFocused) PotokTheme.colors.accent else Color.White.copy(alpha = 0.08f))
                                .onFocusChanged { isCloseFocused = it.isFocused }
                                .focusable()
                                .clickable { selectedStreamForEpisodes = null }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Закрыть", color = if (isCloseFocused) PotokTheme.colors.textAccent else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Divider
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.1f))
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))

                    // Season Selector Tabs if there is more than 1 season
                    if (uniqueSeasons.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            uniqueSeasons.forEachIndexed { sIdx, sNum ->
                                var isTabFocused by remember { mutableStateOf(false) }
                                val isSelected = selectedSeason == sNum
                                val tabBgCol = if (isSelected) {
                                    PotokTheme.colors.accent
                                } else if (isTabFocused) {
                                    Color.White
                                } else {
                                    Color.White.copy(alpha = 0.08f)
                                }
                                val tabFgCol = if (isSelected || isTabFocused) PotokTheme.colors.textAccent else Color.White

                                var tabModifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(tabBgCol)
                                    .onFocusChanged { isTabFocused = it.isFocused }
                                
                                if (sIdx == 0) {
                                    tabModifier = tabModifier.focusRequester(focusRequester)
                                }

                                Box(
                                    modifier = tabModifier
                                        .clickable { selectedSeason = sNum }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Сезон $sNum",
                                        color = tabFgCol,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Crossfade(
                        targetState = loadingEpisodes,
                        animationSpec = tween(durationMillis = 85),
                        label = "EpisodesLoadingCrossfade"
                    ) { loading ->
                        if (loading) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                PremiumLoader(color = PotokTheme.colors.accent)
                            }
                        } else if (filteredEpisodes.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Файлы не найдены", color = PotokTheme.colors.textSecondary, fontSize = 14.sp)
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(filteredEpisodes) { index, ep ->
                                    var isFocused by remember { mutableStateOf(false) }
                                    val bgCol = if (isFocused) PotokTheme.colors.bgSurfaceHighest else PotokTheme.colors.bgSurfaceHigh
                                    val fgCol = PotokTheme.colors.textPrimary

                                    val isWatched = remember(ep, mediaDetails?.progress) {
                                        mediaDetails?.progress?.watchedEpisodes?.any { 
                                            it.season == ep.season && it.number == ep.episode 
                                        } == true
                                    }

                                    var itemModifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bgCol)
                                        .onFocusChanged { isFocused = it.isFocused }

                                    if (index == 0 && uniqueSeasons.size <= 1) {
                                        itemModifier = itemModifier.focusRequester(focusRequester)
                                    }

                                    Row(
                                        modifier = itemModifier
                                            .clickable { handleEpisodePlay(ep) }
                                            .border(
                                                width = if (isFocused) 1.5.dp else 1.dp,
                                                color = if (isFocused) PotokTheme.colors.accent else Color.White.copy(alpha = 0.1f),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // 1. Still frame image with episode number overlay and checked mark if watched
                                        Box(
                                            modifier = Modifier
                                                .width(130.dp)
                                                .height(73.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.Black)
                                        ) {
                                            val imageUrl = if (!ep.stillPath.isNullOrEmpty()) {
                                                ep.stillPath
                                            } else {
                                                mediaDetails?.backdropSrc ?: mediaDetails?.posterSrc ?: ""
                                            }

                                            if (imageUrl.isNotEmpty()) {
                                                AsyncImage(
                                                    model = ImageRequest.Builder(context)
                                                        .data(imageUrl)
                                                        .crossfade(true)
                                                        .build(),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            
                                            // Dark top-left gradient overlay for number readability
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.linearGradient(
                                                            colors = listOf(
                                                                Color.Black.copy(alpha = 0.75f),
                                                                Color.Black.copy(alpha = 0.35f),
                                                                Color.Transparent
                                                            ),
                                                            start = Offset(0f, 0f),
                                                            end = Offset(180f, 110f)
                                                        )
                                                    )
                                            )
                                            
                                            // Large semi-transparent number overlay
                                            Text(
                                                text = ep.episode.toString(),
                                                color = Color.White.copy(alpha = 0.35f),
                                                fontSize = 32.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(start = 8.dp, top = 2.dp)
                                            )

                                            // Checked icon overlay if watched
                                            if (isWatched) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(4.dp)
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(PotokTheme.colors.accent),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "✓",
                                                        color = PotokTheme.colors.textAccent,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(16.dp))

                                        // 2. Title and Season/Airdate
                                        Column(
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = ep.title,
                                                color = fgCol,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            
                                            Spacer(modifier = Modifier.height(4.dp))
                                            
                                            val dateStr = formatAirDate(ep.airDate)
                                            val subtitleText = "Сезон ${ep.season}" + 
                                                (if (dateStr.isNotEmpty()) " • $dateStr" else "") +
                                                (if (isWatched) " • Просмотрено" else "")
                                            Text(
                                                text = subtitleText,
                                                color = PotokTheme.colors.textSecondary,
                                                fontSize = 12.sp
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        // 3. Media Format Badge
                                        val isMp4 = ep.url.contains(".mp4", ignoreCase = true)
                                        val formatLabel = if (isMp4) "MP4" else "MKV"
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    color = Color.White.copy(alpha = 0.08f),
                                                    shape = RoundedCornerShape(4.dp)
                                                )
                                                .border(
                                                    width = 0.5.dp,
                                                    color = Color.White.copy(alpha = 0.15f),
                                                    shape = RoundedCornerShape(4.dp)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = formatLabel,
                                                color = fgCol,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(16.dp))

                                        val playBtnAccent = PotokTheme.colors.accent
                                        // 4. Play Button with Glowing Halo on focus
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .then(
                                                    if (isFocused) {
                                                        Modifier.drawWithContent {
                                                            drawContent()
                                                            val glowWidth = 4.dp.toPx()
                                                            drawCircle(
                                                                color = playBtnAccent.copy(alpha = 0.25f),
                                                                radius = (size.minDimension + glowWidth) / 2f,
                                                                style = Stroke(width = glowWidth)
                                                            )
                                                        }
                                                    } else Modifier
                                                )
                                                .clip(CircleShape)
                                                .background(PotokTheme.colors.accent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "▶",
                                                color = PotokTheme.colors.textAccent,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(start = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Overlay dialog for TV Sorting
        if (sortDialogOpen) {
            val focusRequester = remember { FocusRequester() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.8f))
                    .clickable { sortDialogOpen = false },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(360.dp)
                        .wrapContentHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PotokTheme.colors.bgSurfaceHigh.copy(alpha = 0.85f))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .clickable(enabled = false) {}
                        .focusGroup()
                        .focusProperties { exit = { FocusRequester.Cancel } }
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Сортировка",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    val options = listOf(
                        "seedersDesc" to "По популярности",
                        "sizeDesc" to "Сначала большие",
                        "sizeAsc" to "Сначала маленькие"
                    )

                    options.forEachIndexed { index, (key, label) ->
                        var isItemFocused by remember { mutableStateOf(false) }
                        val isSelected = sortOption == key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isItemFocused) Color.White.copy(alpha = 0.15f)
                                    else if (isSelected) Color.White.copy(alpha = 0.05f)
                                    else Color.Transparent
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isItemFocused) Color.White else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    sortOption = key
                                    sortDialogOpen = false
                                }
                                .then(
                                    if (index == 0) Modifier.focusRequester(focusRequester) else Modifier
                                )
                                .onFocusChanged { isItemFocused = it.isFocused }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) PotokTheme.colors.accent else Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            if (isSelected) {
                                Text("✓", color = PotokTheme.colors.accent, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }

            LaunchedEffect(Unit) {
                try {
                    focusRequester.requestFocus()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        // Overlay dialog for TV Filters
        if (filterDialogOpen) {
            val focusRequester = remember { FocusRequester() }
            val filterScrollState = rememberScrollState()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.8f))
                    .clickable { filterDialogOpen = false },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(420.dp)
                        .height(480.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PotokTheme.colors.bgSurfaceHigh.copy(alpha = 0.85f))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .clickable(enabled = false) {}
                        .focusGroup()
                        .focusProperties { exit = { FocusRequester.Cancel } }
                        .padding(20.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Фильтры",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        
                        val isFilterActive = qualityFilter != "all" || activeTracker != "all"
                        if (isFilterActive) {
                            var isResetFocused by remember { mutableStateOf(false) }
                            Text(
                                text = "Сбросить всё",
                                color = if (isResetFocused) Color.Red else Color.Red.copy(alpha = 0.7f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isResetFocused) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                                    .clickable {
                                        qualityFilter = "all"
                                        activeTracker = "all"
                                        filterDialogOpen = false
                                    }
                                    .onFocusChanged { isResetFocused = it.isFocused }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Content
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(filterScrollState),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Quality Section
                        Column {
                            Text(
                                text = "Качество",
                                color = Color.Gray,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )

                            val qualities = listOf("all", "2160p", "1080p", "720p", "480p")
                            qualities.forEachIndexed { index, q ->
                                var isQFocused by remember { mutableStateOf(false) }
                                val isSelected = qualityFilter == q
                                val qLabel = if (q == "all") "Все качества" else q
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (isQFocused) Color.White.copy(alpha = 0.15f)
                                            else if (isSelected) Color.White.copy(alpha = 0.05f)
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = 0.5.dp,
                                            color = if (isQFocused) Color.White else Color.Transparent,
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .clickable {
                                            qualityFilter = q
                                        }
                                        .then(
                                            if (index == 0) Modifier.focusRequester(focusRequester) else Modifier
                                        )
                                        .onFocusChanged { isQFocused = it.isFocused }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = qLabel,
                                        color = if (isSelected) PotokTheme.colors.accent else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (isSelected) {
                                        Text("✓", color = PotokTheme.colors.accent, fontSize = 13.sp)
                                    }
                                }
                            }
                        }

                        // Divider
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(Color.White.copy(alpha = 0.1f))
                        )

                        // Provider/Tracker Section
                        Column {
                            Text(
                                text = "Провайдер",
                                color = Color.Gray,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )

                            // "All Trackers" option
                            var isAllTrackersFocused by remember { mutableStateOf(false) }
                            val isAllTrackersSelected = activeTracker == "all"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isAllTrackersFocused) Color.White.copy(alpha = 0.15f)
                                        else if (isAllTrackersSelected) Color.White.copy(alpha = 0.05f)
                                        else Color.Transparent
                                    )
                                    .border(
                                        width = 0.5.dp,
                                        color = if (isAllTrackersFocused) Color.White else Color.Transparent,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable {
                                        activeTracker = "all"
                                    }
                                    .onFocusChanged { isAllTrackersFocused = it.isFocused }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Все источники",
                                    color = if (isAllTrackersSelected) PotokTheme.colors.accent else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (isAllTrackersSelected) FontWeight.Bold else FontWeight.Normal
                                )
                                if (isAllTrackersSelected) {
                                    Text("✓", color = PotokTheme.colors.accent, fontSize = 13.sp)
                                }
                            }

                            // Dynamic Trackers List
                            trackers.forEach { tr ->
                                var isTrFocused by remember { mutableStateOf(false) }
                                val isSelected = activeTracker == tr
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (isTrFocused) Color.White.copy(alpha = 0.15f)
                                            else if (isSelected) Color.White.copy(alpha = 0.05f)
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = 0.5.dp,
                                            color = if (isTrFocused) Color.White else Color.Transparent,
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .clickable {
                                            activeTracker = tr
                                        }
                                        .onFocusChanged { isTrFocused = it.isFocused }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = tr,
                                        color = if (isSelected) PotokTheme.colors.accent else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (isSelected) {
                                        Text("✓", color = PotokTheme.colors.accent, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LaunchedEffect(Unit) {
                try {
                    focusRequester.requestFocus()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}

private fun formatAirDate(airDate: String?): String {
    if (airDate.isNullOrEmpty()) return ""
    val parts = airDate.split("-")
    if (parts.size != 3) return airDate
    val day = parts[2].toIntOrNull() ?: return airDate
    val monthNum = parts[1].toIntOrNull() ?: return airDate
    val months = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря"
    )
    if (monthNum in 1..12) {
        return "$day ${months[monthNum - 1]}"
    }
    return airDate
}

private fun formatBytes(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return ""
    val kilobytes = bytes / 1024.0
    val megabytes = kilobytes / 1024.0
    val gigabytes = megabytes / 1024.0
    return when {
        gigabytes >= 1.0 -> String.format("%.2f ГБ", gigabytes)
        megabytes >= 1.0 -> String.format("%.2f МБ", megabytes)
        else -> String.format("%.2f КБ", kilobytes)
    }
}

private fun formatPubDate(dateStr: String?): String {
    if (dateStr.isNullOrEmpty()) return ""
    if (dateStr.contains("назад") || dateStr.contains("вчера") || dateStr.contains("сегодня")) {
        return dateStr
    }
    return try {
        val datePart = dateStr.substringBefore("T")
        val parts = datePart.split("-")
        if (parts.size == 3) {
            val year = parts[0].toIntOrNull() ?: return dateStr
            val month = parts[1].toIntOrNull() ?: return dateStr
            val day = parts[2].toIntOrNull() ?: return dateStr
            
            val cal = java.util.Calendar.getInstance()
            val currentYear = cal.get(java.util.Calendar.YEAR)
            val currentMonth = cal.get(java.util.Calendar.MONTH) + 1
            val currentDay = cal.get(java.util.Calendar.DAY_OF_MONTH)
            
            val diffYears = currentYear - year
            val diffMonths = currentMonth - month
            val diffDays = currentDay - day
            
            val totalMonths = diffYears * 12 + diffMonths
            if (totalMonths > 0) {
                if (totalMonths == 1) {
                    "1 месяц назад"
                } else if (totalMonths in 2..4) {
                    "$totalMonths месяца назад"
                } else {
                    "$totalMonths месяцев назад"
                }
            } else if (diffDays > 0) {
                if (diffDays == 1) {
                    "1 день назад"
                } else if (diffDays in 2..4 || (diffDays > 20 && diffDays % 10 in 2..4)) {
                    "$diffDays дня назад"
                } else if (diffDays % 10 == 1 && diffDays != 11) {
                    "$diffDays день назад"
                } else {
                    "$diffDays дней назад"
                }
            } else {
                "сегодня"
            }
        } else {
            dateStr
        }
    } catch (e: Exception) {
        dateStr
    }
}

