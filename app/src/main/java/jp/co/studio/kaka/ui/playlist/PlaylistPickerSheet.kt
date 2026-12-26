package jp.co.studio.kaka.ui.playlist

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.co.studio.kaka.R
import jp.co.studio.kaka.domain.FavoriteState
import jp.co.studio.kaka.domain.model.Playlist

/** 「加入歌单」面板：为一首歌选歌单，也可以当场新建。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistPickerSheet(
    musicId: Long,
    onAddToFavorites: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: PlaylistsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val favoritesName = stringResource(R.string.playlist_favorites)
    val addedToFavorites = stringResource(R.string.playlist_added, favoritesName)
    var creating by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.reset()
        viewModel.observe()
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is PlaylistsViewModel.Event.Added -> event.message
                is PlaylistsViewModel.Event.Failed -> event.message
            }
            Toast.makeText(context, message.resolve(context), Toast.LENGTH_SHORT).show()
            if (event is PlaylistsViewModel.Event.Added) onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        PlaylistPickerContent(
            state = uiState,
            favorites = favorites,
            onCreateClick = { creating = true },
            onFavoritesClick = {
                onAddToFavorites()
                Toast.makeText(context, addedToFavorites, Toast.LENGTH_SHORT).show()
                onDismiss()
            },
            onPlaylistClick = { viewModel.add(it, musicId) },
            onRetry = viewModel::load,
        )
    }
    if (creating) PlaylistNameDialog(current = null, onDone = { viewModel.create(it, musicId) }, onDismiss = { creating = false })
}

@Composable
internal fun PlaylistPickerContent(
    state: PlaylistsUiState,
    favorites: FavoriteState,
    onCreateClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onRetry: () -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxWidth()) {
        item {
            Text(
                text = stringResource(R.string.playlist_add_to),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        item { CreateRow(onCreateClick) }
        item { FavoritesRow(favorites, onFavoritesClick) }
        items(state.playlists, key = { it.id }) { playlist -> PlaylistRow(playlist, onClick = { onPlaylistClick(playlist) }) }
        item { PlaylistsStatus(state, onRetry) }
    }
}
