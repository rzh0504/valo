package com.rzh.valo.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import kotlinx.datetime.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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

    private val _state = MutableStateFlow(HomeUiState())
    val state = _state.asStateFlow()
    private var items: List<MatchItem> = emptyList()
    private var filterSettings = ScheduleFilterSettings()
    private var filterMeta: Map<String, TournamentFilterMeta> = emptyMap()
    private var loadJob: Job? = null
    /** 上次发起联网加载的时间，作为回前台是否再验证的依据 */
    private var lastRequestedAt = 0L
    /** 过滤设置与赛事元数据就绪前不渲染，避免冷启动先闪出未过滤的赛程 */
    private var filterReady = false
    /** 已有可展示的数据或已确认当天空态；false 时才显示加载指示器 */
    private var firstDataReady = false

    init {
        // 冷启动先画上次落盘的可见列表，不等设置流与元数据；空列表也是有效状态
        viewModelScope.launch {
            val today = todayCn()
            val cached = repository.cachedHomeSnapshot(today.toString())
            if (cached != null && !filterReady) {
                items = cached
                firstDataReady = true
                recompute(today, loading = false, error = null)
            }
        }
        viewModelScope.launch {
            settingsStore.scheduleFilterSettings.collectLatest { settings ->
                filterSettings = settings
                if (filterReady) recompute() else prepareFilter()
            }
        }
    }

    private suspend fun prepareFilter() {
        val cachedMeta = runCatchingCancellable { repository.cachedFilterMeta() }.getOrNull()
        if (cachedMeta == null) {
            // 首次安装没有元数据快照：等联网结果（失败则为空映射，过滤自动降级）
            filterMeta = runCatchingCancellable { repository.tournamentFilterMeta() }.getOrDefault(emptyMap())
        } else {
            filterMeta = cachedMeta
            fetchFilterMeta()
        }
        filterReady = true
        loadCached()
    }

    /** 下拉刷新：强制绕过接口层缓存并显示下拉指示器 */
    fun refresh() = loadInternal(force = true)

    /** 回到前台：距上次发起加载超过接口层缓存 TTL 时静默再验证，覆盖进程存活的热启动 */
    fun onResume() {
        if (!filterReady) return
        if (nowMillis() - lastRequestedAt > MatchRepository.WINDOW_TTL) {
            loadInternal(force = false)
        }
    }

    /** 点击汇总胶囊切换筛选；再次点击取消筛选回到全部 */
    fun toggleFilter(status: Int) {
        _state.update { it.copy(filter = if (it.filter == status) null else status) }
    }

    /** 打开页面先画进程内缓存/快照保证秒开，随后总是静默联网再验证；接口层 TTL 会把短时间内的重复请求去重 */
    private fun loadCached() {
        lastRequestedAt = nowMillis()
        viewModelScope.launch {
            val today = todayCn()
            val start = today.startOfDayMillis()
            val end = today.plusDays(1).startOfDayMillis()
            // 进程内缓存比磁盘快照新且无需 IO，页面重建时优先画它
            val memory = repository.cachedHomeMemory().filter { it.startTime in start until end }
            val initial: List<MatchItem>? = if (memory.isNotEmpty()) {
                memory
            } else {
                repository.cachedHomeSnapshot(today.toString())
            }
            if (initial != null) {
                items = initial
                firstDataReady = true
                recompute(today, loading = false, error = null)
            }
            loadInternal(force = false)
        }
    }

    /** 联网拉取；[force] 为 true 表示用户手动下拉（绕过接口层缓存并显示下拉指示器） */
    private fun loadInternal(force: Boolean) {
        lastRequestedAt = nowMillis()
        loadJob?.cancel()
        fetchFilterMeta()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = !firstDataReady, refreshing = force, error = null) }
            try {
                val today = todayCn()
                val start = today.startOfDayMillis()
                val end = today.plusDays(1).startOfDayMillis()
                items = repository.schedule(start, end, force)
                repository.saveHomeMemory(items)
                // 快照保存当前过滤后的可见列表，冷启动原样展示，不依赖设置与元数据的读取
                repository.saveHomeSnapshot(
                    items.filterBySchedule(filterMeta, filterSettings),
                    today.toString(),
                )
                firstDataReady = true
                recompute(today, loading = false, refreshing = false, error = null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logWarn("valo", "首页赛程加载失败", e)
                firstDataReady = true
                _state.update { it.copy(loading = false, refreshing = false, error = "网络请求失败，请下拉重试") }
            }
        }
    }

    /** 赛事过滤元数据（tournament_id → 系列/赛区），刷新失败时保留已有元数据 */
    private fun fetchFilterMeta() {
        viewModelScope.launch {
            runCatchingCancellable { repository.tournamentFilterMeta() }.getOrNull()?.let {
                filterMeta = it
                recompute()
            }
        }
    }

    private fun recompute(
        date: LocalDate = _state.value.date,
        loading: Boolean? = null,
        refreshing: Boolean? = null,
        error: String? = _state.value.error,
    ) {
        val filtered = items.filterBySchedule(filterMeta, filterSettings)
        _state.update {
            it.copy(
                date = date,
                loading = loading ?: it.loading,
                refreshing = refreshing ?: it.refreshing,
                error = error,
                live = filtered.filter { m -> m.status == MatchStatus.LIVE }.sortedBy { m -> m.startTime },
                scheduled = filtered.filter { m -> m.status == MatchStatus.SCHEDULED }.sortedBy { m -> m.startTime },
                finished = filtered.filter { m -> m.status == MatchStatus.FINISHED }.sortedByDescending { m -> m.startTime },
            )
        }
    }
}
