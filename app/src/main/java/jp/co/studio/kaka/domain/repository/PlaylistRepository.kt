package jp.co.studio.kaka.domain.repository

import jp.co.studio.kaka.domain.model.Music
import jp.co.studio.kaka.domain.model.Playlist
import jp.co.studio.kaka.util.ApiResult
import kotlinx.coroutines.flow.SharedFlow

/** 自建歌单的增删改查。数据都在服务器上，按账号同步，本地不缓存。 */
interface PlaylistRepository {
    /** 任何一次改动成功后发出，打开着的歌单页据此刷新。 */
    val changes: SharedFlow<Unit>

    suspend fun getPlaylists(): ApiResult<List<Playlist>>
    suspend fun getMusics(playlistId: Long): ApiResult<List<Music>>
    suspend fun create(name: String): ApiResult<Playlist>
    suspend fun rename(playlistId: Long, name: String): ApiResult<Playlist>
    suspend fun delete(playlistId: Long): ApiResult<Unit>

    /** 成功时返回是否新加入；false 表示这首歌原来就在歌单里。 */
    suspend fun addMusic(playlistId: Long, musicId: Long): ApiResult<Boolean>
    suspend fun removeMusic(playlistId: Long, musicId: Long): ApiResult<Unit>
}
