package jp.co.studio.kaka.ui.musiclist

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import jp.co.studio.kaka.domain.FavoriteManager
import jp.co.studio.kaka.domain.model.Music
import jp.co.studio.kaka.domain.repository.EventRepository
import jp.co.studio.kaka.domain.repository.FavoriteRepository
import jp.co.studio.kaka.domain.repository.MusicRepository
import jp.co.studio.kaka.domain.repository.PlaylistRepository
import jp.co.studio.kaka.download.DownloadStateHolder
import jp.co.studio.kaka.util.ApiResult
import jp.co.studio.kaka.util.UiText
import jp.co.studio.kaka.util.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.URLDecoder
import javax.inject.Inject

@HiltViewModel
class MusicListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val musicRepository: MusicRepository,
    private val playlistRepository: PlaylistRepository,
    private val favoriteRepository: FavoriteRepository,
    private val favoriteManager: FavoriteManager,
    private val downloadStateHolder: DownloadStateHolder,
    private val eventRepository: EventRepository,
) : ViewModel() {

    sealed interface Event {
        data class Failed(val message: UiText) : Event

        /** 歌单已删除，页面该关掉了。 */
        data object Deleted : Event
    }

    private val idType: String = savedStateHandle.get<String>("idType").orEmpty()
    private val kind: MusicListKind = MusicListKind.entries.find { it.idType == idType } ?: MusicListKind.CATEGORY
    private val id: Long = savedStateHandle.get<Long>("id") ?: 0L
    private val name: String = savedStateHandle.get<String>("name")
        ?.let { URLDecoder.decode(it, "UTF-8") }
        .orEmpty()

    private val _uiState = MutableStateFlow(MusicListUiState(title = name, kind = kind))
    val uiState: StateFlow<MusicListUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 1)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private var loadJob: Job? = null
    private var isDeleted = false

    init {
        load()
        viewModelScope.launch {
            downloadStateHolder.states.collect { states -> _uiState.update { it.copy(downloadStates = states) } }
        }
        when (kind) {
            // 在播放页把歌加进正在看的这个歌单时，列表要跟着变
            MusicListKind.PLAYLIST -> viewModelScope.launch {
                playlistRepository.changes.collect { if (!isDeleted) load(silent = true) }
            }
            MusicListKind.FAVORITES -> viewModelScope.launch { followFavorites() }
            else -> Unit
        }
    }

    fun load() = load(silent = false)

    /** @param silent 已经有内容时在后台更新：不显示加载中，失败了保留现有内容。 */
    private fun load(silent: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val keepsContent = silent && !_uiState.value.isLoading && _uiState.value.errorMessage == null
            if (!keepsContent) _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = when (kind) {
                MusicListKind.ARTIST -> musicRepository.getMusicByArtist(id)
                MusicListKind.CATEGORY -> musicRepository.getMusicByCategory(id)
                MusicListKind.PLAYLIST -> playlistRepository.getMusics(id)
                MusicListKind.FAVORITES -> favoriteRepository.getMusics()
            }
            if (result is ApiResult.Success) {
                _uiState.update { it.copy(isLoading = false, musics = result.data) }
            } else if (!keepsContent) {
                _uiState.update { it.copy(isLoading = false, errorMessage = result.toUiText()) }
            }
        }
    }

    /** 取消喜欢的歌马上从列表里去掉；新喜欢的歌等服务器确认后重新取一次列表。 */
    private suspend fun followFavorites() {
        var previous = favoriteManager.state.value
        favoriteManager.state.collect { current ->
            val removed = previous.ids - current.ids
            previous = current
            if (removed.isNotEmpty()) {
                _uiState.update { state -> state.copy(musics = state.musics.filterNot { it.id in removed }) }
            }
            val shown = _uiState.value
            if (!shown.isLoading && current.pending.isEmpty() && !shown.musics.map { it.id }.containsAll(current.ids)) {
                load(silent = true)
            }
        }
    }

    /** 从「我喜欢」或自建歌单里移出。 */
    fun removeMusic(music: Music) {
        when (kind) {
            MusicListKind.FAVORITES -> favoriteManager.setFavorite(music.id, false)
            MusicListKind.PLAYLIST -> change({ playlistRepository.removeMusic(id, music.id) }) {
                _uiState.update { state -> state.copy(musics = state.musics.filterNot { it.id == music.id }) }
            }
            else -> Unit
        }
    }

    fun rename(name: String) = change({ playlistRepository.rename(id, name) }) { playlist ->
        _uiState.update { it.copy(title = playlist.name) }
    }

    fun delete() {
        // 先标记再发请求：删除成功的通知会触发刷新，而歌单已经不在了
        isDeleted = true
        viewModelScope.launch {
            val result = playlistRepository.delete(id)
            isDeleted = result is ApiResult.Success
            _events.emit(if (isDeleted) Event.Deleted else Event.Failed(result.toUiText()))
        }
    }

    private fun <T> change(action: suspend () -> ApiResult<T>, onSuccess: (T) -> Unit) {
        viewModelScope.launch {
            val result = action()
            if (result is ApiResult.Success) onSuccess(result.data) else _events.emit(Event.Failed(result.toUiText()))
        }
    }

    fun downloadMusic(music: Music) {
        downloadStateHolder.download(music)
        viewModelScope.launch { eventRepository.trackDownload(music.id, source = kind.eventSource) }
    }
}
