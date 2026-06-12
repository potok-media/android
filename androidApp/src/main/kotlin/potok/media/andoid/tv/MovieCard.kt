package potok.media.andoid.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import potok.media.andoid.network.MediaCard
import potok.media.andoid.tv.theme.PotokTheme

@Composable
fun MovieCard(
    item: MediaCard,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 150.dp,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
    onFocused: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1.0f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
    )
    val borderColorState = animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.accent else PotokTheme.colors.textPrimary.copy(alpha = 0.08f),
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 1.5.dp else 1.0.dp,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
    )

    Column(
        modifier = modifier
            .width(cardWidth)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) {
                    onFocused()
                }
            }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MovieCardPoster(
            item = item,
            isFocused = isFocused,
            borderColorState = borderColorState,
            borderWidth = borderWidth,
            cardWidth = cardWidth
        )
        Spacer(modifier = Modifier.height(8.dp))
        MovieCardInfo(item = item)
    }
}

@Composable
fun MovieCardPoster(
    item: MediaCard,
    isFocused: Boolean,
    borderColorState: State<Color>,
    borderWidth: Dp,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 150.dp
) {
    val cardHeight = cardWidth * 1.5f
    Box(
        modifier = modifier
            .width(cardWidth)
            .height(cardHeight)
            .rememberMovieCardDecorator(
                isFocused = isFocused,
                borderColorState = borderColorState,
                borderRadius = 8.dp,
                borderWidth = borderWidth
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(PotokTheme.colors.bgSurface)
        ) {
            val context = LocalContext.current
            val posterRequest = remember(item.id, item.posterSrc) {
                ImageRequest.Builder(context)
                    .data(item.posterSrc ?: "https://images.unsplash.com/photo-1598899134739-24c46f58b8c0?auto=format&fit=crop&w=160&h=240")
                    .crossfade(false)
                    .allowHardware(true)
                    .build()
            }
            AsyncImage(
                model = posterRequest,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            val rating = item.kpRating ?: item.imdbRating ?: item.tmdbRating
            val episodeInfo = remember(item) {
                if (item.nextEpisodeSeason != null && item.nextEpisodeNumber != null) {
                    val s = item.nextEpisodeSeason.toString().padStart(2, '0')
                    val e = item.nextEpisodeNumber.toString().padStart(2, '0')
                    "S${s}E${e}"
                } else {
                    item.progress?.let { prog ->
                        if (prog.nextSeason != null && prog.nextEpisode != null) {
                            val s = prog.nextSeason.toString().padStart(2, '0')
                            val e = prog.nextEpisode.toString().padStart(2, '0')
                            "S${s}E${e}"
                        } else if (prog.lastSeason != null && prog.lastEpisode != null) {
                            val s = prog.lastSeason.toString().padStart(2, '0')
                            val e = prog.lastEpisode.toString().padStart(2, '0')
                            "S${s}E${e}"
                        } else null
                    }
                }
            }
            val progressPct = item.progress?.effectivePercentage ?: 0.0

            if ((rating != null && rating > 0.0) || episodeInfo != null || progressPct > 0.0) {
                // Gradient overlay at the bottom for better readability
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.35f)
                        .align(Alignment.BottomCenter)
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (episodeInfo != null || (rating != null && rating > 0.0)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (episodeInfo != null) {
                                MovieEpisodeBadge(episodeInfo = episodeInfo)
                            } else {
                                Spacer(modifier = Modifier.size(1.dp))
                            }

                            if (rating != null && rating > 0.0) {
                                MovieRatingBadge(rating = rating)
                            }
                        }
                    }

                    if (progressPct > 0.0) {
                        // Progress bar container (track)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(Color.White.copy(alpha = 0.25f))
                        ) {
                            // Progress filled bar
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth((progressPct / 100.0).toFloat())
                                    .background(PotokTheme.colors.accent)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MovieEpisodeBadge(
    episodeInfo: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(PotokTheme.colors.bgWindow.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
            .border(0.5.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = episodeInfo,
            color = PotokTheme.colors.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun MovieRatingBadge(
    rating: Double,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(PotokTheme.colors.bgWindow.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
            .border(0.5.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "★",
            color = PotokTheme.colors.warning,
            fontSize = 11.sp,
            modifier = Modifier.padding(end = 4.dp)
        )
        Text(
            text = String.format(java.util.Locale.US, "%.1f", rating),
            color = PotokTheme.colors.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun MovieCardInfo(
    item: MediaCard,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = item.title,
            color = PotokTheme.colors.textPrimary,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        val subtitleText = item.subtitle ?: item.airDateTime?.take(4) ?: ""
        if (subtitleText.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitleText,
                color = PotokTheme.colors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun Modifier.rememberMovieCardDecorator(
    isFocused: Boolean,
    borderColorState: State<Color>,
    borderRadius: Dp = 8.dp,
    borderWidth: Dp = 1.dp
): Modifier {
    return this.drawWithContent {
        val borderRadiusPx = borderRadius.toPx()
        drawContent()

        val currentBorderColor = borderColorState.value
        val borderWidthPx = borderWidth.toPx()

        drawRoundRect(
            color = currentBorderColor,
            topLeft = Offset(borderWidthPx / 2f, borderWidthPx / 2f),
            size = Size(size.width - borderWidthPx, size.height - borderWidthPx),
            cornerRadius = CornerRadius(borderRadiusPx),
            style = Stroke(width = borderWidthPx)
        )
    }
}
