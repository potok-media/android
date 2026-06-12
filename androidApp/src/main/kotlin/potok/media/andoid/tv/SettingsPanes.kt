package potok.media.andoid.tv

import android.content.SharedPreferences
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import potok.media.andoid.AuthManager
import potok.media.andoid.network.ApiClient
import potok.media.andoid.plugins.RegisteredPlugin
import potok.media.andoid.tv.theme.AppTheme
import potok.media.andoid.tv.theme.PotokTheme
import java.io.BufferedReader
import java.io.InputStreamReader

@Composable
fun DetailHeader(iconName: String, title: String) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsIcon(name = iconName, tint = PotokTheme.colors.accent, modifier = Modifier.size(22.dp))
            Text(
                text = title.uppercase(),
                color = PotokTheme.colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(PotokTheme.colors.bgSurfaceHigh)
        )
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
fun SettingsRightPane(
    activeScreen: SettingsScreen,
    configExtensions: List<RegisteredPlugin>,
    apiClient: ApiClient,
    authManager: AuthManager,
    settingsMap: MutableMap<String, String>,
    showPasswordMap: MutableMap<String, Boolean>,
    onNavigate: (SettingsScreen) -> Unit,
    onManagePluginsClick: () -> Unit,
    onThemeChange: (String) -> Unit,
    onNavigateHome: () -> Unit,
    prefs: SharedPreferences,
    rightPaneFocusRequester: FocusRequester,
    defaultPlayer: String,
    onSelectPlayerClick: () -> Unit,
    playerSelectFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .background(PotokTheme.colors.bgWindow)
            .border(1.dp, PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(16.dp))
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.Top
        ) {
            when (activeScreen) {
                SettingsScreen.Root -> {
                    SettingsRootPane(
                        configExtensions = configExtensions,
                        onNavigate = onNavigate,
                        onManagePluginsClick = onManagePluginsClick,
                        onNavigateHome = onNavigateHome
                    )
                }
                SettingsScreen.General -> {
                    SettingsGeneralPane(apiClient = apiClient, rightPaneFocusRequester = rightPaneFocusRequester)
                }
                SettingsScreen.Theme -> {
                    SettingsThemePane(
                        authManager = authManager,
                        onThemeChange = onThemeChange,
                        prefs = prefs,
                        rightPaneFocusRequester = rightPaneFocusRequester,
                        defaultPlayer = defaultPlayer,
                        onSelectPlayerClick = onSelectPlayerClick,
                        playerSelectFocusRequester = playerSelectFocusRequester
                    )
                }
                SettingsScreen.Accessibility -> {
                    SettingsAccessibilityPane(rightPaneFocusRequester = rightPaneFocusRequester)
                }
                SettingsScreen.PluginsList -> {
                    SettingsPluginsListPane(
                        configExtensions = configExtensions,
                        onNavigate = onNavigate,
                        rightPaneFocusRequester = rightPaneFocusRequester
                    )
                }
                SettingsScreen.ManagePlugins -> {
                    SettingsManagePluginsPane(
                        onManagePluginsClick = onManagePluginsClick,
                        rightPaneFocusRequester = rightPaneFocusRequester
                    )
                }
                SettingsScreen.ReturnHome -> {
                    SettingsReturnHomePane(
                        onNavigateHome = onNavigateHome,
                        rightPaneFocusRequester = rightPaneFocusRequester
                    )
                }
                SettingsScreen.Console -> {
                    SettingsConsolePane(rightPaneFocusRequester = rightPaneFocusRequester)
                }
                is SettingsScreen.PluginConfig -> {
                    SettingsPluginConfigPane(
                        activeScreen = activeScreen,
                        configExtensions = configExtensions,
                        settingsMap = settingsMap,
                        showPasswordMap = showPasswordMap,
                        prefs = prefs,
                        rightPaneFocusRequester = rightPaneFocusRequester
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsRootPane(
    configExtensions: List<RegisteredPlugin>,
    onNavigate: (SettingsScreen) -> Unit,
    onManagePluginsClick: () -> Unit,
    onNavigateHome: () -> Unit
) {
    DetailHeader(iconName = "tune", title = "Панель управления")
    
    Text("Основные разделы настроек приложения Potok TV. Выберите нужную категорию на левой панели.", color = PotokTheme.colors.textSecondary, fontSize = 14.sp)
}

@Composable
fun SettingsGeneralPane(apiClient: ApiClient, rightPaneFocusRequester: FocusRequester) {
    DetailHeader(iconName = "globe", title = "Профили подключения")

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("potok_plugin_prefs", Context.MODE_PRIVATE) }
    var currentBaseUrl by remember { mutableStateOf(apiClient.baseUrl) }
    var showEditDialog by remember { mutableStateOf(false) }

    var connectionStatus by remember { mutableStateOf("Проверка...") }
    val defaultStatusColor = PotokTheme.colors.textSecondary
    val successColor = PotokTheme.colors.success
    val errorColor = PotokTheme.colors.error
    var statusColor by remember { mutableStateOf(Color.Unspecified) }
    val resolvedStatusColor = if (statusColor == Color.Unspecified) defaultStatusColor else statusColor

    LaunchedEffect(currentBaseUrl) {
        connectionStatus = "Проверка..."
        statusColor = defaultStatusColor
        try {
            val isOk = apiClient.ping()
            if (isOk) {
                connectionStatus = "Подключено"
                statusColor = successColor
            } else {
                connectionStatus = "Ошибка подключения"
                statusColor = errorColor
            }
        } catch (e: Exception) {
            connectionStatus = "Ошибка подключения"
            statusColor = errorColor
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TvSettingsClickableRow(
            title = "Адрес шлюза (BFF)",
            subtitle = currentBaseUrl,
            onClick = { showEditDialog = true },
            modifier = Modifier.focusRequester(rightPaneFocusRequester)
        )
        SettingsRow(label = "Статус подключения", value = connectionStatus, valueColor = resolvedStatusColor)
    }

    if (showEditDialog) {
        BffEditDialog(
            initialValue = currentBaseUrl,
            onSave = { newValue ->
                val cleanUrl = newValue.trim().removeSuffix("/")
                if (cleanUrl.isNotEmpty()) {
                    prefs.edit().putString("bff_base_url", cleanUrl).apply()
                    apiClient.baseUrl = cleanUrl
                    currentBaseUrl = cleanUrl
                }
                showEditDialog = false
            },
            onDismiss = { showEditDialog = false }
        )
    }
}

@Composable
fun BffEditDialog(
    initialValue: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var textValue by remember { mutableStateOf(initialValue) }
    val focusRequester = remember { FocusRequester() }
    val saveFocusRequester = remember { FocusRequester() }
    val cancelFocusRequester = remember { FocusRequester() }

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
        Column(
            modifier = Modifier
                .width(420.dp)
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
                text = "Изменение адреса BFF",
                color = PotokTheme.colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            TvOutlinedTextField(
                value = textValue,
                onValueChange = { textValue = it },
                placeholder = "http://...",
                imeAction = ImeAction.Done,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .focusRequester(focusRequester)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Cancel Button
                var cancelFocused by remember { mutableStateOf(false) }
                val cancelBgColor by animateColorAsState(
                    targetValue = if (cancelFocused) PotokTheme.colors.bgSurfaceHigh else Color.Transparent
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(cancelBgColor)
                        .border(1.dp, if (cancelFocused) PotokTheme.colors.accent else Color.White.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                        .onFocusChanged { cancelFocused = it.isFocused }
                        .focusRequester(cancelFocusRequester)
                        .clickable { onDismiss() }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Отмена", color = if (cancelFocused) PotokTheme.colors.accent else PotokTheme.colors.textPrimary, fontSize = 14.sp)
                }

                // Save Button
                var saveFocused by remember { mutableStateOf(false) }
                val saveBgColor by animateColorAsState(
                    targetValue = if (saveFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurface
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(saveBgColor)
                        .border(1.dp, if (saveFocused) PotokTheme.colors.accent else Color.Transparent, RoundedCornerShape(8.dp))
                        .onFocusChanged { saveFocused = it.isFocused }
                        .focusRequester(saveFocusRequester)
                        .clickable { onSave(textValue) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Сохранить", color = if (saveFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        LaunchedEffect(Unit) {
            try {
                focusRequester.requestFocus()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

@Composable
fun SettingsThemePane(
    authManager: AuthManager,
    onThemeChange: (String) -> Unit,
    prefs: SharedPreferences,
    rightPaneFocusRequester: FocusRequester,
    defaultPlayer: String,
    onSelectPlayerClick: () -> Unit,
    playerSelectFocusRequester: FocusRequester
) {
    DetailHeader(iconName = "tune", title = "Внешний вид и плеер")

    Text("Цветовой акцент", fontSize = 14.sp, color = PotokTheme.colors.textSecondary, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(10.dp))

    val themes = AppTheme.values()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        themes.forEachIndexed { index, themeOption ->
            val isSelected = authManager.theme == themeOption.id
            val itemModifier = if (index == 0) Modifier.focusRequester(rightPaneFocusRequester) else Modifier
            TvSettingsThemeCard(
                themeName = themeOption.displayName,
                isSelected = isSelected,
                themeOption = themeOption,
                onClick = { onThemeChange(themeOption.id) },
                modifier = itemModifier
            )
        }
    }

    Spacer(modifier = Modifier.height(24.dp))
    Text("Плеер по умолчанию", fontSize = 14.sp, color = PotokTheme.colors.textSecondary, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(4.dp))
    Text("При запуске видео будет открыт выбранный плеер. Если плеер не выбран, появится окно выбора.", fontSize = 12.sp, color = PotokTheme.colors.textTertiary)
    Spacer(modifier = Modifier.height(10.dp))

    val playerTitle = when (defaultPlayer) {
        "" -> "Не выбран"
        "ddd" -> "DDD Player"
        "vimu" -> "Vimu Media Player"
        "just" -> "Just Player"
        else -> defaultPlayer
    }

    TvSettingsClickableRow(
        title = "Выбрать плеер",
        subtitle = "Текущий выбор: $playerTitle",
        onClick = onSelectPlayerClick,
        modifier = Modifier.focusRequester(playerSelectFocusRequester)
    )
}

@Composable
fun SettingsAccessibilityPane(rightPaneFocusRequester: FocusRequester) {
    DetailHeader(iconName = "eye", title = "Специальные возможности")
    
    Text(
        text = "Параметры доступности и улучшения видимости интерфейса. Дополнительные опции масштабирования и высококонтрастных шрифтов не требуются в текущей версии клиента.",
        color = PotokTheme.colors.textSecondary,
        fontSize = 14.sp
    )
}

@Composable
fun SettingsPluginsListPane(
    configExtensions: List<RegisteredPlugin>,
    onNavigate: (SettingsScreen) -> Unit,
    rightPaneFocusRequester: FocusRequester
) {
    DetailHeader(iconName = "puzzle", title = "Настройки плагинов")

    if (configExtensions.isEmpty()) {
        Text("Нет доступных настроек плагинов", color = PotokTheme.colors.textTertiary, fontSize = 14.sp)
    } else {
        configExtensions.forEachIndexed { index, ext ->
            val itemModifier = if (index == 0) Modifier.focusRequester(rightPaneFocusRequester) else Modifier
            TvSettingsClickableRow(
                title = ext.manifest.name,
                subtitle = ext.manifest.description ?: "Конфигурация плагина",
                onClick = { onNavigate(SettingsScreen.PluginConfig(ext.id, ext.manifest.name)) },
                modifier = itemModifier
            )
        }
    }
}

@Composable
fun SettingsManagePluginsPane(
    onManagePluginsClick: () -> Unit,
    rightPaneFocusRequester: FocusRequester
) {
    DetailHeader(iconName = "puzzle", title = "Расширения")
    
    Text(
        text = "Здесь вы можете управлять установленными плагинами: устанавливать новые плагины, удалять существующие или обновлять их до последних версий.",
        color = PotokTheme.colors.textSecondary,
        fontSize = 14.sp
    )
    Spacer(modifier = Modifier.height(16.dp))
    TvSettingsClickableRow(
        title = "Открыть менеджер плагинов",
        subtitle = "Перейти к экрану установки и обновления",
        onClick = onManagePluginsClick,
        modifier = Modifier.focusRequester(rightPaneFocusRequester)
    )
}

@Composable
fun SettingsReturnHomePane(
    onNavigateHome: () -> Unit,
    rightPaneFocusRequester: FocusRequester
) {
    DetailHeader(iconName = "globe", title = "Выход")
    
    Text(
        text = "Выход из настроек и возврат к домашнему экрану Potok TV.",
        color = PotokTheme.colors.textSecondary,
        fontSize = 14.sp
    )
    Spacer(modifier = Modifier.height(16.dp))
    TvSettingsClickableRow(
        title = "Вернуться на главную",
        subtitle = "Открыть домашний экран",
        onClick = onNavigateHome,
        modifier = Modifier.focusRequester(rightPaneFocusRequester)
    )
}

@Composable
fun SettingsConsolePane(rightPaneFocusRequester: FocusRequester) {
    DetailHeader(iconName = "console", title = "Консоль отладки")
    
    var refreshTrigger by remember { mutableStateOf(0) }
    val logs = remember { mutableStateListOf<String>() }
    var isLoading by remember { mutableStateOf(true) }
    
    LaunchedEffect(refreshTrigger) {
        isLoading = true
        try {
            val process = Runtime.getRuntime().exec("logcat -d -t 100")
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val lines = mutableListOf<String>()
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                line?.let { lines.add(it) }
            }
            if (lines.isEmpty()) {
                lines.add("INFO: Console initialized. No logs found in buffer.")
            }
            logs.clear()
            logs.addAll(lines)
        } catch (e: Exception) {
            logs.clear()
            logs.add("ERROR: Failed to read logcat: ${e.message}")
        } finally {
            isLoading = false
        }
    }
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(PotokTheme.colors.bgSidebar)
            .border(1.dp, PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(8.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Системный лог (Logcat)", color = PotokTheme.colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (isLoading) {
                Text("Загрузка...", color = PotokTheme.colors.accent, fontSize = 12.sp)
            } else {
                var isBtnFocused by remember { mutableStateOf(false) }
                Text(
                    text = "Обновить",
                    color = if (isBtnFocused) PotokTheme.colors.accent else PotokTheme.colors.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .focusRequester(rightPaneFocusRequester)
                        .onFocusChanged { isBtnFocused = it.isFocused }
                        .clickable { refreshTrigger++ }
                )
            }
        }
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            logs.forEach { log ->
                val logColor = when {
                    log.contains(" E ") || log.contains("ERROR") -> PotokTheme.colors.error
                    log.contains(" W ") || log.contains("WARN") -> PotokTheme.colors.warning
                    log.contains(" D ") || log.contains("DEBUG") -> PotokTheme.colors.accent
                    log.contains(" I ") || log.contains("INFO") -> PotokTheme.colors.success
                    else -> PotokTheme.colors.textSecondary
                }
                Text(
                    text = log,
                    color = logColor,
                    fontSize = 11.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
fun SettingsPluginConfigPane(
    activeScreen: SettingsScreen.PluginConfig,
    configExtensions: List<RegisteredPlugin>,
    settingsMap: MutableMap<String, String>,
    showPasswordMap: MutableMap<String, Boolean>,
    prefs: SharedPreferences,
    rightPaneFocusRequester: FocusRequester
) {
    val ext = configExtensions.find { it.id == activeScreen.pluginId } ?: return
    DetailHeader(iconName = "puzzle", title = "Настройки: ${ext.manifest.name}")

    var isFirst = true
    ext.manifest.config.forEach { (key, field) ->
        if (field.dependsOn != null) {
            val depValue = settingsMap["${ext.id}:${field.dependsOn}"] ?: "false"
            if (depValue != "true") return@forEach
        }

        val itemModifier = if (isFirst) {
            isFirst = false
            Modifier.focusRequester(rightPaneFocusRequester)
        } else Modifier

        key(ext.id + ":" + key) {
            if (field.type == "boolean") {
                val currentVal = settingsMap["${ext.id}:$key"] ?: "false"
                TvSettingsSwitchRow(
                    label = field.label,
                    checked = currentVal == "true",
                    onCheckedChange = { newVal ->
                        val newValStr = newVal.toString()
                        settingsMap["${ext.id}:$key"] = newValStr
                        prefs.edit().putString("potok_plugin:scoped:${ext.id}:$key", newValStr).apply()
                    },
                    modifier = itemModifier
                )
            } else {
                val currentVal = settingsMap["${ext.id}:$key"] ?: ""
                val isShowPassword = showPasswordMap["${ext.id}:$key"] == true
                SettingsFieldInput(
                    pluginId = ext.id,
                    configKey = key,
                    label = field.label,
                    fieldType = field.type,
                    currentVal = currentVal,
                    isShowPassword = isShowPassword,
                    onToggleShowPassword = { showPasswordMap["${ext.id}:$key"] = !isShowPassword },
                    onValueChange = { newVal ->
                        settingsMap["${ext.id}:$key"] = newVal
                        val storageValue = if (field.type == "string") "\"$newVal\"" else newVal
                        prefs.edit().putString("potok_plugin:scoped:${ext.id}:$key", storageValue).apply()
                    },
                    modifier = itemModifier
                )
            }
        }
    }
}

@Composable
fun SettingsFieldInput(
    pluginId: String,
    configKey: String,
    label: String,
    fieldType: String,
    currentVal: String,
    isShowPassword: Boolean,
    onToggleShowPassword: () -> Unit,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isPassword = remember(configKey, label) {
        val k = configKey.lowercase()
        val l = label.lowercase()
        k.contains("key") || k.contains("password") || k.contains("token") ||
        l.contains("key") || l.contains("password") || l.contains("token")
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text("$label:", color = PotokTheme.colors.textSecondary, fontSize = 14.sp)
        TvOutlinedTextField(
            value = currentVal,
            onValueChange = onValueChange,
            placeholder = label,
            visualTransformation = if (isPassword && !isShowPassword) PasswordVisualTransformation() else VisualTransformation.None,
            trailingIcon = if (isPassword) {
                {
                    IconButton(
                        onClick = onToggleShowPassword,
                        modifier = Modifier.focusProperties { canFocus = false }
                    ) {
                        Text(
                            text = if (isShowPassword) "Скрыть" else "Показать",
                            fontSize = 12.sp,
                            color = PotokTheme.colors.textSecondary
                        )
                    }
                }
            } else null,
            imeAction = ImeAction.Done,
            modifier = Modifier.fillMaxWidth().height(56.dp)
        )
    }
}
