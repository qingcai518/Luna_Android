package jp.co.studio.kaka.domain.repository

import jp.co.studio.kaka.domain.model.RecentTrack
import kotlinx.coroutines.flow.Flow

/** 本机的最近播放记录（只存在本地，登出时清空）。 */
interface RecentPlayRepository {
    /** 最新的在前；第一首就是当前（或上次）播放的歌。 */
    val recentTracks: Flow<List<RecentTrack>>

    suspend fun record(track: RecentTrack)

    companion object {
        /** 小组件需要当前 1 首 + 最近 3 首。 */
        const val MAX_TRACKS = 4
    }
}
