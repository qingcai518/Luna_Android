package jp.co.studio.kaka.ui.components

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos

private const val BAR_COUNT = 3
private const val PERIOD_MILLIS = 900f
private const val MIN_SCALE = 0.35f

/**
 * 第 [index] 根条在 [phase]（0~1 为一轮）时的高度比例，在 [MIN_SCALE]~1 之间来回，三根错开三分之一轮。
 */
internal fun playingBarScale(phase: Float, index: Int): Float {
    val angle = 2 * PI * (phase + index.toFloat() / BAR_COUNT)
    return MIN_SCALE + (1 - MIN_SCALE) * ((1 - cos(angle)) / 2).toFloat()
}

/**
 * 「正在播放」的三根声波条：[isPlaying] 时跳动，暂停时停在当前高度，继续时从原处接着跳。
 * 动画参数与 iOS、小程序一致。系统关掉动画（开发者选项或「移除动画」）时保持静止。
 */
@Composable
fun PlayingIndicator(isPlaying: Boolean, modifier: Modifier = Modifier) {
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying || coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        var last = withInfiniteAnimationFrameMillis { it }
        while (true) {
            withInfiniteAnimationFrameMillis { now ->
                phase = (phase + (now - last) / PERIOD_MILLIS) % 1f
                last = now
            }
        }
    }

    // phase 只在绘制时读取，每帧只重画这几根条，不会重组整行
    Canvas(modifier = modifier.size(width = 18.dp, height = 18.dp)) {
        val barWidth = 4.dp.toPx()
        val gap = (size.width - barWidth * BAR_COUNT) / (BAR_COUNT - 1)
        repeat(BAR_COUNT) { index ->
            val height = size.height * playingBarScale(phase, index)
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(x = index * (barWidth + gap), y = size.height - height),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2),
            )
        }
    }
}
