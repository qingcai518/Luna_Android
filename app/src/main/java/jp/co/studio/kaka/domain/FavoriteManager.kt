package jp.co.studio.kaka.domain

import jp.co.studio.kaka.di.MainDispatcher
import jp.co.studio.kaka.domain.repository.FavoriteRepository
import jp.co.studio.kaka.util.ApiResult
import jp.co.studio.kaka.util.UiText
import jp.co.studio.kaka.util.toUiText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class FavoriteState(
    val ids: Set<Long> = emptySet(),
    /** 是否已从服务器取到过；没取到时不要显示「0 首」。 */
    val isLoaded: Boolean = false,
    /** 还没得到服务器确认的目标状态；不为空时服务器上的列表可能还是旧的。 */
    val pending: Map<Long, Boolean> = emptyMap(),
)

/**
 * 「我喜欢」的唯一状态来源（对应 iOS 的 FavoriteManager）。点心形时先改界面再发请求，失败了改回来；
 * 同一首歌同时只发一个请求，连点时等前一个回来再补发，避免请求乱序。
 * 登录后自动取一次，登出时清空。所有状态都在主线程上改，只能从主线程调用。
 */
@Singleton
class FavoriteManager(
    private val repository: FavoriteRepository,
    isLoggedIn: Flow<Boolean>,
    dispatcher: CoroutineDispatcher,
) {
    @Inject
    constructor(
        repository: FavoriteRepository,
        sessionManager: SessionManager,
        @MainDispatcher dispatcher: CoroutineDispatcher,
    ) : this(repository, sessionManager.isLoggedIn, dispatcher)

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    /** 当前账号的请求；登出时整个取消，之前账号的结果全部作废。 */
    private val requests = SupervisorJob(scope.coroutineContext[Job])
    private val inFlight = mutableSetOf<Long>()

    private val _state = MutableStateFlow(FavoriteState())
    val state: StateFlow<FavoriteState> = _state.asStateFlow()

    /** 没能保存、状态已改回时的提示。 */
    private val _errors = MutableSharedFlow<UiText>(extraBufferCapacity = 1)
    val errors: SharedFlow<UiText> = _errors.asSharedFlow()

    init {
        scope.launch {
            isLoggedIn.collect { loggedIn -> if (loggedIn) refresh() else reset() }
        }
    }

    fun refresh() {
        scope.launch(requests) {
            val result = repository.getIds()
            if (result is ApiResult.Success) {
                _state.update { state ->
                    val ids = state.pending.entries.fold(result.data.toSet()) { ids, (id, favorite) -> ids.with(id, favorite) }
                    state.copy(ids = ids, isLoaded = true)
                }
            }
        }
    }

    fun setFavorite(musicId: Long, isFavorite: Boolean) {
        if (isFavorite == musicId in _state.value.ids) return
        _state.update { it.copy(ids = it.ids.with(musicId, isFavorite), pending = it.pending + (musicId to isFavorite)) }
        sync(musicId)
    }

    private fun sync(musicId: Long) {
        if (!inFlight.add(musicId)) return
        scope.launch(requests) {
            while (true) {
                val target = _state.value.pending[musicId] ?: break
                val result = repository.setFavorite(musicId, target)
                val isLatest = _state.value.pending[musicId] == target
                if (result is ApiResult.Success) {
                    if (!isLatest) continue
                    _state.update { it.copy(pending = it.pending - musicId) }
                } else {
                    // 失败说明服务器还是相反的状态；用户若已经点回去，正好一致，不用再发
                    _state.update {
                        it.copy(ids = if (isLatest) it.ids.with(musicId, !target) else it.ids, pending = it.pending - musicId)
                    }
                    if (isLatest) _errors.tryEmit(result.toUiText())
                }
                break
            }
            inFlight.remove(musicId)
        }
    }

    private fun reset() {
        requests.cancelChildren()
        inFlight.clear()
        _state.value = FavoriteState()
    }

    private fun Set<Long>.with(musicId: Long, favorite: Boolean): Set<Long> = if (favorite) this + musicId else this - musicId
}
