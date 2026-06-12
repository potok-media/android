package potok.media.andoid.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import potok.media.andoid.network.HomeRow
import potok.media.andoid.network.MediaCard
import potok.media.andoid.tv.theme.PotokTheme

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun TvHomeTab(
    homeRows: List<HomeRow>,
    heroMovies: List<MediaCard>,
    hasRequestedInitialFocus: Boolean,
    onFocusRequested: () -> Unit,
    onMediaClick: (MediaCard) -> Unit,
    onMoreClick: (categoryId: String, categoryTitle: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(32.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            TvHomeHeroSection(
                heroMovies = heroMovies,
                hasRequestedInitialFocus = hasRequestedInitialFocus,
                onFocusRequested = onFocusRequested,
                onScrollToTop = {
                    coroutineScope.launch {
                        listState.smoothScrollToTop()
                    }
                },
                onMediaClick = onMediaClick
            )
        }

        items(
            items = homeRows,
            key = { row -> row.id },
            contentType = { "row" }
        ) { row ->
            TvHomeRowSection(
                row = row,
                onMediaClick = onMediaClick,
                onMoreClick = onMoreClick
            )
        }
    }
}

@Composable
fun TvHomeHeroSection(
    heroMovies: List<MediaCard>,
    hasRequestedInitialFocus: Boolean,
    onFocusRequested: () -> Unit,
    onScrollToTop: () -> Unit,
    onMediaClick: (MediaCard) -> Unit
) {
    if (heroMovies.isNotEmpty()) {
        Box(
            modifier = Modifier
                .preventBringIntoView()
                .onFocusChanged { state ->
                    if (state.hasFocus) {
                        onScrollToTop()
                    }
                }
        ) {
            HeroBanner(
                movies = heroMovies,
                shouldRequestFocus = !hasRequestedInitialFocus,
                onFocusRequested = onFocusRequested,
                onMediaClick = onMediaClick
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun TvHomeRowSection(
    row: HomeRow,
    onMediaClick: (MediaCard) -> Unit,
    onMoreClick: (categoryId: String, categoryTitle: String) -> Unit
) {
    val rowFirstItemFocusRequester = remember { FocusRequester() }
    val items = row.items

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = row.title,
            fontSize = 20.sp,
            color = PotokTheme.colors.textPrimary,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        val rowState = rememberLazyListState()

        CompositionLocalProvider(LocalBringIntoViewSpec provides CenterFocusedItemSpec) {
            LazyRow(
                state = rowState,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusProperties {
                        enter = { focusDirection ->
                            if (focusDirection == FocusDirection.Up || focusDirection == FocusDirection.Down) {
                                rowFirstItemFocusRequester
                            } else {
                                FocusRequester.Default
                            }
                        }
                    }
                    .focusGroup(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
            ) {
                itemsIndexed(
                    items = items,
                    key = { _, item -> item.id },
                    contentType = { _, _ -> "movie" }
                ) { index, item ->
                    val onClick = remember(item) { { onMediaClick(item) } }
                    MovieCard(
                        item = item,
                        focusRequester = if (index == 0) rowFirstItemFocusRequester else null,
                        onClick = onClick,
                        onFocused = {}
                    )
                }
                if (items.isNotEmpty()) {
                    item {
                        MoreCard(
                            onClick = { onMoreClick(row.id, row.title) }
                        )
                    }
                }
            }
        }
    }
}
