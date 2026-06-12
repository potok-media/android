package potok.media.andoid.tv

import android.view.KeyEvent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import potok.media.andoid.network.ApiClient
import potok.media.andoid.network.MediaCard
import potok.media.andoid.tv.theme.PotokTheme
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CalendarScreen(
    apiClient: ApiClient,
    onMediaClick: (MediaCard) -> Unit,
    onBack: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<MediaCard>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isError by remember { mutableStateOf(false) }
    var activeFilter by remember { mutableStateOf("all") }

    val listState = rememberLazyListState()
    val firstTabFocusRequester = remember { FocusRequester() }

    // Load data
    fun loadCalendar() {
        isLoading = true
        isError = false
        coroutineScope.launch {
            try {
                val data = apiClient.fetchLibraryCategory("schedule")
                // Sort chronologically by airTime
                items = data.sortedWith { a, b ->
                    val timeA = a.airDateTime ?: ""
                    val timeB = b.airDateTime ?: ""
                    timeA.compareTo(timeB)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                isError = true
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadCalendar()
        try {
            firstTabFocusRequester.requestFocus()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Helper functions for date operations
    val today = remember { LocalDate.now() }
    val tomorrow = remember { today.plusDays(1) }
    val endOfWeek = remember { today.plusDays(7) }

    fun parseAirDate(airDateTimeStr: String?): LocalDate? {
        if (airDateTimeStr.isNullOrEmpty()) return null
        return try {
            ZonedDateTime.parse(airDateTimeStr).toLocalDate()
        } catch (e: Exception) {
            null
        }
    }

    // Filtering logic
    val filteredItems = remember(items, activeFilter) {
        items.filter { item ->
            val airDate = parseAirDate(item.airDateTime)
            when (activeFilter) {
                "today" -> airDate == today
                "tomorrow" -> airDate == tomorrow
                "this-week" -> airDate != null && !airDate.isBefore(today) && !airDate.isAfter(endOfWeek)
                else -> true // "all"
            }
        }
    }

    // Grouping logic
    val groupedGroups = remember(filteredItems) {
        val groups = mutableMapOf<String, MutableList<MediaCard>>()
        filteredItems.forEach { item ->
            val airDate = parseAirDate(item.airDateTime)
            val groupTitle = when {
                airDate == null -> "Даты уточняются"
                airDate == today -> "Сегодня"
                airDate == tomorrow -> "Завтра"
                else -> {
                    val formatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("ru"))
                    val formatted = airDate.format(formatter)
                    formatted.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.forLanguageTag("ru")) else it.toString() }
                }
            }
            if (!groups.containsKey(groupTitle)) {
                groups[groupTitle] = mutableListOf()
            }
            groups[groupTitle]?.add(item)
        }
        groups.entries.map { it.key to it.value }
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
            .padding(horizontal = 48.dp, vertical = 32.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header: Title and description (Back button is removed, matching the Web client, rely on D-pad Back)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Календарь релизов",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = PotokTheme.colors.textPrimary
                    )
                    if (isLoading) {
                        PremiumLoader(color = PotokTheme.colors.accent, size = 20.dp)
                    }
                }
                Text(
                    text = "Расписание выхода новых серий ваших сериалов из Trakt.tv.",
                    fontSize = 15.sp,
                    color = PotokTheme.colors.textSecondary
                )
            }

            // Web-style Tabs/Filters
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val filters = listOf(
                        "all" to "Все релизы",
                        "today" to "Сегодня",
                        "tomorrow" to "Завтра",
                        "this-week" to "На этой неделе"
                    )
                    filters.forEachIndexed { index, (key, label) ->
                        val isSelected = activeFilter == key
                        var isFocused by remember { mutableStateOf(false) }

                        val focusRequesterModifier = if (index == 0) {
                            Modifier.focusRequester(firstTabFocusRequester)
                        } else {
                            Modifier
                        }

                        Box(
                            modifier = Modifier
                                .then(focusRequesterModifier)
                                .onFocusChanged { isFocused = it.isFocused }
                                .clickable { activeFilter = key }
                                .padding(bottom = 8.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = when {
                                        isSelected -> PotokTheme.colors.textPrimary
                                        isFocused -> PotokTheme.colors.accent
                                        else -> PotokTheme.colors.textSecondary
                                    },
                                    fontSize = 16.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .height(2.dp)
                                        .fillMaxWidth()
                                        .background(if (isSelected) PotokTheme.colors.accent else Color.Transparent)
                                )
                            }
                        }
                    }
                }
                // Separator line
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(PotokTheme.colors.textPrimary.copy(alpha = 0.08f))
                )
            }

            // Content List
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val stateKey = when {
                    items.isEmpty() && isLoading -> "initial_loading"
                    items.isEmpty() && isError -> "error"
                    filteredItems.isEmpty() -> "empty"
                    else -> "content"
                }

                Crossfade(
                    targetState = stateKey,
                    animationSpec = tween(durationMillis = 85),
                    label = "CalendarCrossfade"
                ) { state ->
                    when (state) {
                        "initial_loading" -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                PremiumLoader(color = PotokTheme.colors.accent)
                            }
                        }
                        "error" -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Ошибка загрузки расписания", color = PotokTheme.colors.error, fontSize = 16.sp)
                                Button(
                                    onClick = { loadCalendar() },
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
                        "empty" -> {
                            Text("Нет новых релизов в выбранном периоде", color = PotokTheme.colors.textSecondary, fontSize = 16.sp)
                        }
                        "content" -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                groupedGroups.forEach { (title, groupItems) ->
                                    item {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .height(24.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(PotokTheme.colors.accent)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = title,
                                                color = PotokTheme.colors.textPrimary,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    items(groupItems, key = { it.id }) { item ->
                                        CalendarRow(
                                            item = item,
                                            onClick = { onMediaClick(item) }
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

@Composable
fun CalendarRow(
    item: MediaCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1.0f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
    )
    val backgroundColor = if (isFocused) PotokTheme.colors.bgSurfaceHigh else PotokTheme.colors.bgSurface

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(backgroundColor)
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = if (isFocused) PotokTheme.colors.accent else PotokTheme.colors.textPrimary.copy(alpha = 0.08f),
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onClick() }
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Poster Image
        Box(
            modifier = Modifier
                .width(66.dp)
                .height(99.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(PotokTheme.colors.bgSurfaceHigh)
        ) {
            AsyncImage(
                model = item.posterSrc ?: "https://images.unsplash.com/photo-1598899134739-24c46f58b8c0?auto=format&fit=crop&w=160&h=240",
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Details
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = item.title,
                    color = PotokTheme.colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val rating = item.kpRating ?: item.imdbRating ?: item.tmdbRating
                if (rating != null && rating > 0.0) {
                    CalendarRatingBadge(rating = rating)
                }
            }

            // Episode Title Info
            val episodeText = remember(item) {
                val nextEp = if (item.nextEpisodeSeason != null && item.nextEpisodeNumber != null) {
                    "Сезон ${item.nextEpisodeSeason}, Серия ${item.nextEpisodeNumber}"
                } else "Новая серия"
                
                val titlePart = if (!item.subtitle.isNullOrEmpty()) " — «${item.subtitle}»" else ""
                "$nextEp$titlePart"
            }

            Text(
                text = episodeText,
                color = PotokTheme.colors.accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Overview
            val overviewText = item.overview ?: ""
            if (overviewText.isNotEmpty()) {
                Text(
                    text = overviewText,
                    color = PotokTheme.colors.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
            }
        }

        // Time tag (Web Style Capsule Badge with LucideIcon Clock)
        val timeStr = remember(item.airDateTime) {
            if (item.airDateTime.isNullOrEmpty()) return@remember "Скоро"
            try {
                val zdt = ZonedDateTime.parse(item.airDateTime)
                val formatter = DateTimeFormatter.ofPattern("HH:mm")
                zdt.format(formatter)
            } catch (e: Exception) {
                "Скоро"
            }
        }
        Row(
            modifier = Modifier
                .background(PotokTheme.colors.bgSurfaceHigh.copy(alpha = 0.5f), RoundedCornerShape(50.dp))
                .border(1.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.12f), RoundedCornerShape(50.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LucideIcon(
                iconName = "clock",
                contentDescription = null,
                tint = PotokTheme.colors.textSecondary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = timeStr,
                color = PotokTheme.colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun CalendarRatingBadge(
    rating: Double,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(Color(0xFFE5A93C).copy(alpha = 0.15f), RoundedCornerShape(4.dp))
            .border(0.5.dp, Color(0xFFE5A93C).copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "★",
            color = Color(0xFFE5A93C),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = String.format(java.util.Locale.US, "%.1f", rating),
            color = Color(0xFFE5A93C),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
