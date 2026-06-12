package potok.media.andoid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import potok.media.andoid.network.ApiClient
import potok.media.andoid.network.HomeState
import potok.media.andoid.network.HomeViewModel
import potok.media.andoid.tv.TvDashboardScreen
import potok.media.andoid.tv.CategoryGridScreen
import potok.media.andoid.tv.MediaDetailScreen
import potok.media.andoid.tv.CalendarScreen
import potok.media.andoid.tv.ExtensionManagerScreen
import potok.media.andoid.tv.MediaStreamsScreen
import potok.media.andoid.tv.PremiumLoader
import potok.media.andoid.tv.LucideIcon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextAlign
import androidx.tv.material3.Button as TvButton
import androidx.tv.material3.ButtonDefaults as TvButtonDefaults
import potok.media.andoid.plugins.PluginManager
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import io.ktor.client.statement.bodyAsText
import io.ktor.client.request.get
import kotlinx.serialization.json.Json
import potok.media.andoid.player.SyncHistoryEntry

data class PendingPlayback(
    val url: String,
    val title: String,
    val mediaId: Int,
    val mediaType: String,
    val season: Int?,
    val episode: Int?,
    val playlistJson: String?,
    val audiosJson: String?
)

private fun resolveInstalledPackage(packages: List<String>, packageManager: android.content.pm.PackageManager): String? {
    for (pkg in packages) {
        try {
            packageManager.getPackageInfo(pkg, 0)
            return pkg
        } catch (e: android.content.pm.PackageManager.NameNotFoundException) {
            // Continue
        }
    }
    return null
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("potok_plugin_prefs", android.content.Context.MODE_PRIVATE)
        val baseUrl = prefs.getString("bff_base_url", "") ?: ""
        val apiClient = ApiClient(baseUrl)
        val homeViewModel = HomeViewModel(apiClient)

        setContent {
            val context = androidx.compose.ui.platform.LocalContext.current
            val prefs = remember { context.getSharedPreferences("potok_plugin_prefs", android.content.Context.MODE_PRIVATE) }

            val authManager = remember { AuthManager(applicationContext) }
            val pluginManager = remember { PluginManager(applicationContext, apiClient) }

            DisposableEffect(pluginManager) {
                onDispose {
                    pluginManager.close()
                }
            }

            var activeThemeId by remember { mutableStateOf(authManager.theme) }
            val currentTheme = remember(activeThemeId) { potok.media.andoid.tv.theme.AppTheme.fromId(activeThemeId) }

            potok.media.andoid.tv.theme.PotokTheme(theme = currentTheme) {
                // Sync credentials to apiClient
                LaunchedEffect(authManager.potokToken, authManager.traktToken, authManager.syncStrategy) {
                    apiClient.potokToken = authManager.potokToken
                    apiClient.traktToken = authManager.traktToken
                    apiClient.syncStrategy = authManager.syncStrategy
                }

                var activeScreen by remember { mutableStateOf<Screen>(Screen.Dashboard) }
                var pendingPlayback by remember { mutableStateOf<PendingPlayback?>(null) }

                BackHandler(enabled = activeScreen != Screen.Dashboard) {
                    val current = activeScreen
                    when (current) {
                        is Screen.Dashboard -> { /* Do nothing, handler is disabled */ }
                        is Screen.CategoryGrid -> activeScreen = Screen.Dashboard
                        is Screen.MediaDetail -> activeScreen = current.fromScreen
                        is Screen.ExtensionManager -> activeScreen = current.fromScreen
                        is Screen.MediaStreams -> activeScreen = current.fromScreen
                        is Screen.CustomExtensionPage -> activeScreen = current.fromScreen
                        is Screen.Player -> activeScreen = current.fromScreen
                    }
                }

                fun launchExternalPlayer(playerId: String, url: String, title: String, mediaId: Int, mediaType: String, season: Int?, episode: Int?) {
                    val mainScope = CoroutineScope(Dispatchers.Main)
                    mainScope.launch {
                        var startMs = 0L
                        try {
                            if (mediaId > 0) {
                                val historyJson = apiClient.client.get("${apiClient.baseUrl}/api/sync/history").bodyAsText()
                                val jsonParser = Json { ignoreUnknownKeys = true }
                                val historyList = jsonParser.decodeFromString<List<SyncHistoryEntry>>(historyJson)
                                val entry = historyList.find {
                                    it.tmdbId == mediaId.toString() &&
                                    it.mediaType == mediaType &&
                                    (mediaType != "tv" || (it.seasonNumber == season && it.episodeNumber == episode))
                                }
                                if (entry != null) {
                                    val progress = entry.progressSeconds
                                    val durationVal = entry.durationSeconds
                                    val pct = if (durationVal > 0) progress.toFloat() / durationVal.toFloat() else 0f
                                    if (pct < 0.90f && progress > 15) {
                                        startMs = progress * 1000L
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }

                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                            setDataAndType(android.net.Uri.parse(url), "video/*")
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }

                        when (playerId) {
                            "vimu" -> {
                                val resolvedPkg = resolveInstalledPackage(
                                    listOf("net.vimu.tv", "net.gtvbox.vimuhd"),
                                    context.packageManager
                                ) ?: "net.vimu.tv"
                                intent.setPackage(resolvedPkg)
                                intent.putExtra("forcename", title)
                                if (startMs > 0) {
                                    intent.putExtra("startfrom", startMs.toInt())
                                }
                                intent.putExtra("forceresume", true)
                            }
                            "ddd" -> {
                                val resolvedPkg = resolveInstalledPackage(
                                    listOf("com.usmanec.dddplayer", "top.rootu.dddplayer"),
                                    context.packageManager
                                ) ?: "com.usmanec.dddplayer"
                                intent.setPackage(resolvedPkg)
                                intent.putExtra("title", title)
                                if (startMs > 0) {
                                    intent.putExtra("position", startMs)
                                }
                                intent.putExtra("return_result", true)
                            }
                            "just" -> {
                                val resolvedPkg = resolveInstalledPackage(
                                    listOf("com.brouken.player"),
                                    context.packageManager
                                ) ?: "com.brouken.player"
                                intent.setPackage(resolvedPkg)
                                intent.putExtra("title", title)
                                if (startMs > 0) {
                                    intent.putExtra("position", startMs)
                                }
                            }
                        }

                        try {
                            android.util.Log.i("PotokPlayer", "Launching external player. playerId=$playerId, package=${intent.getPackage()}, uri=${intent.data}, mimeType=${intent.type}, title=$title, extras=${intent.extras}")
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            android.util.Log.e("PotokPlayer", "Failed to launch external player: playerId=$playerId", e)
                            Toast.makeText(context, "Плеер не установлен. Установите ${
                                when (playerId) {
                                    "ddd" -> "DDD Player"
                                    "vimu" -> "Vimu Media Player"
                                    "just" -> "Just Player"
                                    else -> "выбранный плеер"
                                }
                            } из магазина приложений.", Toast.LENGTH_LONG).show()
                        }
                    }
                }

                // Wire plugin manager callbacks
                LaunchedEffect(pluginManager) {
                    pluginManager.onPlayVideoCallback = { url, title, mediaId, mediaType, season, episode, playlistJson, audiosJson ->
                        val defaultPlayer = prefs.getString("default_player", "") ?: ""
                        if (defaultPlayer.isEmpty()) {
                            pendingPlayback = PendingPlayback(url, title, mediaId, mediaType, season, episode, playlistJson, audiosJson)
                        } else if (defaultPlayer == "native") {
                            activeScreen = Screen.Player(url, title, mediaId, mediaType, season, episode, playlistJson, audiosJson, activeScreen)
                        } else {
                            launchExternalPlayer(defaultPlayer, url, title, mediaId, mediaType, season, episode)
                        }
                    }
                    pluginManager.onNavigateToCallback = { to, stateJson ->
                        android.util.Log.d("PotokNavigation", "onNavigateToCallback: to='$to', stateJson='$stateJson'")
                        when {
                            to == "extension-manager" -> activeScreen = Screen.ExtensionManager(activeScreen)
                            to == "dashboard" -> activeScreen = Screen.Dashboard
                            to == "media-details" -> {
                                try {
                                    val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                                    val payload = json.parseToJsonElement(stateJson ?: "{}").jsonObject
                                    val id = payload["mediaId"]?.jsonPrimitive?.intOrNull ?: 0
                                    val type = payload["mediaType"]?.jsonPrimitive?.content ?: "movie"
                                    if (id > 0) {
                                        activeScreen = Screen.MediaDetail(id, type, activeScreen)
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                            to.startsWith("/media/") && to.contains("/watch/") -> {
                                try {
                                    val parts = to.split("/")
                                    if (parts.size >= 6) {
                                        val mediaType = parts[2]
                                        val mediaId = parts[3].toIntOrNull() ?: 0
                                        val pluginId = parts[5]
                                        if (mediaId > 0) {
                                            activeScreen = Screen.MediaStreams(mediaId, mediaType, pluginId, activeScreen)
                                        }
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                            (to.contains("extension") && to != "extension-manager") || to.startsWith("/extensions/") || to.startsWith("extensions/") -> {
                                try {
                                    val cleaned = to.removePrefix("/")
                                        .removePrefix("extensions/")
                                        .removePrefix("extension/")
                                    val tabParsed = cleaned.split("/").firstOrNull() ?: ""
                                    if (tabParsed.isNotEmpty()) {
                                        android.util.Log.d("PotokNavigation", "Navigating to custom page: $tabParsed")
                                        activeScreen = Screen.CustomExtensionPage(tabParsed, activeScreen)
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                            else -> {
                                android.util.Log.w("PotokNavigation", "Unhandled navigation: to='$to', stateJson='$stateJson'")
                            }
                        }
                    }
                }
                var selectedCategoryId by remember { mutableStateOf("") }
                var selectedCategoryTitle by remember { mutableStateOf("") }
                var currentBffUrl by remember { mutableStateOf(apiClient.baseUrl) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(potok.media.andoid.tv.theme.PotokTheme.colors.bgWindow)
                ) {
                    CompositionLocalProvider(
                        androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides potok.media.andoid.tv.CenterFocusedItemSpec
                    ) {
                        if (currentBffUrl.isBlank()) {
                            SetupBffScreen(
                                onSaved = { url ->
                                    prefs.edit().putString("bff_base_url", url).apply()
                                    apiClient.baseUrl = url
                                    currentBffUrl = url
                                    homeViewModel.loadHome()
                                }
                            )
                        } else {
                            Crossfade(
                                targetState = activeScreen,
                                animationSpec = tween(durationMillis = 85)
                            ) { currentScreen ->
                            when (currentScreen) {
                                is Screen.Dashboard -> {
                                    val homeState by homeViewModel.state.collectAsStateWithLifecycle()
                                    val searchQuery by homeViewModel.searchQuery.collectAsStateWithLifecycle()
                                    val searchResultsState by homeViewModel.searchResults.collectAsStateWithLifecycle()

                                    when (val state = homeState) {
                                        is HomeState.Loading -> {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                PremiumLoader(color = potok.media.andoid.tv.theme.PotokTheme.colors.accent)
                                            }
                                        }
                                        is HomeState.Error -> {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                verticalArrangement = Arrangement.Center,
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = "Ошибка загрузки: ${state.message}",
                                                    color = potok.media.andoid.tv.theme.PotokTheme.colors.error,
                                                    fontSize = 18.sp
                                                )
                                                Spacer(modifier = Modifier.height(16.dp))
                                                Button(
                                                    onClick = { homeViewModel.loadHome() },
                                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                                        containerColor = potok.media.andoid.tv.theme.PotokTheme.colors.accent,
                                                        contentColor = potok.media.andoid.tv.theme.PotokTheme.colors.textAccent
                                                    )
                                                ) {
                                                    Text("Повторить попытку")
                                                }
                                            }
                                        }
                                        is HomeState.Success -> {
                                            val hero = state.response.hero.map { it.card }

                                            TvDashboardScreen(
                                                homeRows = state.response.rows,
                                                heroMovies = hero,
                                                searchQuery = searchQuery,
                                                searchResultsState = searchResultsState,
                                                onSearchQueryChange = { homeViewModel.updateSearchQuery(it) },
                                                onMediaClick = { card ->
                                                    activeScreen = Screen.MediaDetail(card.id, card.mediaType, Screen.Dashboard)
                                                },
                                                onMoreClick = { categoryId, categoryTitle ->
                                                    selectedCategoryId = categoryId
                                                    selectedCategoryTitle = categoryTitle
                                                    activeScreen = Screen.CategoryGrid
                                                },
                                                apiClient = apiClient,
                                                authManager = authManager,
                                                pluginManager = pluginManager,
                                                onManagePluginsClick = {
                                                    activeScreen = Screen.ExtensionManager(Screen.Dashboard)
                                                },
                                                onThemeChange = { themeId ->
                                                    authManager.theme = themeId
                                                    activeThemeId = themeId
                                                },
                                                onLibraryClick = { categoryId, categoryTitle ->
                                                    selectedCategoryId = categoryId
                                                    selectedCategoryTitle = categoryTitle
                                                    activeScreen = Screen.CategoryGrid
                                                }
                                            )
                                        }
                                    }
                                }
                                is Screen.CategoryGrid -> {
                                    if (selectedCategoryId == "schedule") {
                                        CalendarScreen(
                                            apiClient = apiClient,
                                            onMediaClick = { card ->
                                                activeScreen = Screen.MediaDetail(card.id, card.mediaType, Screen.CategoryGrid)
                                            },
                                            onBack = {
                                                activeScreen = Screen.Dashboard
                                            }
                                        )
                                    } else {
                                        CategoryGridScreen(
                                            categoryId = selectedCategoryId,
                                            categoryTitle = selectedCategoryTitle,
                                            apiClient = apiClient,
                                            onMediaClick = { card ->
                                                activeScreen = Screen.MediaDetail(card.id, card.mediaType, Screen.CategoryGrid)
                                            },
                                            onBack = {
                                                activeScreen = Screen.Dashboard
                                            }
                                        )
                                    }
                                }
                                is Screen.MediaDetail -> {
                                    MediaDetailScreen(
                                        mediaId = currentScreen.id,
                                        mediaType = currentScreen.mediaType,
                                        apiClient = apiClient,
                                        pluginManager = pluginManager,
                                        onBack = {
                                            activeScreen = currentScreen.fromScreen
                                        }
                                    )
                                }
                                is Screen.ExtensionManager -> {
                                    ExtensionManagerScreen(
                                        pluginManager = pluginManager,
                                        onBack = {
                                            activeScreen = currentScreen.fromScreen
                                        }
                                    )
                                }
                                is Screen.MediaStreams -> {
                                    MediaStreamsScreen(
                                        mediaId = currentScreen.id,
                                        mediaType = currentScreen.mediaType,
                                        initialPluginId = currentScreen.pluginId,
                                        apiClient = apiClient,
                                        pluginManager = pluginManager,
                                        onBack = {
                                            activeScreen = currentScreen.fromScreen
                                        }
                                    )
                                }
                                is Screen.Player -> {
                                    potok.media.andoid.tv.PlayerScreen(
                                        videoUrl = currentScreen.videoUrl,
                                        title = currentScreen.title,
                                        season = currentScreen.season,
                                        episode = currentScreen.episode,
                                        playlistJson = currentScreen.playlistJson,
                                        onBack = {
                                            activeScreen = currentScreen.fromScreen
                                        }
                                    )
                                }
                                is Screen.CustomExtensionPage -> {
                                    CustomExtensionPageScreen(
                                        tab = currentScreen.tab,
                                        pluginManager = pluginManager,
                                        onBack = {
                                            activeScreen = currentScreen.fromScreen
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Player picker popup
                if (pendingPlayback != null) {
                    PlayerPickerDialog(
                        onPlayerSelected = { playerId, rememberChoice ->
                            val pb = pendingPlayback!!
                            if (rememberChoice) {
                                prefs.edit().putString("default_player", playerId).apply()
                            }
                            pendingPlayback = null
                            if (playerId == "native") {
                                activeScreen = Screen.Player(
                                    pb.url, pb.title, pb.mediaId, pb.mediaType,
                                    pb.season, pb.episode, pb.playlistJson, pb.audiosJson,
                                    activeScreen
                                )
                            } else {
                                launchExternalPlayer(playerId, pb.url, pb.title, pb.mediaId, pb.mediaType, pb.season, pb.episode)
                            }
                        },
                        onDismiss = {
                            pendingPlayback = null
                        }
                    )
                }

            }
        }
    }
}

}

sealed class Screen {
    object Dashboard : Screen()
    object CategoryGrid : Screen()
    data class MediaDetail(val id: Int, val mediaType: String, val fromScreen: Screen) : Screen()
    data class ExtensionManager(val fromScreen: Screen) : Screen()
    data class MediaStreams(val id: Int, val mediaType: String, val pluginId: String, val fromScreen: Screen) : Screen()
    data class CustomExtensionPage(val tab: String, val fromScreen: Screen) : Screen()
    data class Player(
        val videoUrl: String,
        val title: String,
        val mediaId: Int,
        val mediaType: String,
        val season: Int?,
        val episode: Int?,
        val playlistJson: String?,
        val audiosJson: String?,
        val fromScreen: Screen
    ) : Screen()
}

@Composable
fun PlayerPickerDialog(
    onPlayerSelected: (playerId: String, rememberChoice: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val players = listOf(
        Triple("native", "Встроенный плеер (ExoPlayer)", "Рекомендованный нативный плеер с дизайном как в Веб-клиенте"),
        Triple("ddd", "DDD Player", "Универсальный плеер с поддержкой множества форматов"),
        Triple("vimu", "Vimu Media Player", "Плеер для Android TV с удобным управлением"),
        Triple("just", "Just Player", "Минималистичный плеер с аппаратным декодированием")
    )


    val firstFocusRequester = remember { FocusRequester() }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(potok.media.andoid.tv.theme.PotokTheme.colors.bgSidebar)
                .border(1.dp, potok.media.andoid.tv.theme.PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "ВЫБЕРИТЕ ПЛЕЕР",
                color = potok.media.andoid.tv.theme.PotokTheme.colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Text(
                text = "Плеер по умолчанию не выбран. Выберите один из установленных плееров для воспроизведения.",
                color = potok.media.andoid.tv.theme.PotokTheme.colors.textSecondary,
                fontSize = 13.sp
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                players.forEachIndexed { index, (playerId, playerTitle, playerDesc) ->
                    var isFocused by remember { mutableStateOf(false) }

                    val bgColor = if (isFocused) potok.media.andoid.tv.theme.PotokTheme.colors.accent
                        else potok.media.andoid.tv.theme.PotokTheme.colors.bgSurface
                    val titleColor = if (isFocused) potok.media.andoid.tv.theme.PotokTheme.colors.textAccent
                        else potok.media.andoid.tv.theme.PotokTheme.colors.textPrimary
                    val descColor = if (isFocused) potok.media.andoid.tv.theme.PotokTheme.colors.textAccent.copy(alpha = 0.7f)
                        else potok.media.andoid.tv.theme.PotokTheme.colors.textTertiary

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(bgColor)
                            .border(
                                1.dp,
                                if (isFocused) potok.media.andoid.tv.theme.PotokTheme.colors.accent else potok.media.andoid.tv.theme.PotokTheme.colors.bgSurfaceHigh,
                                RoundedCornerShape(10.dp)
                            )
                            .onFocusChanged { isFocused = it.isFocused }
                            .then(if (index == 0) Modifier.focusRequester(firstFocusRequester) else Modifier)
                            .clickable { onPlayerSelected(playerId, false) }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = playerTitle,
                            color = titleColor,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = playerDesc,
                            color = descColor,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Hint
            Text(
                text = "Плеер можно изменить в Настройки → Внешний вид и плеер",
                color = potok.media.andoid.tv.theme.PotokTheme.colors.textTertiary,
                fontSize = 11.sp
            )
        }
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        try {
            firstFocusRequester.requestFocus()
        } catch (_: Exception) {}
    }
}

@Composable
fun CustomExtensionPageScreen(
    tab: String,
    pluginManager: PluginManager,
    onBack: () -> Unit
) {
    val contributions = pluginManager.registeredContributions.filter { it.slotName == "extension-page" }
    val contribution = contributions.find { it.slotId.equals(tab, ignoreCase = true) }
    val showHeader = contribution == null || (contribution.hideHeader != true && !contribution.title.isNullOrBlank())
    val title = contribution?.title ?: "Расширение"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(potok.media.andoid.tv.theme.PotokTheme.colors.bgWindow)
            .padding(24.dp)
    ) {
        if (showHeader) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(bottom = 24.dp)
            ) {
                Text(
                    text = title.uppercase(),
                    color = potok.media.andoid.tv.theme.PotokTheme.colors.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            potok.media.andoid.plugins.ExtensionSlotHost(
                slotName = "extension-page",
                pluginManager = pluginManager,
                contributionId = tab,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun SetupBffScreen(onSaved: (String) -> Unit) {
    var urlInput by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {}
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(potok.media.andoid.tv.theme.PotokTheme.colors.bgWindow),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(480.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(potok.media.andoid.tv.theme.PotokTheme.colors.bgSurface)
                .border(1.dp, potok.media.andoid.tv.theme.PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(16.dp))
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(potok.media.andoid.tv.theme.PotokTheme.colors.accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                LucideIcon(
                    iconName = "globe",
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = potok.media.andoid.tv.theme.PotokTheme.colors.accent
                )
            }
            
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Настройка шлюза BFF",
                    color = potok.media.andoid.tv.theme.PotokTheme.colors.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Для работы приложения Potok укажите адрес вашего сервера шлюза (например, https://api.potok.rip)",
                    color = potok.media.andoid.tv.theme.PotokTheme.colors.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }
            
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                placeholder = { Text("https://api.yourserver.com", color = potok.media.andoid.tv.theme.PotokTheme.colors.textSecondary) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .focusRequester(focusRequester),
                shape = RoundedCornerShape(8.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = potok.media.andoid.tv.theme.PotokTheme.colors.bgSurfaceHigh,
                    unfocusedContainerColor = potok.media.andoid.tv.theme.PotokTheme.colors.bgWindow,
                    focusedTextColor = potok.media.andoid.tv.theme.PotokTheme.colors.textPrimary,
                    unfocusedTextColor = potok.media.andoid.tv.theme.PotokTheme.colors.textSecondary,
                    focusedIndicatorColor = potok.media.andoid.tv.theme.PotokTheme.colors.accent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
            
            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = potok.media.andoid.tv.theme.PotokTheme.colors.error,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
            
            var isSaveFocused by remember { mutableStateOf(false) }
            TvButton(
                onClick = {
                    val cleanUrl = urlInput.trim().removeSuffix("/")
                    if (cleanUrl.isBlank()) {
                        errorMessage = "Адрес не может быть пустым"
                        return@TvButton
                    }
                    val normalized = if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                        "https://$cleanUrl" // Default to HTTPS
                    } else {
                        cleanUrl
                    }
                    
                    isLoading = true
                    errorMessage = null
                    scope.launch {
                        try {
                            // Temporary client to ping the entered address
                            val testClient = ApiClient(normalized)
                            val isOk = testClient.ping()
                            if (isOk) {
                                onSaved(normalized)
                            } else {
                                errorMessage = "Не удалось связаться с сервером по этому адресу"
                            }
                        } catch (e: Exception) {
                            errorMessage = "Ошибка проверки: ${e.message}"
                        } finally {
                            isLoading = false
                        }
                    }
                },
                colors = TvButtonDefaults.colors(
                    containerColor = if (isSaveFocused) potok.media.andoid.tv.theme.PotokTheme.colors.accent else potok.media.andoid.tv.theme.PotokTheme.colors.accent.copy(alpha = 0.3f),
                    contentColor = if (isSaveFocused) potok.media.andoid.tv.theme.PotokTheme.colors.textAccent else potok.media.andoid.tv.theme.PotokTheme.colors.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .onFocusChanged { isSaveFocused = it.isFocused },
                shape = TvButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                enabled = !isLoading
            ) {
                if (isLoading) {
                    PremiumLoader(color = potok.media.andoid.tv.theme.PotokTheme.colors.textPrimary, size = 24.dp)
                } else {
                    Text("Сохранить и подключиться", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}