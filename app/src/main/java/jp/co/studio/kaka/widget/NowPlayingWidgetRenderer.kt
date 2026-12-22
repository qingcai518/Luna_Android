package jp.co.studio.kaka.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import jp.co.studio.kaka.MainActivity
import jp.co.studio.kaka.R
import jp.co.studio.kaka.domain.model.RecentTrack
import jp.co.studio.kaka.ui.theme.LunaPalette
import jp.co.studio.kaka.ui.theme.paletteOf
import javax.inject.Inject

/** 把 [WidgetState] 画成 RemoteViews。布局 XML 里的默认内容是选择器的预览，这里会全部覆盖。 */
class NowPlayingWidgetRenderer @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val coverStore: WidgetCoverStore,
) {
    fun render(state: WidgetState, options: Bundle): RemoteViews {
        // App 内选的语言，不一定是系统语言
        val context = ContextCompat.getContextForLanguage(appContext)
        val colors = Colors(state, context)
        val covers = (state.content as? WidgetState.Content.Tracks)?.let { content ->
            buildMap {
                put(content.current.id, coverStore.load(content.current.id)?.rounded(CURRENT_COVER_PX, 10f / 56f))
                content.recent.forEach { put(it.id, coverStore.load(it.id)?.rounded(RECENT_COVER_PX, 6f / 30f)) }
            }
        }.orEmpty()
        fun build(layout: WidgetLayout) = render(context, state.content, layout, colors, covers)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return RemoteViews(
                WidgetLayout.entries.associate { SizeF(it.minWidthDp.toFloat(), it.minHeightDp.toFloat()) to build(it) },
            )
        }
        // 竖屏是「最小宽 × 最大高」，横屏反过来
        val portrait = WidgetLayout.forSize(
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
        )
        val landscape = WidgetLayout.forSize(
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH),
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
        )
        return if (portrait == landscape) build(portrait) else RemoteViews(build(landscape), build(portrait))
    }

    private fun render(
        context: Context,
        content: WidgetState.Content,
        layout: WidgetLayout,
        colors: Colors,
        covers: Map<Long, Bitmap?>,
    ): RemoteViews {
        val views = when (content) {
            WidgetState.Content.LoggedOut ->
                message(context, colors, R.drawable.ic_widget_person, R.string.widget_login_title, R.string.widget_login_message)
            WidgetState.Content.Empty ->
                message(context, colors, R.drawable.ic_widget_note, R.string.widget_empty_title, R.string.widget_empty_message)
            is WidgetState.Content.Tracks ->
                if (layout.recentRows == 0) {
                    RemoteViews(context.packageName, R.layout.widget_now_playing_small)
                } else {
                    RemoteViews(context.packageName, R.layout.widget_now_playing_medium)
                        .apply { bindRecent(context, content.recent.take(layout.recentRows), colors, covers) }
                }.apply { bindCurrent(context, content, colors, covers) }
        }
        colors.apply(views, R.id.widget_background, TINT) { background }
        val padding = (layout.paddingDp * context.resources.displayMetrics.density).toInt()
        views.setViewPadding(R.id.widget_content, padding, padding, padding, padding)
        views.setOnClickPendingIntent(R.id.widget_root, openPlayer(context))
        return views
    }

    private fun message(
        context: Context,
        colors: Colors,
        @DrawableRes icon: Int,
        @StringRes title: Int,
        @StringRes message: Int,
    ) = RemoteViews(context.packageName, R.layout.widget_message).apply {
        setImageViewResource(R.id.widget_message_icon, icon)
        setTextViewText(R.id.widget_message_title, context.getString(title))
        setTextViewText(R.id.widget_message_text, context.getString(message))
        colors.apply(this, R.id.widget_message_icon, TINT) { accent }
        colors.apply(this, R.id.widget_message_title, TEXT) { text }
        colors.apply(this, R.id.widget_message_text, TEXT) { secondaryText }
    }

    private fun RemoteViews.bindCurrent(
        context: Context,
        content: WidgetState.Content.Tracks,
        colors: Colors,
        covers: Map<Long, Bitmap?>,
    ) {
        val track = content.current
        bindTrack(track, colors, covers, CURRENT)
        setImageViewResource(
            R.id.widget_status_icon,
            if (content.isPlaying) R.drawable.ic_widget_playing else R.drawable.ic_widget_history,
        )
        setTextViewText(
            R.id.widget_status,
            context.getString(if (content.isPlaying) R.string.player_now_playing else R.string.widget_last_played),
        )
        colors.apply(this, R.id.widget_status_icon, TINT) { accent }
        colors.apply(this, R.id.widget_status, TEXT) { accent }
    }

    private fun RemoteViews.bindRecent(
        context: Context,
        tracks: List<RecentTrack>,
        colors: Colors,
        covers: Map<Long, Bitmap?>,
    ) {
        setTextViewText(R.id.widget_recent_header, context.getString(R.string.widget_recent))
        colors.apply(this, R.id.widget_recent_header, TEXT) { secondaryText }
        setTextViewText(R.id.widget_recent_empty, context.getString(R.string.widget_recent_empty))
        colors.apply(this, R.id.widget_recent_empty, TEXT) { secondaryText }
        setViewVisibility(R.id.widget_recent_empty, if (tracks.isEmpty()) View.VISIBLE else View.GONE)
        RECENT.forEachIndexed { index, ids ->
            val track = tracks.getOrNull(index)
            setViewVisibility(ids.container, if (track != null) View.VISIBLE else View.GONE)
            if (track != null) bindTrack(track, colors, covers, ids)
        }
    }

    private fun RemoteViews.bindTrack(track: RecentTrack, colors: Colors, covers: Map<Long, Bitmap?>, ids: TrackIds) {
        val cover = covers[track.id]
        setImageViewBitmap(ids.cover, cover)
        // 没有封面：主题色底 + 音符
        val placeholder = if (cover == null) View.VISIBLE else View.GONE
        setViewVisibility(ids.coverTile, placeholder)
        setViewVisibility(ids.coverNote, placeholder)
        colors.apply(this, ids.coverTile, TINT) { surface }
        colors.apply(this, ids.coverNote, TINT) { secondaryText }

        setTextViewText(ids.title, track.title)
        colors.apply(this, ids.title, TEXT) { text }
        setTextViewText(ids.artist, track.artistName.orEmpty())
        setViewVisibility(ids.artist, if (track.artistName.isNullOrBlank()) View.GONE else View.VISIBLE)
        colors.apply(this, ids.artist, TEXT) { secondaryText }
    }

    private fun openPlayer(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        MainActivity.openPlayerIntent(context),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private val LunaPalette.secondaryText: Color get() = text.copy(alpha = 0.66f)

    /**
     * Android 12 起把浅色、深色两套颜色都交给系统，切换深浅色时不用 App 参与；
     * 更早的版本只能按重画那一刻的系统设置取一种。
     */
    private class Colors(state: WidgetState, context: Context) {
        private val light = paletteOf(state.lightTheme)
        private val dark = paletteOf(state.darkTheme)
        private val systemDark =
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        fun apply(views: RemoteViews, viewId: Int, method: String, pick: LunaPalette.() -> Color) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setColorInt(viewId, method, light.pick().toArgb(), dark.pick().toArgb())
            } else {
                views.setInt(viewId, method, (if (systemDark) dark else light).pick().toArgb())
            }
        }
    }

    private class TrackIds(
        val container: Int,
        val cover: Int,
        val coverTile: Int,
        val coverNote: Int,
        val title: Int,
        val artist: Int,
    )

    private companion object {
        const val TINT = "setColorFilter"
        const val TEXT = "setTextColor"
        const val CURRENT_COVER_PX = 240
        const val RECENT_COVER_PX = 120

        val CURRENT = TrackIds(
            R.id.widget_root, R.id.widget_cover, R.id.widget_cover_tile, R.id.widget_cover_note,
            R.id.widget_title, R.id.widget_artist,
        )
        val RECENT = listOf(
            TrackIds(
                R.id.widget_recent_1, R.id.widget_recent_1_cover, R.id.widget_recent_1_cover_tile,
                R.id.widget_recent_1_cover_note, R.id.widget_recent_1_title, R.id.widget_recent_1_artist,
            ),
            TrackIds(
                R.id.widget_recent_2, R.id.widget_recent_2_cover, R.id.widget_recent_2_cover_tile,
                R.id.widget_recent_2_cover_note, R.id.widget_recent_2_title, R.id.widget_recent_2_artist,
            ),
            TrackIds(
                R.id.widget_recent_3, R.id.widget_recent_3_cover, R.id.widget_recent_3_cover_tile,
                R.id.widget_recent_3_cover_note, R.id.widget_recent_3_title, R.id.widget_recent_3_artist,
            ),
        )
    }
}

/** 居中裁成正方形并切圆角：Android 12 之前的 RemoteViews 不能裁剪 View，只能画进图里。 */
private fun Bitmap.rounded(sizePx: Int, radiusRatio: Float): Bitmap {
    val scale = sizePx.toFloat() / minOf(width, height)
    val shader = BitmapShader(this, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(
            Matrix().apply {
                setScale(scale, scale)
                postTranslate((sizePx - width * scale) / 2f, (sizePx - height * scale) / 2f)
            },
        )
    }
    val output = createBitmap(sizePx, sizePx)
    val radius = sizePx * radiusRatio
    Canvas(output).drawRoundRect(
        0f, 0f, sizePx.toFloat(), sizePx.toFloat(), radius, radius,
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader },
    )
    return output
}
