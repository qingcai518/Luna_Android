package jp.co.studio.kaka.widget

import jp.co.studio.kaka.domain.model.AppThemeId
import jp.co.studio.kaka.domain.model.RecentTrack
import jp.co.studio.kaka.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetStateTest {

    private val tracks = (1L..5L).map { RecentTrack(it, "曲目$it", null) }

    private fun state(
        isLoggedIn: Boolean = true,
        tracks: List<RecentTrack> = this.tracks,
        isPlaying: Boolean = false,
        mode: ThemeMode = ThemeMode.SYSTEM,
        theme: AppThemeId = AppThemeId.NIGHT,
    ) = buildWidgetState(isLoggedIn, tracks, isPlaying, mode, theme)

    @Test
    fun `logged out wins over leftover records`() {
        assertEquals(WidgetState.Content.LoggedOut, state(isLoggedIn = false, isPlaying = true).content)
    }

    @Test
    fun `logged in without records shows the empty message`() {
        assertEquals(WidgetState.Content.Empty, state(tracks = emptyList()).content)
    }

    @Test
    fun `first record is the current track and the next three are recent`() {
        assertEquals(
            WidgetState.Content.Tracks(tracks[0], tracks.subList(1, 4), isPlaying = true),
            state(isPlaying = true).content,
        )
    }

    @Test
    fun `following the system uses the selected theme on its own side and the default on the other`() {
        val state = state(mode = ThemeMode.SYSTEM, theme = AppThemeId.SAKURA)
        assertEquals(AppThemeId.SAKURA, state.lightTheme)
        assertEquals(AppThemeId.NIGHT, state.darkTheme)
    }

    @Test
    fun `a forced mode ignores the system on both sides`() {
        val state = state(mode = ThemeMode.DARK, theme = AppThemeId.ONYX)
        assertEquals(AppThemeId.ONYX, state.lightTheme)
        assertEquals(AppThemeId.ONYX, state.darkTheme)
    }

    @Test
    fun `layout picks the largest variant that fits`() {
        assertEquals(WidgetLayout.SMALL, WidgetLayout.forSize(170, 190))
        assertEquals(WidgetLayout.SMALL_SHORT, WidgetLayout.forSize(170, 110))
        assertEquals(WidgetLayout.MEDIUM, WidgetLayout.forSize(350, 190))
        assertEquals(WidgetLayout.MEDIUM_COMPACT, WidgetLayout.forSize(350, 130))
        assertEquals(WidgetLayout.MEDIUM_SHORT, WidgetLayout.forSize(350, 110))
    }

    @Test
    fun `layout falls back sensibly when the size is unknown or tiny`() {
        assertEquals(WidgetLayout.SMALL_SHORT, WidgetLayout.forSize(0, 0))
        assertEquals(WidgetLayout.MEDIUM_SHORT, WidgetLayout.forSize(350, 50))
    }
}
