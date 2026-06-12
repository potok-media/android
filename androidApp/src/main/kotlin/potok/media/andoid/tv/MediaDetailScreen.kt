package potok.media.andoid.tv

import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import potok.media.andoid.network.TvEpisode
import potok.media.andoid.network.TvSeason
import potok.media.andoid.network.CastMember
import potok.media.andoid.tv.theme.PotokTheme
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.ImageLoader
import coil.decode.SvgDecoder
import kotlinx.coroutines.launch
import potok.media.andoid.network.ApiClient
import potok.media.andoid.network.MediaCard
import potok.media.andoid.plugins.PluginManager
import potok.media.andoid.plugins.ExtensionSlotHost
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Composable
fun MediaDetailScreen(
    mediaId: Int,
    mediaType: String,
    apiClient: ApiClient,
    pluginManager: PluginManager,
    onBack: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var media by remember { mutableStateOf<MediaCard?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isError by remember { mutableStateOf(false) }

    // Toggle States (social actions)
    var isWatched by remember { mutableStateOf(false) }
    var inWatchlist by remember { mutableStateOf(false) }
    var isFavorite by remember { mutableStateOf(false) }

    // Synchronize local button states with loaded media data
    LaunchedEffect(media) {
        media?.let { m ->
            isWatched = m.progress?.effectivePercentage?.let { it >= 90.0 } ?: false
            inWatchlist = m.isInWatchlist ?: false
            isFavorite = m.isFavorite ?: false
        }
    }

    fun toggleWatched() {
        val nextState = !isWatched
        isWatched = nextState
        coroutineScope.launch {
            try {
                if (nextState) {
                    apiClient.saveSyncProgress(
                        tmdbId = mediaId.toString(),
                        mediaType = mediaType,
                        progressSeconds = 100,
                        durationSeconds = 100
                    )
                } else {
                    apiClient.removeSyncProgress(
                        tmdbId = mediaId.toString(),
                        mediaType = mediaType
                    )
                }
                // Refresh details to get updated progress count/percentage from server
                val updatedMedia = apiClient.getDetail(mediaType, mediaId)
                media = updatedMedia
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun toggleWatchlist() {
        val nextState = !inWatchlist
        inWatchlist = nextState
        coroutineScope.launch {
            try {
                if (nextState) {
                    apiClient.addSyncWatchlist(mediaId.toString(), mediaType)
                } else {
                    apiClient.removeSyncWatchlist(mediaId.toString(), mediaType)
                }
                val updatedMedia = apiClient.getDetail(mediaType, mediaId)
                media = updatedMedia
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun toggleFavorite() {
        val nextState = !isFavorite
        isFavorite = nextState
        coroutineScope.launch {
            try {
                if (nextState) {
                    apiClient.addSyncFavorite(mediaId.toString(), mediaType)
                } else {
                    apiClient.removeSyncFavorite(mediaId.toString(), mediaType)
                }
                val updatedMedia = apiClient.getDetail(mediaType, mediaId)
                media = updatedMedia
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // The first button in the social actions row is Watched
    val watchedButtonFocusRequester = remember { FocusRequester() }

    // Seasons and Episodes selection states
    var selectedEpisode by remember { mutableStateOf<TvEpisode?>(null) }
    var selectedSeason by remember { mutableStateOf(1) }
    var episodes by remember { mutableStateOf<List<TvEpisode>>(emptyList()) }
    var isEpisodesLoading by remember { mutableStateOf(false) }

    LaunchedEffect(mediaId, selectedSeason) {
        if (mediaType == "tv") {
            isEpisodesLoading = true
            try {
                val response = apiClient.getSeason(mediaId, selectedSeason)
                episodes = response.episodes
            } catch (e: Exception) {
                // handle error
            } finally {
                isEpisodesLoading = false
            }
        }
    }

    // Load main media detail
    LaunchedEffect(mediaId, mediaType) {
        isLoading = true
        isError = false
        try {
            val response = apiClient.getDetail(mediaType, mediaId)
            media = response
            // Auto request focus on the first action button
            coroutineScope.launch {
                try {
                    watchedButtonFocusRequester.requestFocus()
                } catch (e: Exception) {
                    // Safe fallback
                }
            }
        } catch (e: Exception) {
            isError = true
        } finally {
            isLoading = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PotokTheme.colors.bgWindow)
            .onKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK
                ) {
                    onBack()
                    true
                } else false
            }
    ) {
        val detailState = when {
            isLoading -> "loading"
            isError || media == null -> "error"
            else -> "content"
        }

        Crossfade(
            targetState = detailState,
            animationSpec = tween(durationMillis = 85),
            label = "MediaDetailCrossfade"
        ) { state ->
            when (state) {
                "loading" -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        PremiumLoader(color = PotokTheme.colors.accent)
                    }
                }
                "error" -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Ошибка загрузки деталей медиа", color = Color.Red, fontSize = 18.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                isLoading = true
                                isError = false
                                coroutineScope.launch {
                                    try {
                                        media = apiClient.getDetail(mediaType, mediaId)
                                    } catch (e: Exception) {
                                        isError = true
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            },
                            colors = ButtonDefaults.colors(
                                containerColor = PotokTheme.colors.bgSurfaceHigh,
                                contentColor = PotokTheme.colors.textPrimary,
                                focusedContainerColor = PotokTheme.colors.accent,
                                focusedContentColor = PotokTheme.colors.textAccent
                            )
                        ) {
                            Text("Повторить попытку")
                        }
                    }
                }
                "content" -> {
            val currentMedia = media!!
            val mediaJson = remember(currentMedia) {
                kotlinx.serialization.json.Json.encodeToJsonElement(MediaCard.serializer(), currentMedia)
            }
            val context = LocalContext.current
            val originalTitle = currentMedia.originalTitle
            val numSeasons = currentMedia.numberOfSeasons

            // Backdrop image request
            val backdropRequest = remember(currentMedia.id, currentMedia.backdropSrc) {
                ImageRequest.Builder(context)
                    .data(currentMedia.backdropSrc ?: currentMedia.posterSrc ?: "")
                    .crossfade(false)
                    .allowHardware(true)
                    .build()
            }

            val listState = rememberLazyListState()

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(PotokTheme.colors.bgWindow),
                contentPadding = PaddingValues(bottom = 48.dp)
            ) {
                // Section 1: Hero & Main Details
                item {
                    val bgWindow = PotokTheme.colors.bgWindow
                    Box(
                        modifier = Modifier
                            .fillParentMaxHeight()
                            .fillMaxWidth()
                            .preventBringIntoView()
                            .onFocusChanged { state ->
                                if (state.hasFocus) {
                                    coroutineScope.launch {
                                        listState.smoothScrollToTop()
                                    }
                                }
                            }
                    ) {
                        // 1. Immersive backdrop image with vertical gradient drawn in a single draw pass (GPU Optimization)
                        AsyncImage(
                            model = backdropRequest,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                bgWindow.copy(alpha = 0.5f),
                                                bgWindow.copy(alpha = 0.95f),
                                                bgWindow
                                            ),
                                            startY = 0f,
                                            endY = size.height
                                        )
                                    )
                                }
                        )

                        // 2. Details Content layout (matches web client design: left sidebar with logo & actions, right side with overview)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 48.dp, end = 48.dp, bottom = 48.dp, top = 24.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(top = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(48.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                // Left Column: Logo & Action buttons
                                Column(
                                    modifier = Modifier.width(280.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    // Movie Title or Logo
                                    if (!currentMedia.logoSrc.isNullOrEmpty()) {
                                        val logoRequest = remember(currentMedia.id, currentMedia.logoSrc) {
                                            ImageRequest.Builder(context)
                                                .data(currentMedia.logoSrc)
                                                .crossfade(false)
                                                .allowHardware(true)
                                                .build()
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(280.dp)
                                                .height(110.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AsyncImage(
                                                model = logoRequest,
                                                contentDescription = currentMedia.title,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = currentMedia.title,
                                            fontSize = 32.sp,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 38.sp,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(280.dp)
                                        )
                                    }

                                    ExtensionSlotHost(
                                        slotName = "media-actions",
                                        pluginManager = pluginManager,
                                        modifier = Modifier.fillMaxWidth(),
                                        props = buildJsonObject {
                                            put("mediaId", mediaId)
                                            put("tmdbId", mediaId)
                                            put("mediaType", mediaType)
                                            put("title", currentMedia.title)
                                            val ot = currentMedia.originalTitle
                                            if (ot != null) put("originalTitle", ot)
                                            put("media", mediaJson)
                                        }
                                    )

                                    // Social Actions Row
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        // Button 1: Watched (Eye icon)
                                        val isWatchedFocusedSource = remember { MutableInteractionSource() }
                                        val isWatchedFocused by isWatchedFocusedSource.collectIsFocusedAsState()
                                        Button(
                                            onClick = { toggleWatched() },
                                            shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp)),
                                            colors = ButtonDefaults.colors(
                                                containerColor = if (isWatched) PotokTheme.colors.accent.copy(alpha = 0.25f) else PotokTheme.colors.bgSurfaceHigh,
                                                contentColor = if (isWatched) PotokTheme.colors.textPrimary else PotokTheme.colors.textSecondary,
                                                focusedContainerColor = PotokTheme.colors.accent,
                                                focusedContentColor = PotokTheme.colors.textAccent
                                            ),
                                            contentPadding = PaddingValues(0.dp),
                                            interactionSource = isWatchedFocusedSource,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .focusRequester(watchedButtonFocusRequester)
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                val iconColor = when {
                                                    isWatchedFocused -> PotokTheme.colors.textAccent
                                                    isWatched -> PotokTheme.colors.accent
                                                    else -> PotokTheme.colors.textPrimary
                                                }
                                                LucideIcon(
                                                    iconName = "eye",
                                                    contentDescription = "Просмотрено",
                                                    tint = iconColor,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        // Button 2: Watchlist (Bookmark icon)
                                        val isWatchlistFocusedSource = remember { MutableInteractionSource() }
                                        val isWatchlistFocused by isWatchlistFocusedSource.collectIsFocusedAsState()
                                        Button(
                                            onClick = { toggleWatchlist() },
                                            shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp)),
                                            colors = ButtonDefaults.colors(
                                                containerColor = if (inWatchlist) PotokTheme.colors.accent.copy(alpha = 0.25f) else PotokTheme.colors.bgSurfaceHigh,
                                                contentColor = if (inWatchlist) PotokTheme.colors.textPrimary else PotokTheme.colors.textSecondary,
                                                focusedContainerColor = PotokTheme.colors.accent,
                                                focusedContentColor = PotokTheme.colors.textAccent
                                            ),
                                            contentPadding = PaddingValues(0.dp),
                                            interactionSource = isWatchlistFocusedSource,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                val iconColor = when {
                                                    isWatchlistFocused -> PotokTheme.colors.textAccent
                                                    inWatchlist -> PotokTheme.colors.warning
                                                    else -> PotokTheme.colors.textPrimary
                                                }
                                                LucideIcon(
                                                    iconName = "bookmark",
                                                    contentDescription = "Запланировано",
                                                    tint = iconColor,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        // Button 3: Favorite (Star icon)
                                        val isFavoriteFocusedSource = remember { MutableInteractionSource() }
                                        val isFavoriteFocused by isFavoriteFocusedSource.collectIsFocusedAsState()
                                        Button(
                                            onClick = { toggleFavorite() },
                                            shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp)),
                                            colors = ButtonDefaults.colors(
                                                containerColor = if (isFavorite) PotokTheme.colors.accent.copy(alpha = 0.25f) else PotokTheme.colors.bgSurfaceHigh,
                                                contentColor = if (isFavorite) PotokTheme.colors.error else PotokTheme.colors.textSecondary,
                                                focusedContainerColor = PotokTheme.colors.accent,
                                                focusedContentColor = PotokTheme.colors.textAccent
                                            ),
                                            contentPadding = PaddingValues(0.dp),
                                            interactionSource = isFavoriteFocusedSource,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                val iconColor = when {
                                                    isFavoriteFocused -> PotokTheme.colors.textAccent
                                                    isFavorite -> PotokTheme.colors.error
                                                    else -> PotokTheme.colors.textPrimary
                                                }
                                                LucideIcon(
                                                    iconName = "star",
                                                    contentDescription = "Избранное",
                                                    tint = iconColor,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Right Column: Title, Metadata, Description
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (selectedEpisode != null) {
                                        val ep = selectedEpisode!!
                                        Text(
                                            text = "S${ep.seasonNumber} • E${ep.episodeNumber} — ${ep.name}",
                                            fontSize = 24.sp,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 28.sp
                                        )

                                        // Metadata Row: Air date, 1080p, Genres
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        ) {
                                            ep.airDate?.let {
                                                val formatted = formatDate(it)
                                                Text(text = formatted, color = PotokTheme.colors.textSecondary, fontSize = 13.sp)
                                            }
                                            Text(text = "• 1080p", color = PotokTheme.colors.textSecondary, fontSize = 13.sp)
                                            if (!currentMedia.genres.isNullOrEmpty()) {
                                                Text(
                                                    text = "• ${currentMedia.genres}",
                                                    color = PotokTheme.colors.textTertiary,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        // Episode Description
                                        Text(
                                            text = ep.overview ?: "Описание эпизода отсутствует.",
                                            fontSize = 14.sp,
                                            color = PotokTheme.colors.textSecondary,
                                            maxLines = 5,
                                            lineHeight = 20.sp
                                        )

                                        Spacer(modifier = Modifier.height(12.dp))

                                        // Reset button to return to serial details
                                        Button(
                                            onClick = { selectedEpisode = null },
                                            colors = ButtonDefaults.colors(
                                                containerColor = PotokTheme.colors.bgSurfaceHigh,
                                                contentColor = PotokTheme.colors.textPrimary,
                                                focusedContainerColor = PotokTheme.colors.accent,
                                                focusedContentColor = PotokTheme.colors.textAccent
                                            ),
                                            modifier = Modifier.height(36.dp)
                                        ) {
                                            Text("← Вернуться к описанию сериала", fontSize = 12.sp)
                                        }
                                    } else {
                                        // Title / Original Title on the right
                                        val displayTitle = if (!originalTitle.isNullOrEmpty()) {
                                            originalTitle
                                        } else if (!currentMedia.logoSrc.isNullOrEmpty()) {
                                            currentMedia.title
                                        } else {
                                            null
                                        }

                                        displayTitle?.let {
                                            Text(
                                                text = it,
                                                fontSize = 28.sp,
                                                color = PotokTheme.colors.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                lineHeight = 34.sp
                                            )
                                        }

                                        // Metadata Row: Studio, Year, Ratings, Genres, Seasons
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        ) {
                                            if (!currentMedia.studioLogoSrc.isNullOrEmpty()) {
                                                val studioLogoRequest = remember(currentMedia.id, currentMedia.studioLogoSrc) {
                                                    ImageRequest.Builder(context)
                                                        .data(currentMedia.studioLogoSrc)
                                                        .crossfade(false)
                                                        .allowHardware(true)
                                                        .build()
                                                }
                                                AsyncImage(
                                                    model = studioLogoRequest,
                                                    contentDescription = "Studio",
                                                    contentScale = ContentScale.Fit,
                                                    colorFilter = ColorFilter.tint(PotokTheme.colors.textPrimary),
                                                    modifier = Modifier
                                                        .height(16.dp)
                                                        .align(Alignment.CenterVertically)
                                                )
                                            }

                                            currentMedia.subtitle?.let {
                                                Text(text = it, color = PotokTheme.colors.textSecondary, fontSize = 13.sp)
                                            }

                                            currentMedia.kpRating?.let {
                                                Text(
                                                    text = "КП ${String.format(java.util.Locale.US, "%.1f", it)}",
                                                    color = PotokTheme.colors.textPrimary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .background(PotokTheme.colors.warning, RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }

                                            currentMedia.imdbRating?.let {
                                                Text(
                                                    text = "IMDb ${String.format(java.util.Locale.US, "%.1f", it)}",
                                                    color = PotokTheme.colors.textPrimary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .background(PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }

                                            if (!currentMedia.genres.isNullOrEmpty()) {
                                                Text(
                                                    text = "• ${currentMedia.genres}",
                                                    color = PotokTheme.colors.textTertiary,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            if (numSeasons != null && numSeasons > 0) {
                                                Text(
                                                    text = "• Сезонов: $numSeasons",
                                                    color = PotokTheme.colors.textTertiary,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }

                                        // Overview Description
                                        currentMedia.overview?.let { ov ->
                                            Text(
                                                text = if (ov.length > 350) ov.take(350) + "..." else ov,
                                                fontSize = 14.sp,
                                                color = PotokTheme.colors.textSecondary,
                                                maxLines = 5,
                                                lineHeight = 20.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Section 2: Seasons & Episodes (for TV shows)
                if (mediaType == "tv" && numSeasons != null && numSeasons > 0) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "Выбор серий",
                                color = PotokTheme.colors.textPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 48.dp)
                            )

                            // Season selector Row
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(horizontal = 48.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(numSeasons) { index ->
                                    val seasonNum = index + 1
                                    val isSelected = selectedSeason == seasonNum
                                    
                                    Button(
                                        onClick = { selectedSeason = seasonNum },
                                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                                        colors = ButtonDefaults.colors(
                                            containerColor = if (isSelected) PotokTheme.colors.accent.copy(alpha = 0.25f) else PotokTheme.colors.bgSurfaceHigh,
                                            contentColor = if (isSelected) PotokTheme.colors.textPrimary else PotokTheme.colors.textSecondary,
                                            focusedContainerColor = PotokTheme.colors.accent,
                                            focusedContentColor = PotokTheme.colors.textAccent
                                        ),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Text("Сезон $seasonNum", fontSize = 14.sp)
                                    }
                                }
                            }

                            // Episodes carousel
                            Crossfade(
                                targetState = isEpisodesLoading,
                                animationSpec = tween(durationMillis = 85),
                                label = "EpisodesLoadingCrossfade"
                            ) { loading ->
                                if (loading) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PremiumLoader(color = PotokTheme.colors.accent)
                                    }
                                } else {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        contentPadding = PaddingValues(horizontal = 48.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(episodes, key = { it.id }) { episode ->
                                            EpisodeCard(
                                                episode = episode,
                                                isSelected = selectedEpisode?.id == episode.id,
                                                onClick = { selectedEpisode = episode }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Section 3: Cast
                val castList = currentMedia.cast
                if (!castList.isNullOrEmpty()) {
                    item {
                        CastSection(castList = castList)
                    }
                }

                // Section 4: Details Bottom plugin contributions slot
                item {
                    ExtensionSlotHost(
                        slotName = "details-bottom",
                        pluginManager = pluginManager,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 24.dp),
                        props = buildJsonObject {
                            put("mediaId", mediaId)
                            put("tmdbId", mediaId)
                            put("mediaType", mediaType)
                            put("title", currentMedia.title)
                            val ot = currentMedia.originalTitle
                            if (ot != null) put("originalTitle", ot)
                            val kpid = currentMedia.kpId
                            if (kpid != null) put("kpId", kpid)
                            val imdbid = currentMedia.imdbId
                            if (imdbid != null) put("imdbId", imdbid)
                            put("media", mediaJson)
                        }
                    )
                }
            }
        }
    }
}
    }
}

@Composable
fun LucideIcon(
    iconName: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    val context = LocalContext.current
    val svgImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                add(SvgDecoder.Factory())
            }
            .build()
    }

    val iconUrl = remember(iconName) {
        "https://unpkg.com/lucide-static@latest/icons/${iconName.lowercase()}.svg"
    }

    AsyncImage(
        model = iconUrl,
        contentDescription = contentDescription,
        imageLoader = svgImageLoader,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier
    )
}

@Composable
fun EpisodeCard(
    episode: TvEpisode,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 280.dp
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> PotokTheme.colors.accent
            isFocused -> PotokTheme.colors.accent
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 200)
    )

    Column(
        modifier = modifier
            .width(cardWidth)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
    ) {
        val context = LocalContext.current
        val fallbackStill = "https://images.unsplash.com/photo-1598899134739-24c46f58b8c0?auto=format&fit=crop&w=280&h=157"
        val stillRequest = remember(episode.id, episode.stillPath) {
            ImageRequest.Builder(context)
                .data(episode.stillPath ?: episode.still_path ?: fallbackStill)
                .crossfade(true)
                .build()
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(cardWidth * 0.56f)
                .border(2.dp, borderColor, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(PotokTheme.colors.bgSurface)
        ) {
            AsyncImage(
                model = stillRequest,
                contentDescription = episode.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${episode.episodeNumber}. ${episode.name}",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = PotokTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            episode.airDate?.let {
                val formatted = formatDate(it)
                Text(
                    text = formatted,
                    fontSize = 12.sp,
                    color = PotokTheme.colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun CastSection(
    castList: List<CastMember>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Актерский состав",
            color = PotokTheme.colors.textPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 48.dp)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(horizontal = 48.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(castList.take(10), key = { it.name ?: it.hashCode() }) { member ->
                CastMemberCard(member = member)
            }
        }
    }
}

@Composable
fun CastMemberCard(
    member: CastMember,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.accent else Color.Transparent,
        animationSpec = tween(durationMillis = 200)
    )

    Column(
        modifier = modifier
            .width(110.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val context = LocalContext.current
        val fallbackProfile = "https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?auto=format&fit=crop&w=64&h=64"
        val profileRequest = remember(member.profileSrc, member.profileSrcCapitalized) {
            ImageRequest.Builder(context)
                .data(member.profileSrc ?: member.profileSrcCapitalized ?: fallbackProfile)
                .crossfade(true)
                .build()
        }

        Box(
            modifier = Modifier
                .size(64.dp)
                .border(2.dp, borderColor, RoundedCornerShape(32.dp))
                .clip(RoundedCornerShape(32.dp))
                .background(PotokTheme.colors.bgSurfaceHigh),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = profileRequest,
                contentDescription = member.name ?: member.nameCapitalized,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = member.name ?: member.nameCapitalized ?: "",
            fontSize = 12.sp,
            color = PotokTheme.colors.textPrimary,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = member.character ?: member.characterCapitalized ?: member.role ?: "",
            fontSize = 10.sp,
            color = PotokTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

fun formatDate(dateStr: String?): String {
    if (dateStr.isNullOrEmpty()) return ""
    return try {
        val parts = dateStr.split("-")
        if (parts.size == 3 && parts[0].length == 4) {
            "${parts[2]}.${parts[1]}.${parts[0]}"
        } else {
            dateStr
        }
    } catch (e: Exception) {
        dateStr
    }
}
