package jp.co.studio.kaka

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import jp.co.studio.kaka.domain.model.resolveAppTheme
import jp.co.studio.kaka.ui.navigation.LunaRoot
import jp.co.studio.kaka.ui.settings.SettingsViewModel
import jp.co.studio.kaka.ui.theme.LunaTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** 从小组件点进来、还没处理的「打开播放页」请求。 */
    private var openPlayerRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 旋转重建、从「最近任务」恢复时系统会带着旧 intent 再来一次，不能当成又点了一次小组件
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) handleIntent(intent)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()
            val themeId by settingsViewModel.themeId.collectAsStateWithLifecycle()
            val theme = resolveAppTheme(themeMode, themeId, systemDark = isSystemInDarkTheme())

            // 状态栏 / 导航栏图标的深浅要跟着「主题」走，而不是跟着系统：
            // 手动选了浅色主题、系统却是深色（或反过来）时，默认的 enableEdgeToEdge() 会让时钟和电量图标和背景同色。
            DisposableEffect(theme.isDark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { theme.isDark },
                    navigationBarStyle = SystemBarStyle.auto(
                        lightScrim = Color.argb(0xE6, 0xFF, 0xFF, 0xFF),
                        darkScrim = Color.argb(0x80, 0x1B, 0x1B, 0x1B),
                    ) { theme.isDark },
                )
                onDispose {}
            }

            LunaTheme(theme = theme) {
                LunaRoot(
                    openPlayerRequested = openPlayerRequested,
                    onOpenPlayerHandled = { openPlayerRequested = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        if (intent.action == ACTION_OPEN_PLAYER) openPlayerRequested = true
    }

    companion object {
        private const val ACTION_OPEN_PLAYER = "jp.co.studio.kaka.action.OPEN_PLAYER"

        /** 小组件的点击：App 已经开着就回到原来的界面，不新建一份。 */
        fun openPlayerIntent(context: Context): Intent = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_PLAYER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
