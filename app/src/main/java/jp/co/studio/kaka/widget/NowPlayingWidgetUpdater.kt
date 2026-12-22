package jp.co.studio.kaka.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import jp.co.studio.kaka.domain.SessionManager
import jp.co.studio.kaka.domain.repository.RecentPlayRepository
import jp.co.studio.kaka.domain.repository.SettingsRepository
import jp.co.studio.kaka.player.RecentPlayRecorder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** 播放记录、播放状态、主题、登录状态有变化时，把最新内容推给桌面上的小组件。 */
@Singleton
class NowPlayingWidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    sessionManager: SessionManager,
    recentPlayRepository: RecentPlayRepository,
    recentPlayRecorder: RecentPlayRecorder,
    settingsRepository: SettingsRepository,
    private val coverStore: WidgetCoverStore,
    private val renderer: NowPlayingWidgetRenderer,
) {
    private val mutex = Mutex()

    private val state: Flow<WidgetState> = combine(
        sessionManager.isLoggedIn,
        recentPlayRepository.recentTracks,
        recentPlayRecorder.isPlaying,
        settingsRepository.themeMode,
        settingsRepository.themeId,
        ::buildWidgetState,
    )

    /** App 启动时调用一次，之后一直监听。 */
    suspend fun observe() {
        combine(state, coverStore.revision, ::Pair).distinctUntilChanged().collect { refresh() }
    }

    /** 立即按最新状态重画。状态在锁里读，保证后画的一定是更新的内容。 */
    suspend fun refresh() = mutex.withLock {
        val current = state.first()
        val tracks = (current.content as? WidgetState.Content.Tracks)?.let { listOf(it.current) + it.recent }.orEmpty()
        coverStore.retainOnly(tracks.map { it.id }.toSet())

        val manager = AppWidgetManager.getInstance(context) ?: return@withLock
        PROVIDERS.forEach { provider ->
            manager.getAppWidgetIds(ComponentName(context, provider)).forEach { id ->
                manager.updateAppWidget(id, renderer.render(current, manager.getAppWidgetOptions(id)))
            }
        }
    }

    private companion object {
        val PROVIDERS = listOf(NowPlayingSmallWidget::class.java, NowPlayingMediumWidget::class.java)
    }
}
