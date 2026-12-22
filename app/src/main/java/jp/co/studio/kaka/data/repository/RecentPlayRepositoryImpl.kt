package jp.co.studio.kaka.data.repository

import jp.co.studio.kaka.data.local.datastore.UserPreferencesDataStore
import jp.co.studio.kaka.domain.model.RecentTrack
import jp.co.studio.kaka.domain.repository.RecentPlayRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class RecentPlayRepositoryImpl @Inject constructor(
    private val userPreferencesDataStore: UserPreferencesDataStore,
) : RecentPlayRepository {

    override val recentTracks: Flow<List<RecentTrack>> = userPreferencesDataStore.recentTracks

    override suspend fun record(track: RecentTrack) {
        userPreferencesDataStore.addRecentTrack(track, RecentPlayRepository.MAX_TRACKS)
    }
}
