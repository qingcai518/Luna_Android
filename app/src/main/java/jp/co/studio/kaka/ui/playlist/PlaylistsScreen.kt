package jp.co.studio.kaka.ui.playlist

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.co.studio.kaka.R
import jp.co.studio.kaka.domain.FavoriteState
import jp.co.studio.kaka.domain.model.Playlist
import jp.co.studio.kaka.ui.components.SongRowSkeleton

@Composable
fun PlaylistsScreen(
    onBackClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    viewModel: PlaylistsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var creating by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) { viewModel.observe() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is PlaylistsViewModel.Event.Failed) {
                Toast.makeText(context, event.message.resolve(context), Toast.LENGTH_SHORT).show()
            }
        }
    }

    PlaylistsContent(
        state = uiState,
        favorites = favorites,
        onBackClick = onBackClick,
        onFavoritesClick = onFavoritesClick,
        onPlaylistClick = onPlaylistClick,
        onCreateClick = { creating = true },
        onRename = viewModel::rename,
        onDelete = viewModel::delete,
        onRetry = viewModel::load,
    )
    if (creating) PlaylistNameDialog(current = null, onDone = { viewModel.create(it) }, onDismiss = { creating = false })
}

/** 无状态的歌单页内容：所有数据和回调都从参数进来，方便预览和截图。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistsContent(
    state: PlaylistsUiState,
    favorites: FavoriteState,
    onBackClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onCreateClick: () -> Unit,
    onRename: (Playlist, String) -> Unit,
    onDelete: (Playlist) -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.playlist_title)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            item { FavoritesRow(favorites, onClick = onFavoritesClick) }
            items(state.playlists, key = { it.id }) { playlist ->
                PlaylistRow(
                    playlist = playlist,
                    onClick = { onPlaylistClick(playlist) },
                    trailing = {
                        PlaylistMenu(name = playlist.name, onRename = { onRename(playlist, it) }, onDelete = { onDelete(playlist) })
                    },
                )
            }
            item { PlaylistsStatus(state, onRetry) }
            item { CreateRow(onCreateClick) }
        }
    }
}

@Composable
internal fun FavoritesRow(favorites: FavoriteState, onClick: () -> Unit) {
    PlaylistRow(
        icon = Icons.Filled.Favorite,
        title = stringResource(R.string.playlist_favorites),
        // 数量还没取到时不显示，免得先闪一下「0 首」
        detail = if (favorites.isLoaded) songCount(favorites.ids.size) else null,
        onClick = onClick,
    )
}

@Composable
internal fun CreateRow(onClick: () -> Unit) {
    PlaylistRow(icon = Icons.Filled.Add, title = stringResource(R.string.playlist_create), detail = null, onClick = onClick)
}

/** 还没有歌单可显示时的加载中 / 失败重试；已经有内容时重新加载不打扰。 */
@Composable
internal fun PlaylistsStatus(state: PlaylistsUiState, onRetry: () -> Unit) {
    if (state.playlists.isNotEmpty()) return
    if (state.isLoading) {
        SongRowSkeleton()
    } else if (state.errorMessage != null) {
        PlaylistRow(
            icon = Icons.Filled.Refresh,
            title = stringResource(R.string.common_retry),
            detail = state.errorMessage.asString(),
            onClick = onRetry,
        )
    }
}
