package com.rzh.valo.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rzh.valo.data.DEFAULT_HIDDEN_SERIES
import com.rzh.valo.data.DEFAULT_SCHEDULE_ZONES
import com.rzh.valo.data.MatchItem
import com.rzh.valo.data.MatchRepository
import com.rzh.valo.data.MatchStatus
import com.rzh.valo.data.ScheduleFilterSettings
import com.rzh.valo.data.SettingsStore
import com.rzh.valo.data.TournamentFilterMeta
import com.rzh.valo.data.filterBySchedule
import com.rzh.valo.data.nowMillis
import com.rzh.valo.data.plusDays
import com.rzh.valo.data.startOfDayMillis
import com.rzh.valo.data.todayCn
import com.rzh.valo.util.logWarn
import com.rzh.valo.util.runCatchingCancellable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

data class HomeUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val date: LocalDate = todayCn(),
    val live: List<MatchItem> = emptyList(),
    val scheduled: List<MatchItem> = emptyList(),
    val finished: List<MatchItem> = emptyList(),
    /** 当前筛选的比赛状态；null 表示全部 */
    val filter: Int? = null,
) {
    val total: Int get() = live.size + scheduled.size + finished.size
    val hasMatches: Boolean get() = total > 0
}

class HomeViewModel(
    private val repository: MatchRepository,
    settingsStore: SettingsStore,
) : ViewModel() {

    private var filterSettings = ScheduleFilterSettings(
        hiddenSeries = DEFAULT_HIDDEN_SERIES,
        zones = DEFAULT_SCHEDULE_ZONES,
    )
    private var filterMeta: Map<String, TournamentFilterMeta> = repository.peekFilterMeta().orEmpty()
    private var settingsReady = false
    /** 已过滤的冷启动快照（直接展示，不再二次过滤） */
    private var snapshotDisplayItems: List<MatchItem>? = null
    /** 原始未过滤的今日赛程（来自联网、进程内热缓存或跨天赛程兜底） */
    private var rawItems: List<MatchItem>? = null
    private var hasFreshNetworkData = false
    private var firstDataReady = false
    private var loadJob: Job? = null
    /** 上次发起联网加载的时间，作为回前台是否再验证的依据 */
    private var lastRequestedAt = 0L

    private val _state: MutableStateFlow<HomeUiState> = run {
        val today = todayCn()
        val warm = repository.peekHomeWarm(today.toString())
        if (warm != null) {
            firstDataReady = true
            val visible = if (warm.alreadyFiltered) {
                snapshotDisplayItems = warm.items
                warm.items
            } else {
                rawItems = warm.items
                warm.items.filterBySchedule(filterMeta, filterSettings)
            }
            MutableStateFlow(buildUiState(today, visible, loading = false))
        } else {
            MutableStateFlow(HomeUiState(loading = true, date = today))
        }
    }
    val state = _state.asStateFlow()

    init {
        // 1. 内存未预热命中时，优先读极小的 home_snapshot.json（跨天时自动从赛程快照兜底）
        if (!firstDataReady) {
            viewModelScope.launch {
                val today = todayCn()
                val warm = repository.loadHomeWarm(
                    day = today.toString(),
                    startTime = today.startOfDayMillis(),
                    endTime = today.plusDays(1).startOfDayMillis(),
                )
                if (warm != null && !hasFreshNetworkData) {
                    if (warm.alreadyFiltered) {
                        snapshotDisplayItems = warm.items
                    } else {
                        rawItems = warm.items
                    }
                    firstDataReady = true
                    recompute(today, loading = false, error = null)
                }
            }
        }

        // 2. 立即并发发起今日赛程联网请求（复用 Application 预热的单飞请求，不等设置与元数据）
        loadInternal(force = false)

        // 3. 并发监听过滤设置与拉取过滤元数据；就绪后对原始赛程实时重算并更新快照
        viewModelScope.launch {
            settingsStore.scheduleFilterSettings.collectLatest { settings ->
                filterSettings = settings
                settingsReady = true
                if (rawItems != null) {
                    recompute()
                    persistSnapshotIfReady()
                }
            }
        }
        viewModelScope.launch {
            if (filterMeta.isEmpty()) {
                runCatchingCancellable { repository.cachedFilterMeta() }.getOrNull()?.let { cached ->
                    filterMeta = cached
                    if (rawItems != null) {
                        recompute()
                        persistSnapshotIfReady()
                    }
                }
            }
            runCatchingCancellable { repository.tournamentFilterMeta() }.getOrNull()?.let { latest ->
                if (latest != filterMeta) {
                    filterMeta = latest
                    if (rawItems != null) {
                        recompute()
                        persistSnapshotIfReady()
                    }
                }
            }
        }
    }

    /** 下拉刷新：强制绕过接口层缓存并显示下拉指示器 */
    fun refresh() = loadInternal(force = true)

    /** 回到前台：距上次发起加载超过接口层缓存 TTL 时静默再验证，覆盖进程存活的热启动 */
    fun onResume() {
        if (nowMillis() - lastRequestedAt > MatchRepository.WINDOW_TTL) {
            loadInternal(force = false)
        }
    }

    /** 点击汇总胶囊切换筛选；再次点击取消筛选回到全部 */
    fun toggleFilter(status: Int) {
        _state.update { it.copy(filter = if (it.filter == status) null else status) }
    }

    /** 联网拉取；[force] 为 true 表示用户手动下拉（绕过接口层缓存并显示下拉指示器） */
    private fun loadInternal(force: Boolean) {
        lastRequestedAt = nowMillis()
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = !firstDataReady, refreshing = force, error = null) }
            try {
                val today = todayCn()
                val start = today.startOfDayMillis()
                val end = today.plusDays(1).startOfDayMillis()
                val fetched = repository.schedule(start, end, force)
                rawItems = fetched
                snapshotDisplayItems = null
                hasFreshNetworkData = true
                firstDataReady = true
                repository.saveHomeMemory(fetched, today.toString())
                recompute(today, loading = false, refreshing = false, error = null)
                persistSnapshotIfReady(today)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logWarn("valo", "首页赛程加载失败", e)
                firstDataReady = true
                _state.update { it.copy(loading = false, refreshing = false, error = "网络请求失败，请下拉重试") }
            }
        }
    }

    private fun persistSnapshotIfReady(date: LocalDate = _state.value.date) {
        val raw = rawItems ?: return
        if (!settingsReady) return
        val visible = raw.filterBySchedule(filterMeta, filterSettings)
        viewModelScope.launch {
            repository.saveHomeSnapshot(visible, date.toString())
        }
    }

    private fun recompute(
        date: LocalDate = _state.value.date,
        loading: Boolean? = null,
        refreshing: Boolean? = null,
        error: String? = _state.value.error,
    ) {
        val visible = rawItems?.filterBySchedule(filterMeta, filterSettings)
            ?: snapshotDisplayItems
            ?: emptyList()
        _state.update {
            buildUiState(
                date = date,
                visible = visible,
                loading = loading ?: it.loading,
                refreshing = refreshing ?: it.refreshing,
                error = error,
                filter = it.filter,
            )
        }
    }

    private fun buildUiState(
        date: LocalDate,
        visible: List<MatchItem>,
        loading: Boolean,
        refreshing: Boolean = false,
        error: String? = null,
        filter: Int? = null,
    ): HomeUiState = HomeUiState(
        loading = loading,
        refreshing = refreshing,
        error = error,
        date = date,
        live = visible.filter { it.status == MatchStatus.LIVE }.sortedBy { it.startTime },
        scheduled = visible.filter { it.status == MatchStatus.SCHEDULED }.sortedBy { it.startTime },
        finished = visible.filter { it.status == MatchStatus.FINISHED }.sortedByDescending { it.startTime },
        filter = filter,
    )
}
