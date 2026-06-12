package potok.media.andoid.tv

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import potok.media.andoid.network.MediaCard
import potok.media.andoid.tv.theme.PotokTheme

@Composable
fun HeroBanner(
    movies: List<MediaCard>,
    shouldRequestFocus: Boolean,
    onFocusRequested: () -> Unit,
    onMediaClick: (MediaCard) -> Unit
) {
    val displayMovies = remember(movies) { movies.take(10) }
    if (displayMovies.isEmpty()) return

    var activeIndex by remember { mutableStateOf(0) }
    val detailsFocusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(displayMovies) {
        activeIndex = 0
        if (displayMovies.size > 1) {
            while (true) {
                delay(15000L)
                activeIndex = (activeIndex + 1) % displayMovies.size
            }
        }
    }

    LaunchedEffect(shouldRequestFocus) {
        if (shouldRequestFocus) {
            detailsFocusRequester.requestFocus()
            onFocusRequested()
        }
    }

    LaunchedEffect(activeIndex) {
        if (isFocused) {
            try {
                detailsFocusRequester.requestFocus()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val movie = displayMovies.getOrNull(activeIndex) ?: displayMovies.first()

    val targetAdaptiveColor = remember(movie.title) { getAdaptiveColor(movie.title) }
    val adaptiveColor by animateColorAsState(
        targetValue = targetAdaptiveColor,
        animationSpec = tween(durationMillis = 800, easing = LinearEasing)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(450.dp)
            .background(PotokTheme.colors.bgWindow)
            .onFocusChanged { isFocused = it.hasFocus }
    ) {
        Crossfade(
            targetState = movie,
            animationSpec = tween(durationMillis = 600),
            label = "HeroMovieCrossfade"
        ) { currentMovie ->
            Box(modifier = Modifier.fillMaxSize()) {
                val context = LocalContext.current
                val backdropRequest = remember(currentMovie.id, currentMovie.backdropSrc, currentMovie.posterSrc) {
                    ImageRequest.Builder(context)
                        .data(currentMovie.backdropSrc ?: currentMovie.posterSrc ?: "https://images.unsplash.com/photo-1598899134739-24c46f58b8c0?auto=format&fit=crop&w=800&q=80")
                        .crossfade(false)
                        .allowHardware(true)
                        .build()
                }
                AsyncImage(
                    model = backdropRequest,
                    contentDescription = currentMovie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Adaptive Gradient Color Wash (Item 4)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    adaptiveColor.copy(alpha = 0.28f),
                                    Color.Transparent
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(1000f, 750f)
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    PotokTheme.colors.bgWindow.copy(alpha = 0.95f),
                                    PotokTheme.colors.bgWindow.copy(alpha = 0.6f),
                                    Color.Transparent
                                ),
                                startX = 0f,
                                endX = 1400f
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    PotokTheme.colors.bgWindow.copy(alpha = 0.4f),
                                    PotokTheme.colors.bgWindow
                                ),
                                startY = 0f,
                                endY = 1300f
                            )
                        )
                )

                HeroInfoBlock(
                    movie = currentMovie,
                    detailsFocusRequester = detailsFocusRequester,
                    onMediaClick = onMediaClick
                )
            }
        }

        if (displayMovies.size > 1) {
            HeroIndicatorDots(
                size = displayMovies.size,
                activeIndex = activeIndex,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            )
        }
    }
}

@Composable
fun HeroIndicatorDots(
    size: Int,
    activeIndex: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(size) { idx ->
            val isActive = idx == activeIndex
            val width by animateDpAsState(
                targetValue = if (isActive) 24.dp else 8.dp,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
            )
            val alpha by animateFloatAsState(
                targetValue = if (isActive) 1.0f else 0.35f,
                animationSpec = tween(durationMillis = 200, easing = LinearEasing)
            )
            val dotColor = if (isActive) PotokTheme.colors.accent else PotokTheme.colors.textPrimary.copy(alpha = alpha)
            Box(
                modifier = Modifier
                    .width(width)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(dotColor)
            )
        }
    }
}

private fun getAdaptiveColor(title: String): Color {
    val hash = title.hashCode()
    val colors = listOf(
        Color(0xFF003087), // Deep Royal Blue
        Color(0xFF2E0854), // Deep Purple
        Color(0xFF004D40), // Dark Teal
        Color(0xFF0F3E10), // Pine Green
        Color(0xFF8B2500), // Warm Rust Orange
        Color(0xFF5C0632), // Dark Wine/Muted Magenta
        Color(0xFF3E2723), // Dark Chocolate/Brown
        Color(0xFF263238)  // Blue Grey
    )
    val index = java.lang.Math.abs(hash) % colors.size
    return colors[index]
}
