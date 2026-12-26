package jp.co.studio.kaka.domain.repository

import jp.co.studio.kaka.domain.model.Music
import jp.co.studio.kaka.util.ApiResult

/** 「我喜欢」的接口。界面不要直接用它改收藏状态，统一走 [jp.co.studio.kaka.domain.FavoriteManager]。 */
interface FavoriteRepository {
    suspend fun getIds(): ApiResult<List<Long>>
    suspend fun getMusics(): ApiResult<List<Music>>
    suspend fun setFavorite(musicId: Long, isFavorite: Boolean): ApiResult<Unit>
}
