package com.sonu.dd

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sonu.dd.core.download.DownloadManager
import com.sonu.dd.core.ui.components.DDBottomNavBar
import com.sonu.dd.core.ui.navigation.BottomNavTab
import com.sonu.dd.core.ui.theme.DDAppTheme
import com.sonu.dd.core.util.userMessage
import com.sonu.dd.feature.download.ui.ActiveDownloadsScreen
import com.sonu.dd.feature.library.ui.LibraryScreen
import com.sonu.dd.feature.search.ui.SearchResultsScreen
import com.sonu.dd.feature.search.ui.SearchScreen
import com.sonu.dd.feature.settings.ui.SettingsScreen
import com.sonu.dd.feature.settings.ui.SettingsViewModel
import com.sonu.dd.feature.splash.SplashScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.net.URLDecoder
import java.net.URLEncoder
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_DOWNLOADS = "open_downloads"
    }

    @Inject lateinit var downloadManager: DownloadManager

    /** Bumped whenever something outside the UI wants the Downloads tab shown. */
    private val openDownloadsRequest = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val settingsVm: SettingsViewModel = hiltViewModel()
            val settings by settingsVm.uiState.collectAsStateWithLifecycle()
            val openDownloads by openDownloadsRequest.collectAsStateWithLifecycle()

            DDAppTheme(theme = settings.theme, followSystem = settings.followSystem) {
                DDApp(
                    openDownloadsRequest = openDownloads,
                    skipSplash = openDownloads > 0,
                    onAddLink = { link -> addLink(link) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun addLink(link: String) {
        lifecycleScope.launch {
            val name = Regex("[?&]dn=([^&]+)").find(link)?.groupValues?.get(1)
                ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() } ?: "Torrent"
            downloadManager.add(link, name)
                .onSuccess { openDownloadsRequest.value++ }
                .onFailure { Toast.makeText(this@MainActivity, "Couldn't add torrent: ${it.userMessage()}", Toast.LENGTH_LONG).show() }
        }
    }

    /** Magnet links and .torrent files opened from a browser / file manager start downloading right away. */
    private fun handleIntent(intent: Intent?) {
        intent ?: return
        if (intent.getBooleanExtra(EXTRA_OPEN_DOWNLOADS, false)) {
            openDownloadsRequest.value++
            return
        }
        if (intent.action != Intent.ACTION_VIEW) return
        val data = intent.data ?: return
        when {
            data.scheme.equals("magnet", true) || data.scheme.equals("http", true) || data.scheme.equals("https", true) ->
                addLink(data.toString())
            else -> lifecycleScope.launch {
                downloadManager.addTorrentFile(data)
                    .onSuccess { openDownloadsRequest.value++ }
                    .onFailure { Toast.makeText(this@MainActivity, "Couldn't open torrent: ${it.userMessage()}", Toast.LENGTH_LONG).show() }
            }
        }
    }
}

private const val ROUTE_SEARCH = "search"
private const val ROUTE_RESULTS = "search_results"
private const val ROUTE_DOWNLOADS = "downloads"
private const val ROUTE_LIBRARY = "library"
private const val ROUTE_SETTINGS = "settings"

@Composable
fun DDApp(openDownloadsRequest: Int = 0, skipSplash: Boolean = false, onAddLink: (String) -> Unit = {}) {
    val navController = rememberNavController()
    var showSplash by rememberSaveable { mutableStateOf(!skipSplash) }

    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route.orEmpty()
    val selectedTab = when (currentRoute) {
        ROUTE_DOWNLOADS -> BottomNavTab.DOWNLOADS
        ROUTE_LIBRARY -> BottomNavTab.LIBRARY
        ROUTE_SETTINGS -> BottomNavTab.SETTINGS
        else -> BottomNavTab.SEARCH
    }

    // Android 13+: notifications are needed for the progress bar and "download complete".
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    LaunchedEffect(openDownloadsRequest) {
        if (openDownloadsRequest > 0) {
            showSplash = false
            navController.navigateToTab(ROUTE_DOWNLOADS)
        }
    }

    val showBottomBar = !showSplash && !currentRoute.startsWith(ROUTE_RESULTS)

    AnimatedContent(
        targetState = showSplash,
        transitionSpec = { fadeIn(tween(350)) + scaleIn(tween(350), initialScale = 1.04f) togetherWith fadeOut(tween(250)) },
        label = "splash",
    ) { splash ->
        if (splash) {
            SplashScreen { showSplash = false }
        } else {
            Box(Modifier.fillMaxSize()) {
                NavHost(navController = navController, startDestination = ROUTE_SEARCH) {
                    composable(ROUTE_SEARCH) {
                        SearchScreen(
                            onSearch = { query ->
                                if (query.isNotBlank()) {
                                    navController.navigate("$ROUTE_RESULTS/${URLEncoder.encode(query.trim(), "UTF-8")}")
                                }
                            },
                            onAddLink = onAddLink,
                        )
                    }
                    composable(
                        "$ROUTE_RESULTS/{query}",
                        arguments = listOf(navArgument("query") { type = NavType.StringType }),
                    ) { entry ->
                        val raw = entry.arguments?.getString("query").orEmpty()
                        val query = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
                        SearchResultsScreen(
                            query = query,
                            onBack = { navController.popBackStack() },
                            onOpenDownloads = { navController.navigateToTab(ROUTE_DOWNLOADS) },
                        )
                    }
                    composable(ROUTE_DOWNLOADS) { ActiveDownloadsScreen() }
                    composable(ROUTE_LIBRARY) { LibraryScreen() }
                    composable(ROUTE_SETTINGS) { SettingsScreen() }
                }

                if (showBottomBar) {
                    DDBottomNavBar(
                        selectedTab = selectedTab,
                        onTabSelected = { tab ->
                            navController.navigateToTab(
                                when (tab) {
                                    BottomNavTab.SEARCH -> ROUTE_SEARCH
                                    BottomNavTab.DOWNLOADS -> ROUTE_DOWNLOADS
                                    BottomNavTab.LIBRARY -> ROUTE_LIBRARY
                                    BottomNavTab.SETTINGS -> ROUTE_SETTINGS
                                }
                            )
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = route != ROUTE_SEARCH }
        launchSingleTop = true
        restoreState = route != ROUTE_SEARCH
    }
}
