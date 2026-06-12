package potok.media.andoid.tv

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import potok.media.andoid.AuthManager
import potok.media.andoid.network.ApiClient
import potok.media.andoid.network.HomeRow
import potok.media.andoid.network.MediaCard
import potok.media.andoid.network.SearchState
import potok.media.andoid.plugins.PluginManager
import potok.media.andoid.plugins.getString
import potok.media.andoid.tv.theme.PotokTheme
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class DashboardTab {
    Home, Search, Profile, Settings
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvDashboardScreen(
    homeRows: List<HomeRow>,
    heroMovies: List<MediaCard>,
    searchQuery: String,
    searchResultsState: SearchState,
    onSearchQueryChange: (String) -> Unit,
    onMediaClick: (MediaCard) -> Unit,
    onMoreClick: (categoryId: String, categoryTitle: String) -> Unit,
    apiClient: ApiClient,
    authManager: AuthManager,
    pluginManager: PluginManager,
    onManagePluginsClick: () -> Unit,
    onThemeChange: (String) -> Unit,
    onLibraryClick: (categoryId: String, categoryTitle: String) -> Unit
) {
    var activeTab by remember { mutableStateOf(DashboardTab.Home) }
    var isSidebarFocused by remember { mutableStateOf(false) }
    var hasRequestedInitialFocus by remember { mutableStateOf(false) }

    val sidebarWidth by animateDpAsState(
        targetValue = if (isSidebarFocused) {
            val maxLen = run {
                val defaultLabels = listOf(
                    "Профиль", "Главная", "Продолжить", "Расписание", 
                    "Запланировано", "Избранное", "История", "Настройки"
                )
                val slotLabels = listOf("sidebar-menu-home", "sidebar-menu-library", "sidebar-menu").flatMap { slotName ->
                    pluginManager.activeSlots[slotName]?.map { contribution ->
                        contribution.label ?: contribution.layout.props.getString("text", "")
                    } ?: emptyList()
                }
                (defaultLabels + slotLabels).maxOfOrNull { label ->
                    if (label.length > 20) 20 else label.length
                } ?: 13
            }
            val calculated = 52.dp + (maxLen * 7.5f).dp
            calculated.coerceAtLeast(150.dp)
        } else {
            54.dp
        },
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
    )

    val homeFocusRequester = remember { FocusRequester() }
    val searchFocusRequester = remember { FocusRequester() }
    val profileFocusRequester = remember { FocusRequester() }
    val settingsFocusRequester = remember { FocusRequester() }

    val homeContentFocusRequester = remember { FocusRequester() }
    val searchContentFocusRequester = remember { FocusRequester() }
    val profileContentFocusRequester = remember { FocusRequester() }
    val settingsContentFocusRequester = remember { FocusRequester() }

    LaunchedEffect(activeTab) {
        kotlinx.coroutines.delay(50)
        try {
            when (activeTab) {
                DashboardTab.Home -> homeContentFocusRequester.requestFocus()
                DashboardTab.Search -> searchContentFocusRequester.requestFocus()
                DashboardTab.Profile -> profileContentFocusRequester.requestFocus()
                DashboardTab.Settings -> settingsContentFocusRequester.requestFocus()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(PotokTheme.colors.bgWindow)
    ) {
        TvDashboardSidebar(
            activeTab = activeTab,
            isSidebarFocused = isSidebarFocused,
            sidebarWidth = sidebarWidth,
            authManager = authManager,
            pluginManager = pluginManager,
            onFocusChanged = { isSidebarFocused = it },
            onTabSelected = { tab ->
                activeTab = tab
                when (tab) {
                    DashboardTab.Home -> {
                        try { homeContentFocusRequester.requestFocus() } catch (e: Exception) {}
                    }
                    DashboardTab.Search -> {
                        try { searchContentFocusRequester.requestFocus() } catch (e: Exception) {}
                    }
                    DashboardTab.Profile -> {
                        try { profileContentFocusRequester.requestFocus() } catch (e: Exception) {}
                    }
                    DashboardTab.Settings -> {
                        try { settingsContentFocusRequester.requestFocus() } catch (e: Exception) {}
                    }
                }
            },
            onLibraryClick = onLibraryClick,
            homeFocusRequester = homeFocusRequester,
            searchFocusRequester = searchFocusRequester,
            profileFocusRequester = profileFocusRequester,
            settingsFocusRequester = settingsFocusRequester
        )

        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            Crossfade(
                targetState = activeTab,
                animationSpec = tween(durationMillis = 85),
                label = "DashboardTabCrossfade"
            ) { tab ->
                when (tab) {
                    DashboardTab.Home -> {
                        TvHomeTab(
                            homeRows = homeRows,
                            heroMovies = heroMovies,
                            hasRequestedInitialFocus = hasRequestedInitialFocus,
                            onFocusRequested = { hasRequestedInitialFocus = true },
                            onMediaClick = onMediaClick,
                            onMoreClick = onMoreClick,
                            modifier = Modifier.focusRequester(homeContentFocusRequester)
                        )
                    }
                    DashboardTab.Search -> {
                        TvSearchTab(
                            searchQuery = searchQuery,
                            searchResultsState = searchResultsState,
                            onSearchQueryChange = onSearchQueryChange,
                            onMediaClick = onMediaClick,
                            modifier = Modifier.focusRequester(searchContentFocusRequester)
                        )
                    }
                    DashboardTab.Profile -> {
                        ProfileScreen(
                            apiClient = apiClient,
                            authManager = authManager,
                            modifier = Modifier.fillMaxSize().focusRequester(profileContentFocusRequester)
                        )
                    }
                    DashboardTab.Settings -> {
                        TvSettingsTabScreen(
                            apiClient = apiClient,
                            authManager = authManager,
                            pluginManager = pluginManager,
                            onManagePluginsClick = onManagePluginsClick,
                            onThemeChange = onThemeChange,
                            onNavigateHome = { activeTab = DashboardTab.Home },
                            modifier = Modifier.focusRequester(settingsContentFocusRequester)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvDashboardSidebar(
    activeTab: DashboardTab,
    isSidebarFocused: Boolean,
    sidebarWidth: Dp,
    authManager: AuthManager,
    pluginManager: PluginManager,
    onFocusChanged: (Boolean) -> Unit,
    onTabSelected: (DashboardTab) -> Unit,
    onLibraryClick: (categoryId: String, categoryTitle: String) -> Unit,
    homeFocusRequester: FocusRequester,
    searchFocusRequester: FocusRequester,
    profileFocusRequester: FocusRequester,
    settingsFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val libraryHeaderAlpha by animateFloatAsState(
        targetValue = if (isSidebarFocused) 1f else 0f,
        animationSpec = tween(durationMillis = 150)
    )

    LaunchedEffect(isSidebarFocused) {
        if (isSidebarFocused) {
            try {
                when (activeTab) {
                    DashboardTab.Home -> homeFocusRequester.requestFocus()
                    DashboardTab.Search -> searchFocusRequester.requestFocus()
                    DashboardTab.Profile -> profileFocusRequester.requestFocus()
                    DashboardTab.Settings -> settingsFocusRequester.requestFocus()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(sidebarWidth)
            .background(PotokTheme.colors.bgSidebar)
            .focusGroup()
            .focusProperties {
                enter = { focusDirection ->
                    if (focusDirection == FocusDirection.Left || focusDirection == FocusDirection.Enter) {
                        when (activeTab) {
                            DashboardTab.Home -> homeFocusRequester
                            DashboardTab.Search -> searchFocusRequester
                            DashboardTab.Profile -> profileFocusRequester
                            DashboardTab.Settings -> settingsFocusRequester
                        }
                    } else {
                        FocusRequester.Cancel
                    }
                }
            }
            .onFocusChanged { state -> onFocusChanged(state.hasFocus) }
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // App Logo
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            contentAlignment = if (isSidebarFocused) Alignment.CenterStart else Alignment.Center
        ) {
            if (isSidebarFocused) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF0D131F))
                    ) {
                        LucideIcon(
                            iconName = "play",
                            contentDescription = null,
                            tint = Color(0xFF38E5FF),
                            modifier = Modifier.size(16.dp).align(Alignment.Center)
                        )
                    }
                    Text(
                        text = "Potok",
                        color = PotokTheme.colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0D131F))
                ) {
                    LucideIcon(
                        iconName = "play",
                        contentDescription = null,
                        tint = Color(0xFF38E5FF),
                        modifier = Modifier.size(18.dp).align(Alignment.Center)
                    )
                }
            }
        }

        SidebarSearchBox(
            isExpanded = isSidebarFocused,
            isSelected = activeTab == DashboardTab.Search,
            onClick = { onTabSelected(DashboardTab.Search) },
            modifier = Modifier.focusRequester(searchFocusRequester)
        )

        Spacer(modifier = Modifier.height(4.dp))

        SidebarItem(
            iconName = "profile",
            label = "Профиль",
            isSelected = activeTab == DashboardTab.Profile,
            isExpanded = isSidebarFocused,
            onClick = { onTabSelected(DashboardTab.Profile) },
            modifier = Modifier.focusRequester(profileFocusRequester)
        )
        SidebarItem(
            iconName = "home",
            label = "Главная",
            isSelected = activeTab == DashboardTab.Home,
            isExpanded = isSidebarFocused,
            onClick = { onTabSelected(DashboardTab.Home) },
            modifier = Modifier.focusRequester(homeFocusRequester)
        )

        potok.media.andoid.plugins.ExtensionSlotHost(
            slotName = "sidebar-menu-home",
            pluginManager = pluginManager,
            props = kotlinx.serialization.json.buildJsonObject {
                put("isCollapsed", !isSidebarFocused)
            }
        )

        if (isSidebarFocused) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "МЕДИАТЕКА",
                color = PotokTheme.colors.textTertiary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .align(Alignment.Start)
                    .padding(horizontal = 8.dp)
                    .graphicsLayer { alpha = libraryHeaderAlpha }
            )
            Spacer(modifier = Modifier.height(2.dp))
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }

        SidebarItem(
            iconName = "play",
            label = "Продолжить",
            isSelected = false,
            isExpanded = isSidebarFocused,
            onClick = { onLibraryClick("continue", "Продолжить просмотр") }
        )
        SidebarItem(
            iconName = "calendar",
            label = "Расписание",
            isSelected = false,
            isExpanded = isSidebarFocused,
            onClick = { onLibraryClick("schedule", "Расписание") }
        )
        SidebarItem(
            iconName = "planned",
            label = "Запланировано",
            isSelected = false,
            isExpanded = isSidebarFocused,
            onClick = { onLibraryClick("watchlist", "Запланировано") }
        )
        SidebarItem(
            iconName = "favorites",
            label = "Избранное",
            isSelected = false,
            isExpanded = isSidebarFocused,
            onClick = { onLibraryClick("favorites", "Избранное") }
        )
        SidebarItem(
            iconName = "clock",
            label = "История",
            isSelected = false,
            isExpanded = isSidebarFocused,
            onClick = { onLibraryClick("history", "История") }
        )

        potok.media.andoid.plugins.ExtensionSlotHost(
            slotName = "sidebar-menu-library",
            pluginManager = pluginManager,
            props = kotlinx.serialization.json.buildJsonObject {
                put("isCollapsed", !isSidebarFocused)
            }
        )

        potok.media.andoid.plugins.ExtensionSlotHost(
            slotName = "sidebar-menu",
            pluginManager = pluginManager,
            props = kotlinx.serialization.json.buildJsonObject {
                put("isCollapsed", !isSidebarFocused)
            }
        )

        Spacer(modifier = Modifier.weight(1f))

        SidebarItem(
            iconName = "settings",
            label = "Настройки",
            isSelected = activeTab == DashboardTab.Settings,
            isExpanded = isSidebarFocused,
            onClick = { onTabSelected(DashboardTab.Settings) },
            modifier = Modifier.focusRequester(settingsFocusRequester)
        )
    }
}
