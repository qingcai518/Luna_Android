package jp.co.studio.kaka.ui.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import jp.co.studio.kaka.R
import jp.co.studio.kaka.domain.FavoriteManager
import jp.co.studio.kaka.domain.FavoriteState
import jp.co.studio.kaka.domain.model.Playlist
import jp.co.studio.kaka.domain.repository.PlaylistRepository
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
import javax.inject.Inject

/** 歌单页和「加入歌单」面板共用。 */
@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository,
    private val favoriteManager: FavoriteManager,
) : ViewModel() {

    sealed interface Event {
        data class Failed(val message: UiText) : Event

        /** 歌已经在歌单里了（新加入或原来就在），面板可以关掉。 */
        data class Added(val message: UiText) : Event
    }

    private val _uiState = MutableStateFlow(PlaylistsUiState())
    val uiState: StateFlow<PlaylistsUiState> = _uiState.asStateFlow()
    val favorites: StateFlow<FavoriteState> = favoriteManager.state

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 1)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private var loadJob: Job? = null

    /** 加入请求进行中，防止连点加进多个歌单。 */
    private var addJob: Job? = null

    /** 页面显示期间一直挂着：先加载一次，之后歌单有任何改动都重新加载。 */
    suspend fun observe() {
        favoriteManager.refresh()
        load()
        playlistRepository.changes.collect { load() }
    }

    /** 面板的 ViewModel 跟着主界面一直存在，每次打开前清掉上次（可能是另一个账号）的内容。 */
    fun reset() {
        loadJob?.cancel()
        _uiState.value = PlaylistsUiState()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = playlistRepository.getPlaylists()
            _uiState.update {
                if (result is ApiResult.Success) {
                    PlaylistsUiState(isLoading = false, playlists = result.data)
                } else {
                    it.copy(isLoading = false, errorMessage = result.toUiText())
                }
            }
        }
    }

    /** @param musicId 选歌单时新建，就直接把这首歌放进去。 */
    fun create(name: String, musicId: Long? = null) {
        viewModelScope.launch {
            when (val result = playlistRepository.create(name)) {
                is ApiResult.Success -> if (musicId != null) add(result.data, musicId)
                else -> _events.emit(Event.Failed(result.toUiText()))
            }
        }
    }

    fun rename(playlist: Playlist, name: String) = change { playlistRepository.rename(playlist.id, name) }

    fun delete(playlist: Playlist) = change { playlistRepository.delete(playlist.id) }

    fun add(playlist: Playlist, musicId: Long) {
        if (addJob?.isActive == true) return
        addJob = viewModelScope.launch {
            when (val result = playlistRepository.addMusic(playlist.id, musicId)) {
                is ApiResult.Success -> {
                    val message = if (result.data) R.string.playlist_added else R.string.playlist_already_added
                    _events.emit(Event.Added(UiText.Resource(message, listOf(playlist.name))))
                }
                else -> _events.emit(Event.Failed(result.toUiText()))
            }
        }
    }

    private fun change(action: suspend () -> ApiResult<*>) {
        viewModelScope.launch {
            val result = action()
            if (result !is ApiResult.Success) _events.emit(Event.Failed(result.toUiText()))
        }
    }
}
