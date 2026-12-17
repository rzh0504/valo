package com.rzh.valo

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rzh.valo.data.ThemeMode
import com.rzh.valo.ui.App
import com.rzh.valo.ui.DeepLinkState
import com.rzh.valo.ui.theme.ValoPalette
import com.rzh.valo.widget.updateAllScheduleWidgets

class MainActivity : ComponentActivity() {

    /** 小组件点击比赛行时携带的 match_id，导航到详情后清空 */
    private val deepLink = DeepLinkState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 仅首次创建时消费深链 extra：旋转等重建时 intent 仍带着同一 extra，
        // 重复读取会把用户再次导航到详情页
        if (savedInstanceState == null) {
            deepLink.pendingMatchId = intent?.getStringExtra(EXTRA_MATCH_ID)
        }
        val app = application as ValoApplication
        val appContext = applicationContext
        val contentHost = requireViewById<View>(android.R.id.content)
        setContent {
            // 冷启动首帧 WindowInsets 尚未分发到 Compose 时，状态栏/导航栏高度为 0dp，
            // 直接渲染骨架屏会在下一帧 insets 到达时整体下跳；等首次 insets 分发后再挂载内容
            val systemBarInsets = WindowInsets.systemBars
            var insetsDispatched by remember { mutableStateOf(false) }
            DisposableEffect(contentHost) {
                val showContent = Runnable { insetsDispatched = true }
                contentHost.setOnApplyWindowInsetsListener { host, insets ->
                    host.setOnApplyWindowInsetsListener(null)
                    host.post(showContent)
                    host.onApplyWindowInsets(insets)
                }
                contentHost.requestApplyInsets()
                onDispose {
                    contentHost.setOnApplyWindowInsetsListener(null)
                    contentHost.removeCallbacks(showContent)
                }
            }
            // onCreate 里的一次性 enableEdgeToEdge 只按当时系统配置决定状态栏图标深浅，
            // 之后切主题不会再跟上；这里按解析后的深色状态（应用内覆盖优先）实时刷新系统栏
            val themeMode by app.container.settingsStore.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
            val darkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                )
                onDispose {}
            }
            if (!insetsDispatched) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            if (darkTheme) ValoPalette.GroupedBackgroundDark else ValoPalette.GroupedBackgroundLight,
                        )
                        .consumeWindowInsets(systemBarInsets),
                )
            } else {
                App(
                    container = app.container,
                    versionName = BuildConfig.VERSION_NAME,
                    deepLink = deepLink,
                    onWidgetDataChanged = { updateAllScheduleWidgets(appContext) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_MATCH_ID)?.let { deepLink.pendingMatchId = it }
    }

    companion object {
        const val EXTRA_MATCH_ID = "match_id"
    }
}
