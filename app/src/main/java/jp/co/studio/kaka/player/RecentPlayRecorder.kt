package jp.co.studio.kaka.player

import jp.co.studio.kaka.di.DefaultDispatcher
import jp.co.studio.kaka.domain.model.Music
import jp.co.studio.kaka.domain.model.RecentTrack
import jp.co.studio.kaka.domain.repository.RecentPlayRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** 为最近播放的歌存一份本地封面（签名地址 1 小时后就失效，之后没法再下载）。 */
interface TrackCoverCache {
    suspend fun ensureCover(music: Music)
}

/**
 * 从播放状态里记下最近播放，并提供给小组件「是否正在播放」。
 *
 * [isPlaying] 只在内存里、不落盘：进程被杀时来不及写「已停止」，落盘的话小组件会一直显示「正在播放」；
 * 放在内存里，进程重新起来时自然就是 false。
 */
@Singleton
class RecentPlayRecorder @Inject constructor(
    private val repository: RecentPlayRepository,
    private val coverCache: TrackCoverCache,
    @DefaultDispatcher dispatcher: CoroutineDispatcher,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    /** 由 [MediaControllerRepositoryImpl] 启动时调用一次（反过来依赖的话，小组件唤醒进程时也会把播放服务拉起来）。 */
    fun attach(uiState: Flow<PlayerUiState>) {
        scope.launch {
            // 进度每 200ms 变一次，先去掉它再去抖，否则播放中永远等不到静默期
            uiState.map { Snapshot(it.currentMusic, it.isPlaying, it.playbackState) }
                .distinctUntilChanged()
                .let { @OptIn(FlowPreview::class) it.debounce(SETTLE_MS) }
                .collect(::onSettled)
        }
    }

    private suspend fun onSettled(snapshot: Snapshot) {
        val music = snapshot.music
        // 加载完才算数：放不出来、被自动跳过的歌不进记录
        val loaded = snapshot.isPlaying || snapshot.playbackState == PlaybackState.READY
        if (music != null && loaded) {
            repository.record(RecentTrack(music.id, music.title, music.artist?.name))
            scope.launch { coverCache.ensureCover(music) }
        }
        _isPlaying.value = when {
            music == null -> false
            // 切歌、拖进度时会短暂缓冲，沿用之前的状态，免得小组件在「正在播放 / 上次播放」之间闪
            snapshot.playbackState == PlaybackState.BUFFERING -> _isPlaying.value || snapshot.isPlaying
            else -> snapshot.isPlaying
        }
    }

    private data class Snapshot(val music: Music?, val isPlaying: Boolean, val playbackState: PlaybackState)

    companion object {
        /** 切歌时状态会连续变几次，等它稳定下来再处理。 */
        const val SETTLE_MS = 300L
    }
}
