package jp.co.studio.kaka.ui.playlist

import jp.co.studio.kaka.R
import jp.co.studio.kaka.domain.FakeFavoriteRepository
import jp.co.studio.kaka.domain.FakePlaylistRepository
import jp.co.studio.kaka.domain.FavoriteManager
import jp.co.studio.kaka.domain.model.Playlist
import jp.co.studio.kaka.util.ApiResult
import jp.co.studio.kaka.util.UiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakePlaylistRepository()
    private val events = mutableListOf<PlaylistsViewModel.Event>()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.openedViewModel(): PlaylistsViewModel {
        val viewModel = PlaylistsViewModel(repository, FavoriteManager(FakeFavoriteRepository(), MutableStateFlow(true), dispatcher))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.observe() }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.collect { events += it } }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun `list follows create and delete`() = runTest(dispatcher) {
        val viewModel = openedViewModel()
        assertFalse(viewModel.uiState.value.isLoading)
        viewModel.create("跑步")
        advanceUntilIdle()
        val created = viewModel.uiState.value.playlists.single()
        assertEquals("跑步", created.name)
        viewModel.delete(created)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.playlists.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun `creating from the picker puts the song in`() = runTest(dispatcher) {
        val viewModel = openedViewModel()
        viewModel.create("跑步", musicId = 7L)
        advanceUntilIdle()
        val playlist = viewModel.uiState.value.playlists.single()
        assertEquals(listOf(7L), repository.musics.getValue(playlist.id).map { it.id })
        viewModel.add(playlist, 7L)
        advanceUntilIdle()
        assertEquals(
            listOf(R.string.playlist_added, R.string.playlist_already_added)
                .map { PlaylistsViewModel.Event.Added(UiText.Resource(it, listOf("跑步"))) },
            events,
        )
    }

    @Test
    fun `double tap adds to one playlist only`() = runTest(dispatcher) {
        val viewModel = openedViewModel()
        viewModel.add(Playlist(1L, "a", 0, null), 7L)
        viewModel.add(Playlist(2L, "b", 0, null), 7L)
        advanceUntilIdle()
        assertEquals(setOf(1L), repository.musics.keys)
    }

    @Test
    fun `load failure can be retried and reset forgets the previous account`() = runTest(dispatcher) {
        repository.failure = ApiResult.NetworkError(IOException())
        val viewModel = openedViewModel()
        assertEquals(UiText.Resource(R.string.error_network), viewModel.uiState.value.errorMessage)
        viewModel.create("x")
        advanceUntilIdle()
        assertEquals(listOf<Any>(PlaylistsViewModel.Event.Failed(UiText.Resource(R.string.error_network))), events)

        repository.failure = null
        repository.playlists += Playlist(1L, "a", 3, null)
        viewModel.load()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(1, viewModel.uiState.value.playlists.size)
        viewModel.reset()
        assertEquals(PlaylistsUiState(), viewModel.uiState.value)
    }

    @Test
    fun `playlist names are trimmed and never cut an emoji in half`() {
        assertNull(Playlist.normalizedName("  \n"))
        assertEquals("跑步", Playlist.normalizedName(" 跑步 "))
        assertEquals(50, Playlist.normalizedName("a".repeat(60))!!.length)
        assertEquals("a".repeat(49), Playlist.normalizedName("a".repeat(49) + "🎵"))
        assertEquals("a".repeat(48) + "🎵", Playlist.normalizedName("a".repeat(48) + "🎵b"))
    }
}
