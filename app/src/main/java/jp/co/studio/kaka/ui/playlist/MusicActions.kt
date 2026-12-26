package jp.co.studio.kaka.ui.playlist

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import jp.co.studio.kaka.R
import jp.co.studio.kaka.domain.FavoriteManager
import jp.co.studio.kaka.domain.FavoriteState
import jp.co.studio.kaka.domain.repository.EventRepository
import jp.co.studio.kaka.util.UiText
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 菜单里额外的一项（移出歌单、删除下载），显示成红色。 */
class ExtraAction(val text: String, val icon: ImageVector, val onClick: () -> Unit)

/** 要操作的歌。[source] 是事件上报用的来源页。 */
class MusicTarget(val musicId: Long, val title: String, val source: String, val extra: ExtraAction? = null)

/** 打开某首歌的操作菜单或「加入歌单」面板。面板由 [MusicActionsHost] 统一画，各页面只管调用。 */
@Stable
class MusicActions {
    internal var menuTarget by mutableStateOf<MusicTarget?>(null)
    internal var pickerTarget by mutableStateOf<MusicTarget?>(null)

    fun showMenu(target: MusicTarget) {
        menuTarget = target
    }

    fun showPicker(target: MusicTarget) {
        pickerTarget = target
    }
}

val LocalMusicActions = staticCompositionLocalOf { MusicActions() }

@HiltViewModel
class MusicActionsViewModel @Inject constructor(
    private val favoriteManager: FavoriteManager,
    private val eventRepository: EventRepository,
) : ViewModel() {
    val favorites: StateFlow<FavoriteState> = favoriteManager.state
    val errors: SharedFlow<UiText> = favoriteManager.errors

    fun setFavorite(musicId: Long, isFavorite: Boolean, source: String) {
        if (isFavorite == musicId in favorites.value.ids) return
        favoriteManager.setFavorite(musicId, isFavorite)
        if (isFavorite) viewModelScope.launch { eventRepository.trackLike(musicId, source) }
    }
}

/** 放在主界面最外层，且在播放页之后，面板才会盖在播放页上面。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicActionsHost(actions: MusicActions, viewModel: MusicActionsViewModel = hiltViewModel()) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.errors.collect { Toast.makeText(context, it.resolve(context), Toast.LENGTH_SHORT).show() }
    }

    actions.menuTarget?.let { target ->
        val isFavorite = target.musicId in favorites.ids
        val close = { actions.menuTarget = null }
        ModalBottomSheet(onDismissRequest = close) {
            MusicMenuContent(
                title = target.title,
                isFavorite = isFavorite,
                extra = target.extra,
                onFavoriteClick = {
                    close()
                    viewModel.setFavorite(target.musicId, !isFavorite, target.source)
                },
                onAddToPlaylistClick = {
                    close()
                    actions.showPicker(target)
                },
                onExtraClick = {
                    close()
                    target.extra?.onClick?.invoke()
                },
            )
        }
    }
    actions.pickerTarget?.let { target ->
        PlaylistPickerSheet(
            musicId = target.musicId,
            onAddToFavorites = { viewModel.setFavorite(target.musicId, true, target.source) },
            onDismiss = { actions.pickerTarget = null },
        )
    }
}

@Composable
internal fun MusicMenuContent(
    title: String,
    isFavorite: Boolean,
    extra: ExtraAction?,
    onFavoriteClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onExtraClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        MenuRow(
            icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            text = stringResource(if (isFavorite) R.string.playlist_unfavorite else R.string.playlist_favorite),
            onClick = onFavoriteClick,
        )
        MenuRow(
            icon = Icons.AutoMirrored.Filled.PlaylistAdd,
            text = stringResource(R.string.playlist_add_to),
            onClick = onAddToPlaylistClick,
        )
        if (extra != null) MenuRow(extra.icon, extra.text, onExtraClick, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun MenuRow(icon: ImageVector, text: String, onClick: () -> Unit, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = color, modifier = Modifier.padding(start = 16.dp))
    }
}
