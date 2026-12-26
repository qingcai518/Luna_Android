package jp.co.studio.kaka.domain

import jp.co.studio.kaka.util.ApiResult
import jp.co.studio.kaka.util.UiText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FavoriteManagerTest {
    private val repository = FakeFavoriteRepository()
    private val loggedIn = MutableStateFlow(true)

    private fun TestScope.manager() = FavoriteManager(repository, loggedIn, StandardTestDispatcher(testScheduler))

    @Test
    fun `heart changes at once and is confirmed later`() = runTest {
        val manager = manager()
        advanceUntilIdle()
        assertTrue(manager.state.value.isLoaded)

        manager.setFavorite(1L, true)
        assertEquals(setOf(1L), manager.state.value.ids)
        assertEquals(mapOf(1L to true), manager.state.value.pending)
        advanceUntilIdle()
        assertTrue(manager.state.value.pending.isEmpty())
        assertEquals(listOf(1L), repository.ids)
    }

    @Test
    fun `rapid taps send one request at a time and end on the last choice`() = runTest {
        val manager = manager()
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>().also { repository.gate = it }
        manager.setFavorite(1L, true)
        advanceUntilIdle()
        manager.setFavorite(1L, false)
        manager.setFavorite(1L, true)
        manager.setFavorite(1L, false)
        advanceUntilIdle()
        assertEquals(listOf(1L to true), repository.calls)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf(1L to true, 1L to false), repository.calls)
        assertTrue(manager.state.value.ids.isEmpty())
        assertTrue(manager.state.value.pending.isEmpty())
    }

    @Test
    fun `failure restores the heart and reports once`() = runTest {
        val manager = manager()
        advanceUntilIdle()
        val errors = mutableListOf<UiText>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { manager.errors.collect { errors += it } }
        repository.failure = ApiResult.Error("400010", "歌曲不存在")
        manager.setFavorite(1L, true)
        advanceUntilIdle()
        assertTrue(manager.state.value.ids.isEmpty())
        assertEquals(listOf<UiText>(UiText.Dynamic("歌曲不存在")), errors)
    }

    @Test
    fun `refresh keeps changes that are still being saved`() = runTest {
        repository.ids += listOf(1L, 2L)
        val manager = manager()
        advanceUntilIdle()
        repository.gate = CompletableDeferred()
        manager.setFavorite(1L, false)
        manager.setFavorite(3L, true)
        manager.refresh()
        advanceUntilIdle()
        assertEquals(setOf(2L, 3L), manager.state.value.ids)
        repository.gate?.complete(Unit)
    }

    @Test
    fun `logout clears everything and the next login loads again`() = runTest {
        repository.ids += 1L
        val manager = manager()
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>().also { repository.gate = it }
        manager.setFavorite(2L, true)
        advanceUntilIdle()

        loggedIn.value = false
        advanceUntilIdle()
        assertEquals(FavoriteState(), manager.state.value)
        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(manager.state.value.isLoaded)

        repository.ids.clear()
        repository.ids += 9L
        loggedIn.value = true
        advanceUntilIdle()
        assertEquals(setOf(9L), manager.state.value.ids)
        // 上个账号没发完的请求不能挡住这个账号
        manager.setFavorite(2L, true)
        advanceUntilIdle()
        assertTrue(manager.state.value.pending.isEmpty())
        assertEquals(listOf(9L, 2L), repository.ids)
    }
}
