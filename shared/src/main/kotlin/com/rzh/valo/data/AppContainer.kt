package com.rzh.valo.data

import com.rzh.valo.util.runCatchingCancellable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 依赖容器：应用启动时构造一次并持有。
 */
class AppContainer(filesDir: String) {
    val settingsStore: SettingsStore = SettingsStore.create(filesDir)
    val teamLogos: TeamLogoStore = TeamLogoStore(filesDir)
    val repository: MatchRepository = MatchRepository(
        api = HaojiaoApi(),
        store = SnapshotStore(filesDir),
        teamLogos = teamLogos,
    )

    private val warmUpScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 冷启动抢跑预热（在 Application.onCreate 调用）：
     * 并行把首页小快照与过滤元数据读入内存，并提前发出今日赛程请求（TtlCache 单飞复用），
     * 让 HomeViewModel 构造时直接同步命中内存、首帧即出数据。
     */
    fun warmUpHome() {
        val today = todayCn()
        val day = today.toString()
        val start = today.startOfDayMillis()
        val end = today.plusDays(1).startOfDayMillis()
        warmUpScope.launch {
            runCatchingCancellable { teamLogos.ensureLoaded() }
        }
        warmUpScope.launch {
            runCatchingCancellable { repository.loadHomeWarm(day, start, end) }
        }
        warmUpScope.launch {
            runCatchingCancellable { repository.cachedFilterMeta() }
        }
        warmUpScope.launch {
            runCatchingCancellable { repository.schedule(start, end, force = false) }
        }
    }
}
