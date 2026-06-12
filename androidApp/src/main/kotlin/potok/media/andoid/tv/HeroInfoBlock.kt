package potok.media.andoid.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import potok.media.andoid.network.MediaCard
import potok.media.andoid.tv.theme.PotokTheme

@Composable
fun HeroInfoBlock(
    movie: MediaCard,
    detailsFocusRequester: FocusRequester,
    onMediaClick: (MediaCard) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(550.dp)
            .padding(start = 32.dp, end = 32.dp, bottom = 48.dp, top = 24.dp),
        verticalArrangement = Arrangement.Bottom
    ) {
        HeroMovieHeader(movie = movie)
        Spacer(modifier = Modifier.height(10.dp))
        HeroMovieMetadata(movie = movie)
        Spacer(modifier = Modifier.height(10.dp))
        HeroMovieOverview(movie = movie)
        Spacer(modifier = Modifier.height(16.dp))
        HeroMovieActions(
            movie = movie,
            detailsFocusRequester = detailsFocusRequester,
            onMediaClick = onMediaClick
        )
    }
}

@Composable
fun HeroMovieHeader(
    movie: MediaCard,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        if (!movie.logoSrc.isNullOrEmpty()) {
            AsyncImage(
                model = movie.logoSrc,
                contentDescription = movie.title,
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart,
                modifier = Modifier
                    .height(75.dp)
                    .fillMaxWidth(0.85f)
            )
        } else {
            Text(
                text = movie.title,
                fontSize = 32.sp,
                color = PotokTheme.colors.textPrimary,
                fontWeight = FontWeight.Bold,
                lineHeight = 38.sp
            )
        }
    }
}

@Composable
fun HeroMovieMetadata(
    movie: MediaCard,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.padding(vertical = 4.dp)
    ) {
        if (!movie.studioLogoSrc.isNullOrEmpty()) {
            val context = LocalContext.current
            val studioLogoRequest = remember(movie.id, movie.studioLogoSrc) {
                ImageRequest.Builder(context)
                    .data(movie.studioLogoSrc)
                    .crossfade(false)
                    .allowHardware(true)
                    .build()
            }
            Box(
                modifier = Modifier.size(width = 60.dp, height = 16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                AsyncImage(
                    model = studioLogoRequest,
                    contentDescription = "Studio",
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(PotokTheme.colors.textPrimary),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        movie.subtitle?.let {
            Text(text = it, color = PotokTheme.colors.textSecondary, fontSize = 13.sp)
        }

        movie.kpRating?.let {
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

        movie.imdbRating?.let {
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

        if (!movie.genres.isNullOrEmpty()) {
            Text(
                text = "• ${movie.genres}",
                color = PotokTheme.colors.textTertiary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HeroMovieOverview(
    movie: MediaCard,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        movie.overview?.let { ov ->
            Text(
                text = if (ov.length > 180) ov.take(180) + "..." else ov,
                fontSize = 14.sp,
                color = PotokTheme.colors.textSecondary,
                maxLines = 3,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
fun HeroMovieActions(
    movie: MediaCard,
    detailsFocusRequester: FocusRequester,
    onMediaClick: (MediaCard) -> Unit,
    modifier: Modifier = Modifier
) {
    var isPlayFocused by remember { mutableStateOf(false) }
    val playScale by animateFloatAsState(
        targetValue = if (isPlayFocused) 1.06f else 1.0f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
    )

    var isAddFocused by remember { mutableStateOf(false) }
    val addScale by animateFloatAsState(
        targetValue = if (isAddFocused) 1.06f else 1.0f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = { onMediaClick(movie) },
            colors = ButtonDefaults.colors(
                containerColor = PotokTheme.colors.bgSurfaceHigh,
                contentColor = PotokTheme.colors.textPrimary,
                focusedContainerColor = PotokTheme.colors.accent,
                focusedContentColor = PotokTheme.colors.textAccent
            ),
            modifier = Modifier
                .focusRequester(detailsFocusRequester)
                .height(40.dp)
                .onFocusChanged { isPlayFocused = it.isFocused }
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                }
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Подробнее", fontSize = 14.sp)
        }

        var isAdded by remember(movie.id) { mutableStateOf(false) }
        Button(
            onClick = { isAdded = !isAdded },
            colors = ButtonDefaults.colors(
                containerColor = PotokTheme.colors.bgSurfaceHigh,
                contentColor = PotokTheme.colors.textPrimary,
                focusedContainerColor = PotokTheme.colors.accent,
                focusedContentColor = PotokTheme.colors.textAccent
            ),
            modifier = Modifier
                .height(40.dp)
                .onFocusChanged { isAddFocused = it.isFocused }
                .graphicsLayer {
                    scaleX = addScale
                    scaleY = addScale
                }
        ) {
            Icon(
                imageVector = if (isAdded) Icons.Default.Check else Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isAdded) "В списке" else "Буду смотреть", fontSize = 14.sp)
        }
    }
}
