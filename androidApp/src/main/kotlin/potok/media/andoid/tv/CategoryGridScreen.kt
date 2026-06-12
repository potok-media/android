package potok.media.andoid.tv

import android.view.KeyEvent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import potok.media.andoid.network.ApiClient
import potok.media.andoid.network.MediaCard

import potok.media.andoid.tv.theme.PotokTheme

@Composable
fun CategoryGridScreen(
    categoryId: String,
    categoryTitle: String,
    apiClient: ApiClient,
    onMediaClick: (MediaCard) -> Unit,
    onBack: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val items = remember { mutableStateListOf<MediaCard>() }
    var page by remember { mutableStateOf(1) }
    var isLoading by remember { mutableStateOf(false) }
    var isError by remember { mutableStateOf(false) }
    var isEndReached by remember { mutableStateOf(false) }

    val gridState = rememberLazyGridState()
    val backButtonFocusRequester = remember { FocusRequester() }

    // Load page logic
    fun loadPage(targetPage: Int) {
        if (isLoading || isEndReached) return
        isLoading = true
        isError = false
        coroutineScope.launch {
            try {
                val isLibraryCategory = categoryId == "watchlist" ||
                        categoryId == "favorites" ||
                        categoryId == "history" ||
                        categoryId == "continue" ||
                        categoryId == "schedule"

                val newItems = if (isLibraryCategory) {
                    if (targetPage == 1) {
                        apiClient.fetchLibraryCategory(categoryId)
                    } else {
                        emptyList()
                    }
                } else {
                    apiClient.getMediaRow(categoryId, targetPage)
                }

                if (newItems.isEmpty()) {
                    isEndReached = true
                } else {
                    val filtered = if (isLibraryCategory) {
                        newItems
                    } else {
                        val existingIds = items.map { it.id }.toSet()
                        newItems.filter { it.id !in existingIds }
                    }
                    items.addAll(filtered)
                    page = targetPage + 1
                    if (isLibraryCategory || newItems.size < 15) {
                        isEndReached = true
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                isError = true
            } finally {
                isLoading = false
            }
        }
    }

    // Initial load
    LaunchedEffect(categoryId) {
        items.clear()
        page = 1
        isEndReached = false
        loadPage(1)
        // Request focus on the back button on entry
        try {
            backButtonFocusRequester.requestFocus()
        } catch (e: Exception) {
            // Safe fallback if requester is not attached yet
        }
    }

    // Optimize page loading: load next page when 10 items (approx 2 rows) away from bottom
    val shouldLoadMore = remember {
        derivedStateOf {
            val lastVisibleItemIndex = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItemsCount = gridState.layoutInfo.totalItemsCount
            totalItemsCount > 0 && lastVisibleItemIndex >= totalItemsCount - 10
        }
    }

    LaunchedEffect(shouldLoadMore.value) {
        if (shouldLoadMore.value && !isLoading && !isEndReached && !isError) {
            loadPage(page)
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
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Row: Back Button + Title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onBack,
                    modifier = Modifier
                        .focusRequester(backButtonFocusRequester),
                    colors = ButtonDefaults.colors(
                        containerColor = PotokTheme.colors.bgSurfaceHigh,
                        contentColor = PotokTheme.colors.textPrimary,
                        focusedContainerColor = PotokTheme.colors.accent,
                        focusedContentColor = PotokTheme.colors.textAccent
                    )
                ) {
                    Text("← Назад", fontSize = 14.sp)
                }

                Text(
                    text = categoryTitle,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = PotokTheme.colors.textPrimary
                )

                if (isLoading) {
                    PremiumLoader(
                        color = PotokTheme.colors.accent,
                        size = 16.dp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val gridStateKey = when {
                    items.isEmpty() && isLoading -> "initial_loading"
                    items.isEmpty() && isError -> "error"
                    items.isEmpty() -> "empty"
                    else -> "content"
                }

                Crossfade(
                    targetState = gridStateKey,
                    animationSpec = tween(durationMillis = 85),
                    label = "CategoryGridCrossfade"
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
                                Text("Ошибка загрузки данных", color = PotokTheme.colors.error, fontSize = 16.sp)
                                Button(
                                    onClick = { loadPage(1) },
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
                            Text("Нет доступных медиафайлов", color = PotokTheme.colors.textSecondary, fontSize = 16.sp)
                        }
                        "content" -> {
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Fixed(6), // 6 columns is optimized for 1080p layout
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                itemsIndexed(
                                    items = items,
                                    key = { index, item -> "${item.id}_${item.mediaType}_$index" },
                                    contentType = { _, _ -> "movie" }
                                ) { index, item ->
                                    val onClick = remember(item) { { onMediaClick(item) } }
                                    MovieCard(
                                        item = item,
                                        focusRequester = null,
                                        onClick = onClick,
                                        onFocused = {}
                                    )
                                }

                                // Bottom Loading Indicator / Retry row
                                if (isLoading && items.isNotEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            PremiumLoader(color = PotokTheme.colors.accent)
                                        }
                                    }
                                } else if (isError && items.isNotEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Button(
                                                onClick = { loadPage(page) },
                                                colors = ButtonDefaults.colors(
                                                    containerColor = PotokTheme.colors.bgSurfaceHigh,
                                                    contentColor = PotokTheme.colors.textPrimary,
                                                    focusedContainerColor = PotokTheme.colors.accent,
                                                    focusedContentColor = PotokTheme.colors.textAccent
                                                )
                                            ) {
                                                Text("Ошибка загрузки. Нажмите, чтобы повторить")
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
}
