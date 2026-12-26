package jp.co.studio.kaka.ui.musiclist

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.co.studio.kaka.R
import jp.co.studio.kaka.domain.model.DownloadState
import jp.co.studio.kaka.domain.model.Music
import jp.co.studio.kaka.ui.components.DownloadStateIcon
import jp.co.studio.kaka.ui.components.EmptyState
import jp.co.studio.kaka.ui.components.ErrorState
import jp.co.studio.kaka.ui.components.HeaderAction
import jp.co.studio.kaka.ui.components.LoadingState
import jp.co.studio.kaka.ui.components.MusicRow
import jp.co.studio.kaka.ui.components.PageHeader
import jp.co.studio.kaka.ui.player.PlayerViewModel
import jp.co.studio.kaka.ui.playlist.ExtraAction
import jp.co.studio.kaka.ui.playlist.LocalMusicActions
import jp.co.studio.kaka.ui.playlist.MusicTarget
import jp.co.studio.kaka.ui.playlist.PlaylistMenu
import jp.co.studio.kaka.ui.playlist.songCount

@Composable
fun MusicListScreen(
    onBackClick: () -> Unit,
    viewModel: MusicListViewModel = hiltViewModel(),
    playerViewModel: PlayerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val musicActions = LocalMusicActions.current
    val context = LocalContext.current
    val removeText = stringResource(R.string.playlist_remove_music)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MusicListViewModel.Event.Failed ->
                    Toast.makeText(context, event.message.resolve(context), Toast.LENGTH_SHORT).show()
                MusicListViewModel.Event.Deleted -> onBackClick()
            }
        }
    }

    MusicListContent(
        state = uiState,
        currentMusicId = playerState.currentMusic?.id,
        isPlaying = playerState.isPlaying,
        onBackClick = onBackClick,
        onRetry = viewModel::load,
        onPlayAll = { playerViewModel.playQueue(uiState.musics, 0) },
        // 随机播放只打乱这一次的播放队列，不去改全局的随机开关
        onShuffle = { playerViewModel.playQueue(uiState.musics.shuffled(), 0) },
        onRowClick = { music -> playerViewModel.playQueue(uiState.musics, uiState.musics.indexOf(music)) },
        onMoreClick = { music ->
            // 「我喜欢」里的「取消喜欢」就是移出，不用再加一项
            val extra = if (uiState.kind == MusicListKind.PLAYLIST) {
                ExtraAction(removeText, Icons.Filled.RemoveCircleOutline) { viewModel.removeMusic(music) }
            } else {
                null
            }
            musicActions.showMenu(MusicTarget(music.id, music.title, uiState.kind.eventSource, extra))
        },
        onDownloadClick = viewModel::downloadMusic,
        onRename = viewModel::rename,
        onDelete = viewModel::delete,
    )
}

/** 无状态的歌曲列表内容：所有数据和回调都从参数进来，方便预览和截图。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MusicListContent(
    state: MusicListUiState,
    currentMusicId: Long?,
    isPlaying: Boolean,
    onBackClick: () -> Unit,
    onRetry: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onRowClick: (Music) -> Unit,
    onMoreClick: (Music) -> Unit,
    onDownloadClick: (Music) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val isCollection = state.kind.isCollection
    Scaffold(
        topBar = {
            TopAppBar(
                // 歌单的名字在下面的头部里大字显示
                title = { if (!isCollection) Text(state.title) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    if (state.kind == MusicListKind.PLAYLIST) {
                        PlaylistMenu(name = state.title, onRename = onRename, onDelete = onDelete)
                    }
                },
            )
        },
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when {
            state.isLoading -> LoadingState(modifier = modifier)
            state.errorMessage != null -> ErrorState(message = state.errorMessage.asString(), onRetry = onRetry, modifier = modifier)
            state.musics.isEmpty() && !isCollection -> EmptyState(message = stringResource(R.string.music_list_empty), modifier = modifier)
            else -> LazyColumn(modifier = modifier.fillMaxSize()) {
                if (isCollection) {
                    item { CollectionHeader(state, onPlayAll, onShuffle) }
                    if (state.musics.isEmpty()) {
                        item {
                            Box(modifier = Modifier.padding(top = 48.dp)) { EmptyState(message = stringResource(R.string.playlist_empty_message)) }
                        }
                    }
                }
                items(state.musics, key = { it.id }) { music ->
                    val downloadState = state.downloadStates[music.id] ?: DownloadState.NotDownloaded
                    MusicRow(
                        music = music,
                        onClick = { onRowClick(music) },
                        onLongClick = { onMoreClick(music) },
                        downloadState = downloadState,
                        onDownloadClick = { onDownloadClick(music) },
                        isCurrent = currentMusicId == music.id,
                        isPlaying = isPlaying,
                        // 歌单里要能移出歌曲，除了长按再摆一个看得见的「⋮」
                        trailing = if (isCollection) {
                            {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    DownloadStateIcon(state = downloadState, onClick = { onDownloadClick(music) })
                                    IconButton(onClick = { onMoreClick(music) }) {
                                        Icon(
                                            Icons.Filled.MoreVert,
                                            contentDescription = stringResource(R.string.common_more),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionHeader(state: MusicListUiState, onPlayAll: () -> Unit, onShuffle: () -> Unit) {
    val hasContent = state.musics.isNotEmpty()
    PageHeader(
        tagIcon = if (state.kind == MusicListKind.FAVORITES) Icons.Filled.Favorite else Icons.AutoMirrored.Filled.QueueMusic,
        tagText = stringResource(R.string.playlist_tag),
        title = state.title,
        subtitle = songCount(state.musics.size),
        primary = if (hasContent) HeaderAction(stringResource(R.string.common_play_all), Icons.Filled.PlayArrow, onPlayAll) else null,
        secondary = if (hasContent) HeaderAction(stringResource(R.string.common_shuffle), Icons.Filled.Shuffle, onShuffle) else null,
    )
}
