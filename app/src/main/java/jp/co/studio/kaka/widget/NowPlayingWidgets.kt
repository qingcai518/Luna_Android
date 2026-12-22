package jp.co.studio.kaka.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 两个入口只是添加时的默认大小不同（选择器里能直接看到小号和中号），画法完全一样，都可以拖动改大小。
 * 平时的更新由 [NowPlayingWidgetUpdater] 主动推送；这里只处理系统发起的更新（添加、重启、改大小、定时兜底）。
 */
abstract class NowPlayingWidget : AppWidgetProvider() {

    @Inject
    lateinit var updater: NowPlayingWidgetUpdater

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) = refresh()

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?,
    ) = refresh()

    private fun refresh() {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                updater.refresh()
            } finally {
                pending.finish()
            }
        }
    }
}

@AndroidEntryPoint
class NowPlayingSmallWidget : NowPlayingWidget()

@AndroidEntryPoint
class NowPlayingMediumWidget : NowPlayingWidget()
