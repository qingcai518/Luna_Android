package jp.co.studio.kaka.widget

import jp.co.studio.kaka.domain.model.AppThemeId
import jp.co.studio.kaka.domain.model.RecentTrack
import jp.co.studio.kaka.domain.model.ThemeMode
import jp.co.studio.kaka.domain.model.resolveAppTheme

/** 小组件要显示的全部内容。 */
data class WidgetState(
    val content: Content,
    /** 系统浅色 / 深色时各自生效的主题；App 没开「跟随系统」时两者相同。 */
    val lightTheme: AppThemeId,
    val darkTheme: AppThemeId,
) {
    sealed interface Content {
        data object LoggedOut : Content
        data object Empty : Content
        data class Tracks(val current: RecentTrack, val recent: List<RecentTrack>, val isPlaying: Boolean) : Content
    }
}

fun buildWidgetState(
    isLoggedIn: Boolean,
    tracks: List<RecentTrack>,
    isPlaying: Boolean,
    themeMode: ThemeMode,
    themeId: AppThemeId,
): WidgetState = WidgetState(
    content = when {
        !isLoggedIn -> WidgetState.Content.LoggedOut
        tracks.isEmpty() -> WidgetState.Content.Empty
        else -> WidgetState.Content.Tracks(tracks.first(), tracks.drop(1).take(MAX_RECENT_ROWS), isPlaying)
    },
    lightTheme = resolveAppTheme(themeMode, themeId, systemDark = false),
    darkTheme = resolveAppTheme(themeMode, themeId, systemDark = true),
)

const val MAX_RECENT_ROWS = 3

/** 布局变体：小号只有当前歌曲；中号右侧多一列最近播放。高度不够时少放几行、收窄边距，把地方留给封面。 */
enum class WidgetLayout(val minWidthDp: Int, val minHeightDp: Int, val recentRows: Int) {
    SMALL_SHORT(110, 100, 0),
    SMALL(110, 128, 0),
    MEDIUM_SHORT(240, 100, 1),
    MEDIUM_COMPACT(240, 128, 2),
    MEDIUM(240, 164, MAX_RECENT_ROWS),
    ;

    val paddingDp: Int get() = if (minHeightDp < 128) 12 else 16

    companion object {
        /** Android 12 之前系统不会自动挑布局，按实际尺寸选放得下的最大一个。 */
        fun forSize(widthDp: Int, heightDp: Int): WidgetLayout =
            entries.lastOrNull { widthDp >= it.minWidthDp && heightDp >= it.minHeightDp }
                ?: if (widthDp >= MEDIUM_SHORT.minWidthDp) MEDIUM_SHORT else SMALL_SHORT
    }
}
