package potok.media.andoid.tv

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import potok.media.andoid.network.MediaCard
import potok.media.andoid.network.SearchState
import potok.media.andoid.tv.theme.PotokTheme

@Composable
fun TvSearchTab(
    searchQuery: String,
    searchResultsState: SearchState,
    onSearchQueryChange: (String) -> Unit,
    onMediaClick: (MediaCard) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        TvOutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = "Введите название фильма...",
            imeAction = ImeAction.Search,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .height(56.dp)
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            TvSearchContent(
                searchResultsState = searchResultsState,
                onMediaClick = onMediaClick
            )
        }
    }
}

@Composable
fun TvSearchContent(
    searchResultsState: SearchState,
    onMediaClick: (MediaCard) -> Unit
) {
    when (val searchState = searchResultsState) {
        is SearchState.Idle -> {
            Text("Начните вводить название для поиска", color = PotokTheme.colors.textSecondary, fontSize = 18.sp)
        }
        is SearchState.Loading -> {
            PremiumLoader(color = PotokTheme.colors.accent)
        }
        is SearchState.Error -> {
            Text("Ошибка поиска: ${searchState.message}", color = PotokTheme.colors.error, fontSize = 18.sp)
        }
        is SearchState.Success -> {
            if (searchState.results.isEmpty()) {
                Text("Ничего не найдено", color = PotokTheme.colors.textSecondary, fontSize = 18.sp)
            } else {
                TvSearchResultsGrid(
                    results = searchState.results,
                    onMediaClick = onMediaClick
                )
            }
        }
    }
}

@Composable
fun TvSearchResultsGrid(
    results: List<MediaCard>,
    onMediaClick: (MediaCard) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(5),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
    ) {
        items(
            items = results,
            key = { it.id },
            contentType = { "movie" }
        ) { item ->
            val onClick = remember(item) { { onMediaClick(item) } }
            MovieCard(
                item = item,
                focusRequester = null,
                onClick = onClick,
                onFocused = {}
            )
        }
    }
}
