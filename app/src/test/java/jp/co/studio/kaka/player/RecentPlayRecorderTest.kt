package jp.co.studio.kaka.player

import jp.co.studio.kaka.domain.model.Artist
import jp.co.studio.kaka.domain.model.Music
import jp.co.studio.kaka.domain.model.RecentTrack
import jp.co.studio.kaka.domain.repository.RecentPlayRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecentPlayRecorderTest {

    private val dispatcher = StandardTestDispatcher()
    private val recorded = mutableListOf<RecentTrack>()
    private val coverRequests = mutableListOf<Long>()
    private val uiState = MutableStateFlow(PlayerUiState())

    private val recorder = RecentPlayRecorder(
        repository = object : RecentPlayRepository {
            override val recentTracks = MutableStateFlow(emptyList<RecentTrack>())
            override suspend fun record(track: RecentTrack) { recorded += track }
        },
        coverCache = object : TrackCoverCache {
            override suspend fun ensureCover(music: Music) { coverRequests += music.id }
        },
        dispatcher = dispatcher,
    )

    private fun music(id: Long) = Music(
        id = id, title = "曲目$id", coverUrl = "https://cdn/$id.jpg?sign=x", audioUrl = "https://cdn/$id.mp3?sign=x",
        releaseDate = null, durationSeconds = null, artist = Artist(id = 9L, name = "歌手", regionCode = null, bio = null, avatarUrl = null), category = null,
    )

    private val queue = listOf(music(1L), music(2L))
    private fun playing(index: Int) =
        PlayerUiState(queue = queue, currentIndex = index, isPlaying = true, playbackState = PlaybackState.READY)

    private fun TestScope.settle() {
        advanceTimeBy(RecentPlayRecorder.SETTLE_MS + 1)
        runCurrent()
    }

    private fun recorderTest(block: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        recorder.attach(uiState)
        settle()
        block()
    }

    @Test
    fun `a playing track is recorded once with its cover, and progress ticks do not delay or repeat it`() = recorderTest {
        uiState.value = playing(0)
        repeat(10) { tick ->
            uiState.value = playing(0).copy(positionMs = tick * 200L)
            advanceTimeBy(200)
        }
        runCurrent()

        assertEquals(listOf(RecentTrack(1L, "曲目1", "歌手")), recorded)
        assertEquals(listOf(1L), coverRequests)
        assertTrue(recorder.isPlaying.value)
    }

    @Test
    fun `pausing flips isPlaying`() = recorderTest {
        uiState.value = playing(0)
        settle()
        uiState.value = playing(0).copy(isPlaying = false)
        settle()

        assertFalse(recorder.isPlaying.value)
    }

    @Test
    fun `buffering after a skip keeps isPlaying and records the new track only once it has loaded`() = recorderTest {
        uiState.value = playing(0)
        settle()
        uiState.value = playing(1).copy(isPlaying = false, playbackState = PlaybackState.BUFFERING)
        settle()
        assertTrue(recorder.isPlaying.value)
        assertEquals(listOf(1L), recorded.map { it.id })

        uiState.value = playing(1)
        settle()
        assertTrue(recorder.isPlaying.value)
        assertEquals(listOf(1L, 2L), recorded.map { it.id })
    }

    @Test
    fun `a track that never loads is not recorded`() = recorderTest {
        uiState.value = playing(0).copy(isPlaying = false, playbackState = PlaybackState.BUFFERING)
        settle()
        uiState.value = playing(0).copy(isPlaying = false, playbackState = PlaybackState.IDLE)
        settle()

        assertTrue(recorded.isEmpty())
        assertFalse(recorder.isPlaying.value)
    }

    @Test
    fun `skipping while paused still records the new current track`() = recorderTest {
        uiState.value = playing(1).copy(isPlaying = false)
        settle()

        assertEquals(listOf(2L), recorded.map { it.id })
        assertFalse(recorder.isPlaying.value)
    }

    @Test
    fun `clearing the queue on logout stops playing and records nothing`() = recorderTest {
        uiState.value = playing(0)
        settle()
        uiState.value = PlayerUiState()
        settle()

        assertFalse(recorder.isPlaying.value)
        assertEquals(1, recorded.size)
    }
}
