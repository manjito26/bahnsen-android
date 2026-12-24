package com.bahnseninstitute.android.ui

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bahnseninstitute.android.AppContainer
import com.bahnseninstitute.android.ui.home.HomeScreen
import com.bahnseninstitute.android.ui.player.MiniPlayerBar
import com.bahnseninstitute.android.ui.player.NowPlayingScreen
import com.bahnseninstitute.android.ui.search.SearchScreen
import com.bahnseninstitute.android.ui.series.SeriesBrowserScreen
import com.bahnseninstitute.android.ui.series.SeriesDetailScreen
import com.bahnseninstitute.android.ui.settings.SettingsScreen
import com.bahnseninstitute.android.ui.transcript.TranscriptScreen
import com.bahnseninstitute.android.ui.update.UpdateBanner

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Outlined.Home),
    Tab("series", "Series", Icons.AutoMirrored.Outlined.LibraryBooks),
    Tab("search", "Search", Icons.Outlined.Search),
    Tab("settings", "Settings", Icons.Outlined.Settings),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BahnsenRoot(
    container: AppContainer,
    openNowPlaying: Boolean,
    onNowPlayingConsumed: () -> Unit,
) {
    val navController = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val nowPlaying by container.playerController.nowPlaying.collectAsStateWithLifecycle()
    val userMessage by container.playerController.userMessage.collectAsStateWithLifecycle()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route.orEmpty()
    val hideChrome = currentRoute.startsWith("nowPlaying") || currentRoute.startsWith("transcript")

    LaunchedEffect(userMessage) {
        val msg = userMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        container.playerController.clearMessage()
    }
    LaunchedEffect(openNowPlaying) {
        if (openNowPlaying) {
            navController.navigate("nowPlaying")
            onNowPlayingConsumed()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (!hideChrome) {
                Column {
                    UpdateBanner(updater = container.appUpdater)
                    if (nowPlaying.hasMedia) {
                        MiniPlayerBar(
                            state = nowPlaying,
                            onPlayPause = { container.playerController.playPause() },
                            onOpen = { navController.navigate("nowPlaying") },
                        )
                    }
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route ||
                                (tab.route == "series" && currentRoute.startsWith("series/"))
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding),
        ) {
            composable("home") {
                HomeScreen(
                    container = container,
                    onOpenSeries = { navController.navigate("series/${Uri.encode(it)}") },
                    onOpenNowPlaying = { navController.navigate("nowPlaying") },
                )
            }
            composable("series") {
                SeriesBrowserScreen(
                    container = container,
                    onOpenSeries = { navController.navigate("series/${Uri.encode(it)}") },
                )
            }
            composable(
                route = "series/{name}",
                arguments = listOf(navArgument("name") { type = NavType.StringType }),
            ) { entry ->
                val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
                SeriesDetailScreen(
                    seriesName = name,
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenChild = { navController.navigate("series/${Uri.encode(it)}") },
                )
            }
            composable("search") {
                SearchScreen(
                    container = container,
                    onOpenSeries = { navController.navigate("series/${Uri.encode(it)}") },
                )
            }
            composable("settings") {
                SettingsScreen(container = container)
            }
            composable("nowPlaying") {
                NowPlayingScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenTranscript = { path ->
                        navController.navigate("transcript/${Uri.encode(path)}")
                    },
                )
            }
            composable(
                route = "transcript/{path}",
                arguments = listOf(navArgument("path") { type = NavType.StringType }),
            ) { entry ->
                val path = Uri.decode(entry.arguments?.getString("path").orEmpty())
                TranscriptScreen(
                    mp3Path = path,
                    container = container,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
