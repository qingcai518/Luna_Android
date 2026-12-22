package jp.co.studio.kaka.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayingIndicatorTest {

    @Test
    fun `高度比例始终在最低高度和满高之间`() {
        for (step in 0..100) {
            for (index in 0..2) {
                val scale = playingBarScale(step / 100f, index)
                assertTrue("phase=$step index=$index scale=$scale", scale in 0.3499f..1.0001f)
            }
        }
    }

    @Test
    fun `一轮首尾相接，循环时不会跳变`() {
        for (index in 0..2) {
            assertEquals(playingBarScale(0f, index), playingBarScale(1f, index), 0.001f)
        }
    }

    @Test
    fun `三根条错开三分之一轮`() {
        assertEquals(0.35f, playingBarScale(0f, 0), 0.001f)
        assertEquals(1f, playingBarScale(0.5f, 0), 0.001f)
        assertEquals(playingBarScale(1 / 3f, 0), playingBarScale(0f, 1), 0.001f)
        assertEquals(playingBarScale(2 / 3f, 0), playingBarScale(0f, 2), 0.001f)
    }
}
