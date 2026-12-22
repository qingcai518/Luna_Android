package jp.co.studio.kaka.data.local.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import jp.co.studio.kaka.domain.model.AppThemeId
import jp.co.studio.kaka.domain.model.RecentTrack
import jp.co.studio.kaka.domain.model.User
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** 用真实的文件 DataStore，连同「重启后还在」一起验证。 */
class RecentTracksDataStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val user = User(1L, "luna", "luna@example.com", null)
    private fun track(id: Long) = RecentTrack(id, "曲目$id", "歌手")

    private fun withStore(block: suspend (UserPreferencesDataStore, suspend (String) -> Unit) -> Unit) = runBlocking {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            folder.root.resolve("prefs.preferences_pb")
        }
        block(UserPreferencesDataStore(dataStore)) { raw ->
            dataStore.edit { it[stringPreferencesKey("recent_tracks")] = raw }
        }
        job.cancelAndJoin()
    }

    private suspend fun UserPreferencesDataStore.ids() = recentTracks.first().map { it.id }

    @Test
    fun `newest first, replays move to the front without duplicates, and the list is capped`() = withStore { store, _ ->
        store.saveUser(user)
        listOf(1L, 2L, 3L, 4L, 5L, 3L).forEach { store.addRecentTrack(track(it), limit = 4) }

        assertEquals(listOf(3L, 5L, 4L, 2L), store.ids())
    }

    @Test
    fun `records survive a restart, including tracks without an artist`() {
        val noArtist = RecentTrack(7L, "无名 \"曲\"", null)
        withStore { store, _ ->
            store.saveUser(user)
            store.addRecentTrack(noArtist, limit = 4)
        }
        withStore { store, _ -> assertEquals(listOf(noArtist), store.recentTracks.first()) }
    }

    @Test
    fun `logout clears the records but keeps the theme, and late player events cannot bring them back`() = withStore { store, _ ->
        store.saveUser(user)
        store.setThemeId(AppThemeId.MINT)
        store.addRecentTrack(track(1L), limit = 4)

        store.clearUser()
        store.addRecentTrack(track(1L), limit = 4)

        assertTrue(store.ids().isEmpty())
        assertEquals(AppThemeId.MINT, store.themeId.first())
    }

    @Test
    fun `unreadable data is treated as empty and can be overwritten`() = withStore { store, writeRaw ->
        store.saveUser(user)
        writeRaw("not json")
        assertTrue(store.ids().isEmpty())

        store.addRecentTrack(track(1L), limit = 4)
        assertEquals(listOf(1L), store.ids())
    }
}
