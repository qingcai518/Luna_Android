package jp.co.studio.kaka.ui.musiclist

import jp.co.studio.kaka.domain.model.DownloadState
import jp.co.studio.kaka.domain.model.Music
import jp.co.studio.kaka.util.UiText

/** 歌曲列表的来源；[idType] 是导航参数里的值。 */
enum class MusicListKind(val idType: String, val eventSource: String) {
    ARTIST("artist", "artist_music_list"),
    CATEGORY("category", "category_music_list"),
    PLAYLIST("playlist", "playlist"),
    FAVORITES("favorites", "favorites"),
    ;

    /** 用户自己的收藏内容：显示带「播放全部」的头部，歌曲可以移出。 */
    val isCollection: Boolean get() = this == PLAYLIST || this == FAVORITES
}

data class MusicListUiState(
    val title: String = "",
    val kind: MusicListKind = MusicListKind.CATEGORY,
    val isLoading: Boolean = true,
    val musics: List<Music> = emptyList(),
    val errorMessage: UiText? = null,
    val downloadStates: Map<Long, DownloadState> = emptyMap(),
)
