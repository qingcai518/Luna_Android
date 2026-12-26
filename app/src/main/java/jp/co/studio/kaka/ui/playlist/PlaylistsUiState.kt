package jp.co.studio.kaka.ui.playlist

import jp.co.studio.kaka.domain.model.Playlist
import jp.co.studio.kaka.util.UiText

data class PlaylistsUiState(
    val isLoading: Boolean = true,
    val playlists: List<Playlist> = emptyList(),
    val errorMessage: UiText? = null,
)
