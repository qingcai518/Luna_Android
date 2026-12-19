package jp.co.studio.kaka.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import jp.co.studio.kaka.domain.model.DownloadState
import jp.co.studio.kaka.domain.model.LyricLine
import jp.co.studio.kaka.domain.repository.EventRepository
import jp.co.studio.kaka.domain.repository.LyricsRepository
import jp.co.studio.kaka.download.DownloadStateHolder
import jp.co.studio.kaka.player.MediaControllerRepository
import jp.co.studio.kaka.player.PlayerRepeatMode
import jp.co.studio.kaka.player.PlayerUiState
import jp.co.studio.kaka.util.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FullPlayerViewModel @Inject constructor(
    private val mediaControllerRepository: MediaControllerRepository,
    private val lyricsRepository: LyricsRepository,
    private val downloadStateHolder: DownloadStateHolder,
    private val eventRepository: EventRepository,
) : ViewModel() {

    val playerState: StateFlow<PlayerUiState> = mediaControllerRepository.uiState

    /** 当前歌曲的下载状态，切歌或下载进度变化时更新。 */
    val downloadState: StateFlow<DownloadState> = combine(
        mediaControllerRepository.uiState.map { it.currentMusic?.id },
        downloadStateHolder.states,
    ) { musicId, states ->
        states[musicId] ?: DownloadState.NotDownloaded
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadState.NotDownloaded)

    private val _lyrics = MutableStateFlow<List<LyricLine>>(emptyList())
    val lyrics: StateFlow<List<LyricLine>> = _lyrics.asStateFlow()

    init {
        viewModelScope.launch {
            mediaControllerRepository.uiState
                .map { it.currentMusic?.id }
                .distinctUntilChangedBy { it }
                .collect { musicId ->
                    _lyrics.value = emptyList()
                    if (musicId != null) {
                        val result = lyricsRepository.getLyrics(musicId)
                        if (result is ApiResult.Success) _lyrics.value = result.data
                    }
                }
        }
    }

    fun downloadCurrent() {
        val music = playerState.value.currentMusic ?: return
        downloadStateHolder.download(music)
        viewModelScope.launch { eventRepository.trackDownload(music.id, source = "player") }
    }

    fun playPause() = mediaControllerRepository.playPause()
    fun seekTo(positionMs: Long) = mediaControllerRepository.seekTo(positionMs)
    fun skipNext() = mediaControllerRepository.skipNext()
    fun skipPrevious() = mediaControllerRepository.skipPrevious()
    fun seekToQueueItem(index: Int) = mediaControllerRepository.seekToQueueItem(index)
    fun setRepeatMode(mode: PlayerRepeatMode) = mediaControllerRepository.setRepeatMode(mode)
    fun setShuffleEnabled(enabled: Boolean) = mediaControllerRepository.setShuffleEnabled(enabled)
}
