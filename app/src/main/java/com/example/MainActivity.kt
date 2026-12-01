package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.ChannelEntity
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SourcesScreen
import com.example.ui.theme.LibreTvTheme
import com.example.ui.viewmodel.TvViewModel

private sealed class TopTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Home : TopTab("home", "Accueil", Icons.Filled.Home, Icons.Outlined.Home)
    data object Catalog : TopTab("catalog", "Chaînes", Icons.Filled.LiveTv, Icons.Outlined.LiveTv)
    data object Favorites : TopTab("favorites", "Favoris", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder)
    data object Sources : TopTab("sources", "Sources", Icons.Filled.Tune, Icons.Outlined.Tune)
}

private const val ROUTE_PLAYER = "player/{channelId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: TvViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

            LibreTvTheme(themeMode = themeMode) {
                LibreTvApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun LibreTvApp(viewModel: TvViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val totalChannelCount by viewModel.totalChannelCount.collectAsStateWithLifecycle()
    val francophoneChannels by viewModel.francophoneChannels.collectAsStateWithLifecycle()
    val recentChannels by viewModel.recentChannels.collectAsStateWithLifecycle()
    val favoriteChannels by viewModel.favoriteChannels.collectAsStateWithLifecycle()
    val filteredChannels by viewModel.filteredChannels.collectAsStateWithLifecycle()
    val categories by viewModel.categorySummaries.collectAsStateWithLifecycle()
    val selectedHomeCategory by viewModel.homeSelectedCategory.collectAsStateWithLifecycle()
    val homeCategoryChannels by viewModel.homeCategoryChannels.collectAsStateWithLifecycle()
    val countries by viewModel.countrySummaries.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val sources by viewModel.playlistSources.collectAsStateWithLifecycle()
    val epgSources by viewModel.epgSources.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val epgSyncStatus by viewModel.epgSyncStatus.collectAsStateWithLifecycle()
    val activeChannel by viewModel.activeChannel.collectAsStateWithLifecycle()
    val epgNowNextMap by viewModel.epgNowNextByChannelId.collectAsStateWithLifecycle()
    val activeChannelEpg by viewModel.activeChannelEpg.collectAsStateWithLifecycle()
    val activeChannelSchedule by viewModel.activeChannelSchedule.collectAsStateWithLifecycle()
    val currentTimeMs by viewModel.currentTimeMs.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val hideAdultContent by viewModel.hideAdultContent.collectAsStateWithLifecycle()
    val audioSyncOffsetMs by viewModel.audioSyncOffsetMs.collectAsStateWithLifecycle()
    val networkSettings by viewModel.networkSettings.collectAsStateWithLifecycle()
    val activeHttpClient by viewModel.okHttpClient.collectAsStateWithLifecycle()

    LaunchedEffect(actionMessage) {
        val msg = actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissActionMessage()
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isPlayerRoute = currentDestination?.route?.startsWith("player") == true

    val topTabs = remember {
        listOf(TopTab.Home, TopTab.Catalog, TopTab.Favorites, TopTab.Sources)
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openPlayer: (ChannelEntity) -> Unit = { channel ->
        viewModel.openChannel(channel)
        navController.navigate("player/${channel.id}") {
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp && !isPlayerRoute

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = if (isPlayerRoute) {
                WindowInsets(0)
            } else {
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isPlayerRoute && !useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = TopTab.Home.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(TopTab.Home.route) {
                        HomeScreen(
                            totalChannelCount = totalChannelCount,
                            francophoneChannels = francophoneChannels,
                            recentChannels = recentChannels,
                            categories = categories,
                            selectedHomeCategory = selectedHomeCategory,
                            homeCategoryChannels = homeCategoryChannels,
                            countries = countries,
                            syncStatus = syncStatus,
                            themeMode = themeMode,
                            epgNowNextMap = epgNowNextMap,
                            nowMs = currentTimeMs,
                            onThemeModeChange = { viewModel.setThemeMode(it) },
                            onPlayChannel = openPlayer,
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onZapRandom = {
                                viewModel.zapRandomChannel { channel ->
                                    navController.navigate("player/${channel.id}")
                                }
                            },
                            onRefreshSources = { viewModel.refreshAllSources() },
                            onOpenCatalog = { navigateToTab(TopTab.Catalog.route) },
                            onSelectHomeCategory = { viewModel.selectHomeCategory(it) },
                            onOpenCategoryInCatalog = { category ->
                                viewModel.applyCategoryAndResetSearch(category)
                                navigateToTab(TopTab.Catalog.route)
                            },
                            onSelectCountry = { country ->
                                viewModel.applyCountryAndReset(country)
                                navigateToTab(TopTab.Catalog.route)
                            },
                            onOpenSources = { navigateToTab(TopTab.Sources.route) }
                        )
                    }

                    composable(TopTab.Catalog.route) {
                        CatalogScreen(
                            channels = filteredChannels,
                            totalEnabledCount = totalChannelCount,
                            filters = filters,
                            categories = categories,
                            countries = countries,
                            epgNowNextMap = epgNowNextMap,
                            nowMs = currentTimeMs,
                            onQueryChange = { viewModel.setSearchQuery(it) },
                            onSelectCategory = { viewModel.selectCategory(it) },
                            onSelectCountry = { viewModel.selectCountry(it) },
                            onClearFilters = { viewModel.clearAllFilters() },
                            onLoadMore = { viewModel.loadMoreChannels() },
                            onPlayChannel = openPlayer,
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onRefreshSources = { viewModel.refreshAllSources() }
                        )
                    }

                    composable(TopTab.Favorites.route) {
                        FavoritesScreen(
                            favorites = favoriteChannels,
                            epgNowNextMap = epgNowNextMap,
                            nowMs = currentTimeMs,
                            onPlayChannel = openPlayer,
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onExploreChannels = { navigateToTab(TopTab.Catalog.route) }
                        )
                    }

                    composable(TopTab.Sources.route) {
                        SourcesScreen(
                            sources = sources,
                            epgSources = epgSources,
                            syncStatus = syncStatus,
                            epgSyncStatus = epgSyncStatus,
                            themeMode = themeMode,
                            hideAdultContent = hideAdultContent,
                            networkSettings = networkSettings,
                            onToggleSource = { viewModel.togglePlaylistEnabled(it) },
                            onRefreshSource = { viewModel.refreshSource(it) },
                            onRefreshAll = { viewModel.refreshAllSources() },
                            onDeleteSource = { viewModel.deleteCustomPlaylist(it) },
                            onAddPlaylist = { name, url -> viewModel.addCustomPlaylist(name, url) },
                            onAddDirectChannel = { name, url, cat, country ->
                                viewModel.addDirectChannel(name, url, cat, country) { channel ->
                                    openPlayer(channel)
                                }
                            },
                            onToggleEpgSource = { viewModel.toggleEpgSource(it) },
                            onRefreshEpgSource = { viewModel.refreshEpgSource(it) },
                            onRefreshAllEpg = { viewModel.refreshAllEpg() },
                            onDeleteEpgSource = { viewModel.deleteCustomEpgSource(it) },
                            onAddEpgSource = { name, url -> viewModel.addCustomEpgSource(name, url) },
                            onThemeModeChange = { viewModel.setThemeMode(it) },
                            onHideAdultChange = { viewModel.setHideAdultContent(it) },
                            onNetworkSettingsChange = { viewModel.updateNetworkSettings(it) }
                        )
                    }

                    composable(
                        route = ROUTE_PLAYER,
                        arguments = listOf(navArgument("channelId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val channelId = backStackEntry.arguments?.getString("channelId")
                        LaunchedEffect(channelId) {
                            if (channelId != null && activeChannel?.id != channelId) {
                                viewModel.openChannelById(channelId)
                            }
                        }

                        val zapPool = remember(filteredChannels, francophoneChannels) {
                            filteredChannels.ifEmpty { francophoneChannels }
                        }

                        PlayerScreen(
                            channel = activeChannel,
                            channelList = zapPool,
                            okHttpClient = activeHttpClient,
                            networkSettings = networkSettings,
                            audioSyncOffsetMs = audioSyncOffsetMs,
                            activeChannelEpg = activeChannelEpg,
                            activeChannelSchedule = activeChannelSchedule,
                            epgNowNextMap = epgNowNextMap,
                            nowMs = currentTimeMs,
                            onRefreshEpg = { viewModel.refreshAllEpg() },
                            onAudioSyncOffsetChange = { viewModel.setAudioSyncOffsetMs(it) },
                            onNetworkSettingsChange = { viewModel.updateNetworkSettings(it) },
                            onFindAlternativeMirrors = { ch -> viewModel.findAlternativeMirrors(ch) },
                            onSelectChannel = { next -> viewModel.openChannel(next) },
                            onPreviousChannel = {
                                viewModel.getAdjacentChannel(-1)?.let { viewModel.openChannel(it) }
                            },
                            onNextChannel = {
                                viewModel.getAdjacentChannel(+1)?.let { viewModel.openChannel(it) }
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
