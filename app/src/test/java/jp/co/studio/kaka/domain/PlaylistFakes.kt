package jp.co.studio.kaka.domain

import jp.co.studio.kaka.domain.model.Music
import jp.co.studio.kaka.domain.model.Playlist
import jp.co.studio.kaka.domain.repository.FavoriteRepository
import jp.co.studio.kaka.domain.repository.PlaylistRepository
import jp.co.studio.kaka.util.ApiResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow

fun fakeMusic(id: Long) = Music(id, "曲目$id", null, "https://example.com/$id.mp3", null, null, null, null)

/** 内存里的歌单；[failure] 不为 null 时所有调用都返回它。 */
class FakePlaylistRepository : PlaylistRepository {
    override val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val playlists = mutableListOf<Playlist>()
    val musics = mutableMapOf<Long, MutableList<Music>>()
    var failure: ApiResult<Nothing>? = null
    var getMusicsCount = 0

    fun emitChange() = changes.tryEmit(Unit)

    override suspend fun getPlaylists() = failure ?: ApiResult.Success(playlists.toList())

    override suspend fun getMusics(playlistId: Long): ApiResult<List<Music>> {
        getMusicsCount++
        return failure ?: ApiResult.Success(musics[playlistId].orEmpty().toList())
    }

    override suspend fun create(name: String) = change {
        Playlist(playlists.size + 100L, name, 0, null).also { playlists.add(0, it) }
    }

    override suspend fun rename(playlistId: Long, name: String) = change { Playlist(playlistId, name, 0, null) }

    override suspend fun delete(playlistId: Long) = change<Unit> { playlists.removeAll { it.id == playlistId } }

    override suspend fun addMusic(playlistId: Long, musicId: Long) = change {
        val list = musics.getOrPut(playlistId) { mutableListOf() }
        list.none { it.id == musicId }.also { isNew -> if (isNew) list += fakeMusic(musicId) }
    }

    override suspend fun removeMusic(playlistId: Long, musicId: Long) = change<Unit> {
        musics[playlistId]?.removeAll { it.id == musicId }
    }

    private fun <T> change(action: () -> T): ApiResult<T> = failure ?: ApiResult.Success(action()).also { emitChange() }
}

/** [gate] 不为 null 时，改收藏的请求会等它完成，用来模拟慢网络。 */
class FakeFavoriteRepository : FavoriteRepository {
    val ids = mutableListOf<Long>()
    val calls = mutableListOf<Pair<Long, Boolean>>()
    var failure: ApiResult<Nothing>? = null
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun getIds() = failure ?: ApiResult.Success(ids.toList())
    override suspend fun getMusics() = ApiResult.Success(ids.map(::fakeMusic))

    override suspend fun setFavorite(musicId: Long, isFavorite: Boolean): ApiResult<Unit> {
        calls += musicId to isFavorite
        gate?.await()
        failure?.let { return it }
        if (isFavorite) ids += musicId else ids -= musicId
        return ApiResult.Success(Unit)
    }
}
