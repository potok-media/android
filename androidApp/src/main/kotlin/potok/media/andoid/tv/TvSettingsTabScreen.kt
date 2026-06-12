package potok.media.andoid.tv

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import potok.media.andoid.AuthManager
import potok.media.andoid.network.ApiClient
import potok.media.andoid.plugins.RegisteredPlugin
import potok.media.andoid.plugins.PluginManager
import potok.media.andoid.tv.theme.PotokTheme

@Composable
fun TvSettingsTabScreen(
    apiClient: ApiClient,
    authManager: AuthManager,
    pluginManager: PluginManager,
    onManagePluginsClick: () -> Unit,
    onThemeChange: (String) -> Unit,
    onNavigateHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("potok_plugin_prefs", Context.MODE_PRIVATE) }
    var showPlayerDialog by remember { mutableStateOf(false) }
    var defaultPlayer by remember { mutableStateOf(prefs.getString("default_player", "") ?: "") }

    val extensions = remember { pluginManager.getInstalledPlugins() }
    val configExtensions = remember(extensions) {
        extensions.filter { it.enabled && it.manifest.config.isNotEmpty() }
    }

    val settingsMap = remember { mutableStateMapOf<String, String>() }
    val showPasswordMap = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(extensions) {
        extensions.forEach { ext ->
            ext.manifest.config.forEach { (key, field) ->
                val storageKey = "potok_plugin:scoped:${ext.id}:$key"
                val value = prefs.getString(storageKey, "") ?: ""
                val cleanValue = if (value.isEmpty() || value == "\"\"") {
                    val def = field.default
                    if (def is kotlinx.serialization.json.JsonPrimitive && def.isString) {
                        def.content
                    } else {
                        def.toString()
                    }
                } else {
                    if (value.startsWith("\"") && value.endsWith("\"") && value.length >= 2) {
                        value.substring(1, value.length - 1)
                    } else value
                }
                settingsMap["${ext.id}:$key"] = cleanValue
            }
        }
    }

    var activeScreen by remember { mutableStateOf<SettingsScreen>(SettingsScreen.Theme) }
    val rightPaneFocusRequester = remember { FocusRequester() }
    val playerSelectFocusRequester = remember { FocusRequester() }

    Box(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.35f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PotokTheme.colors.bgSidebar)
                    .border(1.dp, PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 24.dp)
            ) {
                SettingsLeftPane(
                    activeScreen = activeScreen,
                    configExtensions = configExtensions,
                    onActiveScreenChange = { activeScreen = it },
                    onManagePluginsClick = onManagePluginsClick,
                    onNavigateHome = onNavigateHome,
                    rightPaneFocusRequester = rightPaneFocusRequester
                )
            }

            SettingsRightPane(
                activeScreen = activeScreen,
                configExtensions = configExtensions,
                apiClient = apiClient,
                authManager = authManager,
                settingsMap = settingsMap,
                showPasswordMap = showPasswordMap,
                onNavigate = { activeScreen = it },
                onManagePluginsClick = onManagePluginsClick,
                onThemeChange = onThemeChange,
                onNavigateHome = onNavigateHome,
                prefs = prefs,
                rightPaneFocusRequester = rightPaneFocusRequester,
                defaultPlayer = defaultPlayer,
                onSelectPlayerClick = { showPlayerDialog = true },
                playerSelectFocusRequester = playerSelectFocusRequester,
                modifier = Modifier.weight(0.65f)
            )
        }

        if (showPlayerDialog) {
            PlayerSelectionDialog(
                currentSelection = defaultPlayer,
                onSelect = { selectedPlayer ->
                    prefs.edit().putString("default_player", selectedPlayer).apply()
                    defaultPlayer = selectedPlayer
                    showPlayerDialog = false
                    try {
                        playerSelectFocusRequester.requestFocus()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                },
                onDismiss = {
                    showPlayerDialog = false
                    try {
                        playerSelectFocusRequester.requestFocus()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            )
        }
    }
}

@Composable
fun PlayerSelectionDialog(
    currentSelection: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val players = listOf(
        Pair("", "Не выбран"),
        Pair("native", "Встроенный плеер (ExoPlayer)"),
        Pair("ddd", "DDD Player"),
        Pair("vimu", "Vimu Media Player"),
        Pair("just", "Just Player")
    )

    BackHandler {
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.8f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        val firstItemFocusRequester = remember { FocusRequester() }

        Column(
            modifier = Modifier
                .width(380.dp)
                .wrapContentHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(PotokTheme.colors.bgSurfaceHigh)
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) { /* Stop propagation */ }
                .padding(24.dp)
        ) {
            Text(
                text = "Выбор плеера по умолчанию",
                color = PotokTheme.colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                players.forEachIndexed { index, (playerId, playerTitle) ->
                    val isSelected = currentSelection == playerId
                    val itemModifier = if (index == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier
                    
                    TvSettingsSelectableRow(
                        title = playerTitle,
                        subtitle = when (playerId) {
                            "" -> "При запуске видео будет показано окно выбора плеера"
                            "native" -> "Рекомендованный нативный плеер с дизайном как в Веб-клиенте"
                            "ddd" -> "Универсальный плеер с поддержкой множества форматов"
                            "vimu" -> "Плеер для Android TV с удобным управлением"
                            "just" -> "Минималистичный плеер с аппаратным декодированием"
                            else -> ""
                        },
                        isSelected = isSelected,

                        onClick = { onSelect(playerId) },
                        modifier = itemModifier
                    )
                }
            }
        }

        LaunchedEffect(Unit) {
            try {
                firstItemFocusRequester.requestFocus()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

@Composable
fun SettingsCategoryHeader(title: String) {
    Column(modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)) {
        Text(
            text = title.uppercase(),
            color = PotokTheme.colors.textTertiary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SettingsLeftPane(
    activeScreen: SettingsScreen,
    configExtensions: List<RegisteredPlugin>,
    onActiveScreenChange: (SettingsScreen) -> Unit,
    onManagePluginsClick: () -> Unit,
    onNavigateHome: () -> Unit,
    rightPaneFocusRequester: FocusRequester
) {
    val scrollState = rememberScrollState()
    val focusRequester = remember { FocusRequester() }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Text("Настройки", fontSize = 22.sp, color = PotokTheme.colors.textPrimary, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text("Панель управления", fontSize = 13.sp, color = PotokTheme.colors.textSecondary)
        Spacer(modifier = Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(PotokTheme.colors.bgSurfaceHigh)
        )
        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .focusRestorer(focusRequester)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsCategoryHeader(title = "Приложение")

            TvSettingsParentItem(
                title = "Основные",
                isActive = activeScreen is SettingsScreen.Theme,
                iconName = "tune",
                modifier = Modifier.focusRequester(focusRequester),
                onClick = {
                    onActiveScreenChange(SettingsScreen.Theme)
                }
            )

            TvSettingsParentItem(
                title = "Профили подключения",
                isActive = activeScreen is SettingsScreen.General,
                iconName = "globe",
                onClick = {
                    onActiveScreenChange(SettingsScreen.General)
                }
            )

            TvSettingsParentItem(
                title = "Специальные возможности",
                isActive = activeScreen is SettingsScreen.Accessibility,
                iconName = "eye",
                onClick = {
                    onActiveScreenChange(SettingsScreen.Accessibility)
                }
            )

            SettingsCategoryHeader(title = "Интеграции")

            TvSettingsParentItem(
                title = "Расширения",
                isActive = activeScreen is SettingsScreen.ManagePlugins,
                iconName = "puzzle",
                onClick = {
                    onActiveScreenChange(SettingsScreen.ManagePlugins)
                }
            )

            TvSettingsParentItem(
                title = "Консоль",
                isActive = activeScreen is SettingsScreen.Console,
                iconName = "console",
                onClick = {
                    onActiveScreenChange(SettingsScreen.Console)
                }
            )

            if (configExtensions.isNotEmpty()) {
                SettingsCategoryHeader(title = "Плагины")

                configExtensions.forEach { ext ->
                    val isCurrent = activeScreen is SettingsScreen.PluginConfig && activeScreen.pluginId == ext.id
                    TvSettingsParentItem(
                        title = ext.manifest.name,
                        isActive = isCurrent,
                        iconName = "puzzle",
                        onClick = {
                            onActiveScreenChange(SettingsScreen.PluginConfig(ext.id, ext.manifest.name))
                        }
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
