package jp.co.studio.kaka.data.repository

import jp.co.studio.kaka.data.mapper.toDomain
import jp.co.studio.kaka.data.remote.api.ContentApiService
import jp.co.studio.kaka.domain.model.Music
import jp.co.studio.kaka.domain.repository.FavoriteRepository
import jp.co.studio.kaka.util.ApiResult
import jp.co.studio.kaka.util.map
import jp.co.studio.kaka.util.safeApiCall
import kotlinx.serialization.json.Json
import javax.inject.Inject

class FavoriteRepositoryImpl @Inject constructor(
    private val apiService: ContentApiService,
    private val json: Json,
) : FavoriteRepository {

    override suspend fun getIds(): ApiResult<List<Long>> = safeApiCall(json) { apiService.getFavoriteIds() }

    override suspend fun getMusics(): ApiResult<List<Music>> =
        safeApiCall(json) { apiService.getFavorites() }.map { list -> list.musics.map { it.toDomain() } }

    override suspend fun setFavorite(musicId: Long, isFavorite: Boolean): ApiResult<Unit> =
        safeApiCall(json) {
            if (isFavorite) apiService.addFavorite(musicId) else apiService.removeFavorite(musicId)
        }.map { }
}
