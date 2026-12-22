package jp.co.studio.kaka

import android.app.Application
import android.content.res.Configuration as ResConfiguration
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import jp.co.studio.kaka.widget.NowPlayingWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class LunaApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    /** Lazy：它依赖 SessionManager（要打开加密存储），放到后台线程再创建，不拖慢启动。 */
    @Inject
    lateinit var widgetUpdater: Lazy<NowPlayingWidgetUpdater>

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        scope.launch { widgetUpdater.get().observe() }
    }

    /** 系统深浅色或 App 语言变了，小组件要跟着重画。 */
    override fun onConfigurationChanged(newConfig: ResConfiguration) {
        super.onConfigurationChanged(newConfig)
        scope.launch { widgetUpdater.get().refresh() }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
