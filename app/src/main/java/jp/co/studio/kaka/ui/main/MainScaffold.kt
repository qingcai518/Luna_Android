package jp.co.studio.kaka.ui.main

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import jp.co.studio.kaka.R
import jp.co.studio.kaka.ui.navigation.MainNavHost
import jp.co.studio.kaka.ui.navigation.MainRoutes
import jp.co.studio.kaka.ui.player.FullPlayerScreen
import jp.co.studio.kaka.ui.player.MiniPlayerBar
import jp.co.studio.kaka.ui.player.PlayerViewModel
import jp.co.studio.kaka.ui.playlist.LocalMusicActions
import jp.co.studio.kaka.ui.playlist.MusicActions
import jp.co.studio.kaka.ui.playlist.MusicActionsHost

enum class MainTab(@StringRes val labelRes: Int, val icon: ImageVector, val route: String) {
    HOME(R.string.nav_home, Icons.Filled.Home, MainRoutes.HOME),
    SEARCH(R.string.nav_search, Icons.Filled.Search, MainRoutes.SEARCH),
    DOWNLOADED(R.string.nav_downloaded, Icons.Filled.CloudDownload, MainRoutes.DOWNLOADED),
    RECOMMEND(R.string.nav_recommend, Icons.Filled.Star, MainRoutes.RECOMMEND),
    PROFILE(R.string.nav_profile, Icons.Filled.Person, MainRoutes.PROFILE),
}

/**
 * 5-tab shell + persistent MiniPlayer, matching the iOS TabBar layout. A single NavController
 * shared with MainNavHost implements the standard bottom-nav pattern (popUpTo start destination
 * with saveState, launchSingleTop, restoreState) so each tab keeps its own back stack (e.g. a
 * MusicList pushed from Home doesn't leak into Search's stack). Tapping the MiniPlayer opens
 * FullPlayerScreen as a near-fullscreen modal sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(
    playerViewModel: PlayerViewModel = hiltViewModel(),
    openPlayerRequested: Boolean = false,
    onOpenPlayerHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val musicActions = remember { MusicActions() }
    var showFullPlayer by rememberSaveable { mutableStateOf(false) }
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route

    RequestNotificationPermissionIfNeeded()

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            MainTab.entries.forEach { tab ->
                item(
                    icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                    label = { Text(stringResource(tab.labelRes)) },
                    selected = tab.route == currentRoute,
                    onClick = {
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                CompositionLocalProvider(LocalMusicActions provides musicActions) {
                    MainNavHost(navController = navController)
                }
            }
            playerState.currentMusic?.let { music ->
                MiniPlayerBar(
                    music = music,
                    isPlaying = playerState.isPlaying,
                    progress = if (playerState.durationMs > 0) playerState.positionMs.toFloat() / playerState.durationMs else 0f,
                    onPlayPauseClick = playerViewModel::playPause,
                    onNextClick = playerViewModel::skipNext,
                    onBarClick = { showFullPlayer = true },
                )
            }
        }
    }

    // 从小组件点进来：有歌就打开播放页，没有（例如进程被杀后重新启动）就回首页。
    // 放在 NavigationSuiteScaffold 后面，保证执行时导航图已经设置好。
    LaunchedEffect(openPlayerRequested) {
        if (!openPlayerRequested) return@LaunchedEffect
        if (playerViewModel.uiState.value.currentMusic != null) {
            showFullPlayer = true
        } else {
            showFullPlayer = false
            navController.popBackStack(MainRoutes.HOME, inclusive = false)
        }
        onOpenPlayerHandled()
    }

    if (showFullPlayer) {
        // 默认会先只展开半屏，标题以下的歌词和控制区都在屏幕外；直接展开到内容高度。
        ModalBottomSheet(
            onDismissRequest = { showFullPlayer = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
                CompositionLocalProvider(LocalMusicActions provides musicActions) { FullPlayerScreen() }
            }
        }
    }

    MusicActionsHost(musicActions)
}

@Composable
private fun RequestNotificationPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
