package com.rzh.valo.ui.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rzh.valo.ui.BindValoBottomAction
import com.rzh.valo.ui.BindValoHeaderActions
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.LocalValoBodyPadding
import com.rzh.valo.ui.ValoBottomAction
import com.rzh.valo.ui.ValoLargeTitle
import com.rzh.valo.ui.ValoPageLayout
import com.rzh.valo.ui.ValoTabPage
import com.rzh.valo.ui.components.DateRangePickerDialog
import com.rzh.valo.ui.components.MatchCard
import com.rzh.valo.ui.components.OnResumeEffect
import com.rzh.valo.ui.components.SkeletonDayHeader
import com.rzh.valo.ui.components.SkeletonMatchCard
import com.rzh.valo.ui.components.rememberSkeletonPulse
import com.rzh.valo.ui.components.skeletonRegionSemantics
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableAction
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableConfiguration
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableView
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderAction
import io.github.neoruaa.glasmio.scaffold.GlasmioPullToRefreshBox
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalContentPadding
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalEdgeToEdge
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioFlingBehavior
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import coil3.compose.LocalPlatformContext
import com.rzh.valo.data.ValoImagePrefetcher
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
fun ScheduleScreen(
    onOpenMatch: (String) -> Unit,
    onOpenScheduleFilter: () -> Unit,
    onOpenTournaments: () -> Unit,
    bottomPadding: Dp,
) {
    val container = LocalAppContainer.current
    val viewModel: ScheduleViewModel = viewModel(key = "schedule") {
        ScheduleViewModel(container.repository, container.settingsStore)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 回到前台时静默再验证，进程存活的热启动不再滞留旧数据
    OnResumeEffect { viewModel.onResume() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showDatePicker by remember { mutableStateOf(false) }

    val todayIndex = remember(state.days) {
        state.days.indexOfFirst { it.isToday }.takeIf { it >= 0 }
    }
    val platformContext = LocalPlatformContext.current
    LaunchedEffect(state.days, todayIndex) {
        if (state.days.isEmpty()) return@LaunchedEffect
        val startDay = (todayIndex ?: 0).coerceAtLeast(0)
        val upcoming = state.days.drop(startDay).flatMap { it.matches }
        val targets = upcoming.ifEmpty { state.days.flatMap { it.matches } }
        ValoImagePrefetcher.prefetchMatchLogos(platformContext, targets)
    }
    val customWindow = state.isCustomWindow
    // item.offset 相对列表容器顶端（屏幕物理顶端），顶栏下沿对应 contentPadding 的 top 值
    val topBarBottomPx = with(LocalDensity.current) {
        LocalValoBodyPadding.current.calculateTopPadding().toPx()
    }
    val awayFromTopThresholdPx = with(LocalDensity.current) { 24.dp.toPx() }
    val showJumpToTodayOrTop by remember(state.days, todayIndex, topBarBottomPx, awayFromTopThresholdPx) {
        derivedStateOf {
            val visible = listState.layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) {
                false
            } else if (todayIndex != null) {
                val todayKey = "day_${state.days[todayIndex].date}"
                val todayItem = visible.firstOrNull { it.key == todayKey }
                // 今天分组头滚进顶栏模糊区（或暂在屏外下方）时出现；今天在屏幕上可见时不显示
                todayItem == null || todayItem.offset + todayItem.size <= topBarBottomPx
            } else {
                // 今天无比赛分组时退化为回到顶部：滚离列表起点后显示
                listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > awayFromTopThresholdPx
            }
        }
    }
    val todayTarget = todayIndex
    BindValoBottomAction(
        when {
            customWindow -> ValoBottomAction(
                iconName = "arrow.uturn.backward",
                label = "回到近期",
                onClick = { viewModel.backToDefault() },
            )
            todayTarget != null && showJumpToTodayOrTop -> ValoBottomAction(
                iconName = "scope",
                label = "回到今天",
                onClick = {
                    scope.launch { listState.animateScrollToItem(headerOffset(state, todayTarget)) }
                },
            )
            todayTarget == null && showJumpToTodayOrTop -> ValoBottomAction(
                iconName = "chevron.up",
                label = "回到顶部",
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
            )
            else -> null
        },
    )

    BindValoHeaderActions(
        listOf(
            GlasmioHeaderAction(
                key = "schedule.tournaments",
                visualKey = SfSymbol.Layers.systemName,
                contentDescription = "赛事",
                onClick = onOpenTournaments,
            ) {
                SfIcon(SfSymbol.Layers, null, tint = GlasmioTheme.colors.accent)
            },
            GlasmioHeaderAction(
                key = "schedule.date",
                visualKey = "calendar",
                contentDescription = "选择日期",
                onClick = { showDatePicker = true },
            ) {
                SfIcon("calendar", null, tint = GlasmioTheme.colors.accent)
            },
        ),
    )

    ValoTabPage(title = "赛程", bottomPadding = bottomPadding, listState = listState) { layout ->
        GlasmioPullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = layout.padding.calculateTopPadding()),
        ) {
            when {
                state.loading -> ScheduleSkeleton(layout)
                state.error != null && state.days.isEmpty() -> ErrorPane(
                    message = state.error!!,
                    onRetry = { viewModel.refresh() },
                    modifier = Modifier.fillMaxSize().padding(layout.padding),
                )
                else -> ScheduleList(
                    state = state,
                    layout = layout,
                    onOpenMatch = onOpenMatch,
                    onOpenScheduleFilter = onOpenScheduleFilter,
                )
            }
        }
        DateRangePickerDialog(
            visible = showDatePicker,
            initialStart = state.customStart,
            initialEnd = state.customEnd,
            onConfirm = { start, end ->
                viewModel.setCustomRange(start, end)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

/** 加载骨架：与 [ScheduleList] 相同的大标题、间距与日期头高度，比赛卡占位不跳版；独立列表状态避免滚动位置截断 */
@Composable
internal fun ScheduleSkeleton(layout: ValoPageLayout, pulse: State<Float> = rememberSkeletonPulse()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .glasmioHorizontalEdgeToEdge()
            .consumeWindowInsets(layout.padding)
            .skeletonRegionSemantics("正在加载赛程"),
        contentPadding = glasmioHorizontalContentPadding(layout.padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") { ValoLargeTitle(layout.title, layout.collapseProgress) }
        item(key = "day_0") { SkeletonDayHeader(pulse, 144.dp) }
        items(count = 2, key = { "card_a_$it" }) { SkeletonMatchCard(pulse) }
        item(key = "day_1") { SkeletonDayHeader(pulse, 116.dp) }
        items(count = 2, key = { "card_b_$it" }) { SkeletonMatchCard(pulse) }
    }
}

/** 目标日期头在 LazyColumn 中的 index：大标题占 1 项，每天占「日期头 + 当日场次」项 */
private fun headerOffset(state: ScheduleUiState, dayIndex: Int): Int =
    1 + state.days.take(dayIndex).sumOf { it.matches.size + 1 }

@Composable
private fun ScheduleList(
    state: ScheduleUiState,
    layout: ValoPageLayout,
    onOpenMatch: (String) -> Unit,
    onOpenScheduleFilter: () -> Unit,
) {
    LazyColumn(
        state = layout.listState,
        flingBehavior = rememberGlasmioFlingBehavior(),
        modifier = Modifier
            .fillMaxSize()
            .glasmioHorizontalEdgeToEdge()
            .consumeWindowInsets(layout.padding),
        contentPadding = glasmioHorizontalContentPadding(layout.padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") { ValoLargeTitle(layout.title, layout.collapseProgress) }

        if (state.days.isEmpty()) {
            item(key = "empty") {
                val configuration = if (state.filterActive) {
                    GlasmioContentUnavailableConfiguration.search("当前过滤条件下暂无比赛").copy(
                        button = GlasmioContentUnavailableAction("调整过滤", onOpenScheduleFilter),
                    )
                } else {
                    GlasmioContentUnavailableConfiguration.empty("该时间段内暂无比赛")
                }
                GlasmioContentUnavailableView(configuration, Modifier.padding(vertical = 32.dp))
            }
            return@LazyColumn
        }

        state.days.forEach { day ->
            item(key = "day_${day.date}") { DayHeader(day) }
            items(day.matches, key = { it.id }) { match ->
                MatchCard(
                    item = match,
                    onClick = { onOpenMatch(match.id) },
                )
            }
        }
    }
}

@Composable
private fun DayHeader(day: DayGroup) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Text(
            if (day.isToday) "今天" else com.rzh.valo.data.formatCnDateWithWeekday(day.date),
            style = GlasmioTheme.textStyles.body,
            color = GlasmioTheme.colors.accent,
            fontWeight = FontWeight.SemiBold,
        )
        if (day.isToday) {
            Spacer(Modifier.width(6.dp))
            Text(
                com.rzh.valo.data.formatCnDateWithWeekday(day.date),
                style = GlasmioTheme.textStyles.body,
                color = GlasmioTheme.colors.secondaryContent,
            )
        }
    }
}

@Composable
private fun ErrorPane(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
    ) {
        Text(
            message,
            style = GlasmioTheme.textStyles.body,
            color = GlasmioTheme.colors.secondaryContent,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        GlasmioButton(onClick = onRetry, size = GlasmioButtonSize.Medium) {
            Text("重试")
        }
    }
}
