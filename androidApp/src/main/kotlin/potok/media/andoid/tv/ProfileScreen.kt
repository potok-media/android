package potok.media.andoid.tv

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextFieldDefaults
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import androidx.tv.material3.Icon
import androidx.tv.material3.RadioButton
import androidx.tv.material3.RadioButtonDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import potok.media.andoid.AuthManager
import potok.media.andoid.network.*

import potok.media.andoid.tv.theme.PotokTheme

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun ProfileScreen(
    apiClient: ApiClient,
    authManager: AuthManager,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    
    // Potok Auth States
    var isRegisterMode by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    
    // Trakt states
    var traktProfile by remember { mutableStateOf<TraktProfile?>(null) }
    var deviceCode by remember { mutableStateOf<DeviceCodeResponse?>(null) }
    var loadingTrakt by remember { mutableStateOf(false) }
    var secondsRemaining by remember { mutableStateOf(0) }

    val focusRequesterUsername = remember { FocusRequester() }
    val focusRequesterPassword = remember { FocusRequester() }

    // Synchronize token state on launch
    LaunchedEffect(Unit) {
        apiClient.potokToken = authManager.potokToken
        apiClient.traktToken = authManager.traktToken
        if (authManager.potokToken == null) {
            focusRequesterUsername.requestFocus()
        }
    }

    // Auth actions
    fun handleAuth() {
        if (username.isBlank() || password.isBlank()) {
            errorMessage = "Заполните все поля"
            return
        }
        isLoading = true
        errorMessage = null
        scope.launch {
            try {
                val req = AuthRequest(username, password)
                val response = if (isRegisterMode) {
                    apiClient.register(req)
                } else {
                    apiClient.login(req)
                }
                authManager.potokToken = response.token
                authManager.potokUser = response.user
                authManager.syncStrategy = response.user.syncStrategy
                apiClient.potokToken = response.token
                
                response.user.traktAccessToken?.let {
                    authManager.traktToken = it
                    apiClient.traktToken = it
                }
            } catch (e: Exception) {
                errorMessage = e.message ?: "Ошибка авторизации"
            } finally {
                isLoading = false
            }
        }
    }

    // Trakt profile loading
    LaunchedEffect(authManager.syncStrategy, authManager.traktToken) {
        if (authManager.syncStrategy == "trakt" && authManager.traktToken != null) {
            loadingTrakt = true
            try {
                val profile = apiClient.fetchTraktProfile()
                traktProfile = profile
            } catch (e: Exception) {
                traktProfile = null
            } finally {
                loadingTrakt = false
            }
        }
    }

    // Device Code countdown
    LaunchedEffect(deviceCode) {
        if (deviceCode != null) {
            secondsRemaining = deviceCode!!.expires_in
            while (secondsRemaining > 0) {
                delay(1000L)
                secondsRemaining--
            }
            deviceCode = null
        }
    }

    // Trakt Device Code Polling
    LaunchedEffect(deviceCode) {
        if (deviceCode != null) {
            val codeVal = deviceCode!!.device_code
            val interval = if (deviceCode!!.interval > 0) deviceCode!!.interval.toLong() else 5L
            while (deviceCode != null) {
                delay(interval * 1000L)
                try {
                    val tokenResponse = apiClient.getTraktToken(codeVal)
                    authManager.traktToken = tokenResponse.access_token
                    apiClient.traktToken = tokenResponse.access_token
                    
                    // Fetch profile immediately
                    try {
                        traktProfile = apiClient.fetchTraktProfile()
                    } catch (e: Exception) {
                        traktProfile = null
                    }
                    deviceCode = null
                    break
                } catch (e: Exception) {
                    if (e.message != "UNAUTHORIZED") {
                        deviceCode = null
                        errorMessage = "Срок действия кода авторизации истек"
                        break
                    }
                }
            }
        }
    }

    // Sync Strategy update
    fun selectStrategy(strategy: String) {
        authManager.syncStrategy = strategy
        scope.launch {
            if (authManager.potokToken != null) {
                try {
                    val updatedUser = apiClient.updateSyncStrategy(strategy)
                    authManager.potokUser = updatedUser
                } catch (e: Exception) {
                    errorMessage = "Не удалось обновить стратегию на сервере"
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PotokTheme.colors.bgWindow)
    ) {
        if (authManager.potokToken == null) {
            // Unauthenticated Split Screen
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(48.dp),
                horizontalArrangement = Arrangement.spacedBy(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Brand Intro Column
                Column(
                    modifier = Modifier.weight(1.2f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Добро пожаловать в Potok",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = PotokTheme.colors.textPrimary
                    )
                    Text(
                        text = "Войдите под вашей учетной записью Potok Server для доступа к каталогу, истории просмотра и плагинам.",
                        fontSize = 18.sp,
                        color = PotokTheme.colors.textSecondary,
                        lineHeight = 26.sp
                    )
                }

                // Right Form Column
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PotokTheme.colors.bgSurface)
                        .border(1.dp, PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(16.dp))
                        .padding(32.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isRegisterMode) "Регистрация аккаунта" else "Вход в аккаунт",
                            color = PotokTheme.colors.textPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            placeholder = { Text("Имя пользователя", color = PotokTheme.colors.textSecondary) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .focusRequester(focusRequesterUsername),
                            shape = RoundedCornerShape(8.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = PotokTheme.colors.bgSurfaceHigh,
                                unfocusedContainerColor = PotokTheme.colors.bgWindow,
                                focusedTextColor = PotokTheme.colors.textPrimary,
                                unfocusedTextColor = PotokTheme.colors.textSecondary,
                                focusedIndicatorColor = PotokTheme.colors.accent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            placeholder = { Text("Пароль", color = PotokTheme.colors.textSecondary) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .focusRequester(focusRequesterPassword),
                            shape = RoundedCornerShape(8.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = PotokTheme.colors.bgSurfaceHigh,
                                unfocusedContainerColor = PotokTheme.colors.bgWindow,
                                focusedTextColor = PotokTheme.colors.textPrimary,
                                unfocusedTextColor = PotokTheme.colors.textSecondary,
                                focusedIndicatorColor = PotokTheme.colors.accent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )

                        if (errorMessage != null) {
                            Text(
                                text = errorMessage!!,
                                color = PotokTheme.colors.error,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            var isSubmitFocused by remember { mutableStateOf(false) }
                            Button(
                                onClick = { handleAuth() },
                                colors = ButtonDefaults.colors(
                                    containerColor = if (isSubmitFocused) PotokTheme.colors.accent else PotokTheme.colors.accent.copy(alpha = 0.3f),
                                    contentColor = if (isSubmitFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .onFocusChanged { isSubmitFocused = it.isFocused },
                                shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                                enabled = !isLoading
                            ) {
                                if (isLoading) {
                                    PremiumLoader(color = PotokTheme.colors.textPrimary, size = 24.dp)
                                } else {
                                    Text(if (isRegisterMode) "Регистрация" else "Войти", fontWeight = FontWeight.Bold)
                                }
                            }

                            var isToggleFocused by remember { mutableStateOf(false) }
                            Button(
                                onClick = {
                                    isRegisterMode = !isRegisterMode
                                    errorMessage = null
                                },
                                colors = ButtonDefaults.colors(
                                    containerColor = if (isToggleFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh,
                                    contentColor = if (isToggleFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .onFocusChanged { isToggleFocused = it.isFocused },
                                shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                                enabled = !isLoading
                            ) {
                                Text(if (isRegisterMode) "Вход" else "Регистрация", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            // Authenticated Dashboard Section
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Left Column: User card and Strategy Options
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Profile Header card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(PotokTheme.colors.bgSurface)
                            .border(1.dp, PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Avatar placeholder
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(PotokTheme.colors.accent, PotokTheme.colors.accent.copy(alpha = 0.5f))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (authManager.potokUser?.username ?: "U").take(1).uppercase(),
                                color = PotokTheme.colors.textAccent,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = authManager.potokUser?.username ?: "Пользователь",
                                color = PotokTheme.colors.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when (authManager.syncStrategy) {
                                    "trakt" -> "Синхронизация Trakt.tv"
                                    "server" -> "Синхронизация с сервером Potok"
                                    "localDevice" -> "Локальное сохранение"
                                    else -> "Синхронизация выключена"
                                },
                                color = PotokTheme.colors.textSecondary,
                                fontSize = 13.sp
                            )
                        }

                        var isLogoutFocused by remember { mutableStateOf(false) }
                        Button(
                            onClick = {
                                authManager.clear()
                                apiClient.potokToken = null
                                apiClient.traktToken = null
                                traktProfile = null
                                deviceCode = null
                            },
                            colors = ButtonDefaults.colors(
                                containerColor = if (isLogoutFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh,
                                contentColor = if (isLogoutFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                            ),
                            modifier = Modifier
                                .onFocusChanged { isLogoutFocused = it.isFocused }
                                .height(38.dp),
                            shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            Text("Выйти", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Options list
                    Text("Режим синхронизации", color = PotokTheme.colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        StrategyOptionItem(
                            title = "Отключено",
                            description = "Прогресс не будет сохраняться",
                            iconName = "cloud-off",
                            isSelected = authManager.syncStrategy == "none",
                            onClick = { selectStrategy("none") }
                        )
                        StrategyOptionItem(
                            title = "Локальное устройство",
                            description = "Прогресс пишется в кэш этого ТВ",
                            iconName = "tv",
                            isSelected = authManager.syncStrategy == "localDevice",
                            onClick = { selectStrategy("localDevice") }
                        )
                        StrategyOptionItem(
                            title = "Сервер Potok",
                            description = "Синхронизация с вашей копией Potok",
                            iconName = "server",
                            isSelected = authManager.syncStrategy == "server",
                            onClick = { selectStrategy("server") }
                        )
                        StrategyOptionItem(
                            title = "Облако Trakt.tv",
                            description = "Облачный бэкап просмотров и оценок",
                            iconName = "popcorn",
                            isSelected = authManager.syncStrategy == "trakt",
                            onClick = { selectStrategy("trakt") }
                        )
                    }
                }

                // Right Column: State Details panel
                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(PotokTheme.colors.bgSurface)
                        .border(1.dp, PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (authManager.syncStrategy) {
                        "none" -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(PotokTheme.colors.textSecondary.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    LucideIcon(
                                        iconName = "cloud-off",
                                        contentDescription = null,
                                        tint = PotokTheme.colors.textSecondary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Text(
                                    text = "Синхронизация отключена",
                                    color = PotokTheme.colors.textPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Мы рекомендуем использовать 'Локальное устройство' или привязать Trakt.tv аккаунт, чтобы не терять просмотренные серии и фильмы.",
                                    color = PotokTheme.colors.textSecondary,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 22.sp
                                )
                            }
                        }
                        "localDevice" -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                SyncActiveBadge(modifier = Modifier.align(Alignment.End))
                                
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Локальный режим",
                                        color = PotokTheme.colors.textPrimary,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Все данные вашей медиатеки и история просмотров хранятся исключительно на этом устройстве. Подключение к сети не требуется.",
                                        color = PotokTheme.colors.textSecondary,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 20.sp
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(PotokTheme.colors.bgSurfaceHigh)
                                )

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    BenefitRow(
                                        iconName = "alert-triangle",
                                        color = Color(0xFF10B981),
                                        title = "Полная автономность",
                                        description = "Все данные вашей медиатеки и история просмотров хранятся локально."
                                    )
                                    BenefitRow(
                                        iconName = "lock",
                                        color = Color(0xFFFBBF24),
                                        title = "Абсолютный контроль",
                                        description = "Абсолютная приватность и безопасность без отправки вашей истории на внешние серверы."
                                    )
                                    BenefitRow(
                                        iconName = "refresh-cw",
                                        color = PotokTheme.colors.accent,
                                        title = "Мгновенный отклик",
                                        description = "Нулевая задержка сети при сохранении ваших отметок, истории и списков."
                                    )
                                }
                            }
                        }
                        "server" -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                SyncActiveBadge(color = Color(0xFFA855F7), modifier = Modifier.align(Alignment.End))
                                
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Сервер Potok",
                                        color = PotokTheme.colors.textPrimary,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Все данные вашей медиатеки, история просмотров и закладки безопасно сохраняются на вашем личном сервере Potok.",
                                        color = PotokTheme.colors.textSecondary,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 20.sp
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(PotokTheme.colors.bgSurfaceHigh)
                                )

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    BenefitRow(
                                        iconName = "server",
                                        color = Color(0xFFA855F7),
                                        title = "Централизованное хранение",
                                        description = "История и списки синхронизируются между всеми вашими клиентами через ваш сервер."
                                    )
                                    BenefitRow(
                                        iconName = "lock",
                                        color = Color(0xFF10B981),
                                        title = "Полный контроль",
                                        description = "Ваши данные хранятся на вашей собственной базе данных PostgreSQL."
                                    )
                                    BenefitRow(
                                        iconName = "user",
                                        color = Color(0xFFFBBF24),
                                        title = "Многопользовательский режим",
                                        description = "Поддержка раздельных учетных записей с изолированной историей и настройками."
                                    )
                                }
                            }
                        }
                        "trakt" -> {
                            if (authManager.traktToken != null) {
                                if (loadingTrakt) {
                                    PremiumLoader(color = PotokTheme.colors.accent)
                                } else if (traktProfile != null) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        // Profile Row
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                if (traktProfile!!.avatarUrl != null) {
                                                    AsyncImage(
                                                        model = ImageRequest.Builder(LocalContext.current)
                                                            .data(traktProfile!!.avatarUrl)
                                                            .crossfade(true)
                                                            .build(),
                                                        contentDescription = "Trakt Avatar",
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(CircleShape)
                                                            .border(1.5.dp, PotokTheme.colors.accent, CircleShape),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(CircleShape)
                                                            .background(PotokTheme.colors.accent),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = traktProfile!!.username.take(1).uppercase(),
                                                            color = PotokTheme.colors.textAccent,
                                                            fontSize = 18.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                
                                                Column {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = traktProfile!!.name ?: traktProfile!!.username,
                                                            color = PotokTheme.colors.textPrimary,
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        if (traktProfile!!.isVip) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(4.dp))
                                                                    .background(PotokTheme.colors.warning)
                                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                                            ) {
                                                                Text("VIP", color = PotokTheme.colors.bgWindow, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                                            }
                                                        }
                                                    }
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(6.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(0xFF10B981))
                                                        )
                                                        Text(
                                                            text = "Подключено • @${traktProfile!!.username}",
                                                            color = PotokTheme.colors.textSecondary,
                                                            fontSize = 11.sp
                                                        )
                                                    }
                                                }
                                            }

                                            var isDisconnectFocused by remember { mutableStateOf(false) }
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        try {
                                                            apiClient.traktLogout()
                                                        } catch (e: Exception) {
                                                            // ignore
                                                        }
                                                        authManager.traktToken = null
                                                        apiClient.traktToken = null
                                                        traktProfile = null
                                                    }
                                                },
                                                colors = ButtonDefaults.colors(
                                                    containerColor = if (isDisconnectFocused) PotokTheme.colors.error else PotokTheme.colors.error.copy(alpha = 0.12f),
                                                    contentColor = if (isDisconnectFocused) PotokTheme.colors.textAccent else PotokTheme.colors.error
                                                ),
                                                shape = ButtonDefaults.shape(shape = RoundedCornerShape(6.dp)),
                                                modifier = Modifier
                                                    .onFocusChanged { isDisconnectFocused = it.isFocused }
                                                    .height(32.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp)
                                            ) {
                                                Text("Отключить", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(1.dp)
                                                .background(PotokTheme.colors.bgSurfaceHigh)
                                        )

                                        // Stats Grid
                                        val formatMinutes = { minutes: Int ->
                                            val days = minutes / 1440
                                            val hours = (minutes % 1440) / 60
                                            if (days > 0) "${days}д ${hours}ч" else "${hours}ч"
                                        }

                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                StatCard(
                                                    iconName = "film",
                                                    color = PotokTheme.colors.accent,
                                                    value = traktProfile!!.moviesWatched.toString(),
                                                    label = "Фильмов просмотрено",
                                                    modifier = Modifier.weight(1f)
                                                )
                                                StatCard(
                                                    iconName = "tv",
                                                    color = PotokTheme.colors.accent,
                                                    value = traktProfile!!.episodesWatched.toString(),
                                                    label = "Эпизодов просмотрено",
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                StatCard(
                                                    iconName = "clock",
                                                    color = Color(0xFF10B981),
                                                    value = formatMinutes(traktProfile!!.totalWatchMinutes),
                                                    label = "Время просмотра",
                                                    modifier = Modifier.weight(1f)
                                                )
                                                StatCard(
                                                    iconName = "award",
                                                    color = Color(0xFFFBBF24),
                                                    value = traktProfile!!.ratingsCount.toString(),
                                                    label = "Выставлено оценок",
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    // Error state
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Text("Не удалось загрузить данные профиля", color = PotokTheme.colors.textSecondary, fontSize = 16.sp)
                                        
                                        var isRetryFocused by remember { mutableStateOf(false) }
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    loadingTrakt = true
                                                    try {
                                                        traktProfile = apiClient.fetchTraktProfile()
                                                    } catch (e: Exception) {
                                                        traktProfile = null
                                                    } finally {
                                                        loadingTrakt = false
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.colors(
                                                containerColor = if (isRetryFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh,
                                                contentColor = if (isRetryFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                                            ),
                                            modifier = Modifier.onFocusChanged { isRetryFocused = it.isFocused }
                                        ) {
                                            Text("Повторить")
                                        }
                                    }
                                }
                            } else if (deviceCode != null) {
                                // Device Auth Code Screen
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(20.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Подключение к Trakt.tv", color = PotokTheme.colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    
                                    Text(
                                        text = "1. На телефоне или компьютере перейдите по адресу:",
                                        color = PotokTheme.colors.textSecondary,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    
                                    Text(
                                        text = "trakt.tv/activate",
                                        color = PotokTheme.colors.accent,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        text = "2. Введите следующий код подтверждения:",
                                        color = PotokTheme.colors.textSecondary,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center
                                    )

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(PotokTheme.colors.bgWindow)
                                            .border(1.dp, PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(12.dp))
                                            .padding(horizontal = 24.dp, vertical = 14.dp)
                                    ) {
                                        Text(
                                            text = deviceCode!!.user_code,
                                            color = PotokTheme.colors.textPrimary,
                                            fontSize = 32.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 2.sp
                                        )
                                    }

                                    Text(
                                        text = "Код действителен еще $secondsRemaining сек. Ожидание авторизации...",
                                        color = PotokTheme.colors.textSecondary,
                                        fontSize = 12.sp
                                    )

                                    var isCancelCodeFocused by remember { mutableStateOf(false) }
                                    Button(
                                        onClick = { deviceCode = null },
                                        colors = ButtonDefaults.colors(
                                            containerColor = if (isCancelCodeFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh,
                                            contentColor = if (isCancelCodeFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                                        ),
                                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                                        modifier = Modifier
                                            .height(44.dp)
                                            .onFocusChanged { isCancelCodeFocused = it.isFocused }
                                    ) {
                                        Text("Отмена", fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                // Default Connect Screen
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFBBF24).copy(alpha = 0.12f))
                                            .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.2f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        LucideIcon(
                                            iconName = "popcorn",
                                            contentDescription = null,
                                            tint = Color(0xFFFBBF24),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    
                                    Text(
                                        text = "Синхронизация с Trakt.tv",
                                        color = PotokTheme.colors.textPrimary,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    
                                    Text(
                                        text = "Подключите свой аккаунт для автоматического учета истории просмотров, синхронизации прогресса воспроизведения и ваших личных оценок.",
                                        color = PotokTheme.colors.textSecondary,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 20.sp
                                    )

                                    var isConnectFocused by remember { mutableStateOf(false) }
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                isLoading = true
                                                try {
                                                    val res = apiClient.getTraktDeviceCode()
                                                    deviceCode = res
                                                } catch (e: Exception) {
                                                    errorMessage = "Не удалось запросить код авторизации"
                                                } finally {
                                                    isLoading = false
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.colors(
                                            containerColor = if (isConnectFocused) PotokTheme.colors.accent else PotokTheme.colors.accent.copy(alpha = 0.3f),
                                            contentColor = if (isConnectFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                                        ),
                                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .onFocusChanged { isConnectFocused = it.isFocused }
                                    ) {
                                        Text("Подключить аккаунт", fontWeight = FontWeight.Bold)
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
fun StrategyOptionItem(
    title: String,
    description: String,
    iconName: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.accent
            isSelected -> PotokTheme.colors.accent.copy(alpha = 0.6f)
            else -> PotokTheme.colors.textPrimary.copy(alpha = 0.08f)
        },
        animationSpec = tween(durationMillis = 85)
    )
    val backgroundColor by animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.bgSurfaceHigh else PotokTheme.colors.bgSurface,
        animationSpec = tween(durationMillis = 85)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    if (isSelected) PotokTheme.colors.accent.copy(alpha = 0.15f)
                    else PotokTheme.colors.bgSurfaceHigh
                ),
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(
                iconName = iconName,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (isSelected) PotokTheme.colors.accent else PotokTheme.colors.textSecondary
            )
        }
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                color = PotokTheme.colors.textSecondary,
                fontSize = 11.sp
            )
        }

        RadioButton(
            selected = isSelected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = PotokTheme.colors.accent,
                unselectedColor = PotokTheme.colors.textTertiary
            ),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun SyncActiveBadge(
    color: Color = Color(0xFF10B981),
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.08f))
            .border(1.dp, color.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LucideIcon(
            iconName = "check",
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = color
        )
        Text(
            text = "СИНХРОНИЗАЦИЯ АКТИВНА",
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun BenefitRow(
    iconName: String,
    color: Color,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.12f))
                .border(1.dp, color.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(
                iconName = iconName,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = color
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = PotokTheme.colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                color = PotokTheme.colors.textSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
fun StatCard(
    iconName: String,
    color: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(PotokTheme.colors.bgSurface)
            .border(1.dp, PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(16.dp))
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(color.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            LucideIcon(
                iconName = iconName,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = color
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                color = PotokTheme.colors.textSecondary,
                fontSize = 11.sp
            )
            Text(
                text = value,
                color = PotokTheme.colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
