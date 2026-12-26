package jp.co.studio.kaka.data.repository

import jp.co.studio.kaka.data.mapper.toDomain
import jp.co.studio.kaka.data.remote.api.ContentApiService
import jp.co.studio.kaka.data.remote.dto.PlaylistMusicRequestDto
import jp.co.studio.kaka.data.remote.dto.PlaylistRequestDto
import jp.co.studio.kaka.domain.model.Music
import jp.co.studio.kaka.domain.model.Playlist
import jp.co.studio.kaka.domain.repository.PlaylistRepository
import jp.co.studio.kaka.util.ApiResult
import jp.co.studio.kaka.util.map
import jp.co.studio.kaka.util.onSuccess
import jp.co.studio.kaka.util.safeApiCall
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.Json
import javax.inject.Inject

class PlaylistRepositoryImpl @Inject constructor(
    private val apiService: ContentApiService,
    private val json: Json,
) : PlaylistRepository {

    private val _changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val changes: SharedFlow<Unit> = _changes.asSharedFlow()

    override suspend fun getPlaylists(): ApiResult<List<Playlist>> =
        safeApiCall(json) { apiService.getPlaylists() }.map { list -> list.map { it.toDomain() } }

    override suspend fun getMusics(playlistId: Long): ApiResult<List<Music>> =
        safeApiCall(json) { apiService.getPlaylistMusics(playlistId) }.map { list -> list.musics.map { it.toDomain() } }

    override suspend fun create(name: String): ApiResult<Playlist> =
        safeApiCall(json) { apiService.createPlaylist(PlaylistRequestDto(name)) }.map { it.toDomain() }.notifyChange()

    override suspend fun rename(playlistId: Long, name: String): ApiResult<Playlist> =
        safeApiCall(json) { apiService.renamePlaylist(playlistId, PlaylistRequestDto(name)) }.map { it.toDomain() }.notifyChange()

    override suspend fun delete(playlistId: Long): ApiResult<Unit> =
        safeApiCall(json) { apiService.deletePlaylist(playlistId) }.map { }.notifyChange()

    override suspend fun addMusic(playlistId: Long, musicId: Long): ApiResult<Boolean> =
        safeApiCall(json) { apiService.addPlaylistMusic(playlistId, PlaylistMusicRequestDto(musicId)) }.notifyChange()

    override suspend fun removeMusic(playlistId: Long, musicId: Long): ApiResult<Unit> =
        safeApiCall(json) { apiService.removePlaylistMusic(playlistId, musicId) }.map { }.notifyChange()

    private fun <T> ApiResult<T>.notifyChange(): ApiResult<T> = onSuccess { _changes.tryEmit(Unit) }
}
