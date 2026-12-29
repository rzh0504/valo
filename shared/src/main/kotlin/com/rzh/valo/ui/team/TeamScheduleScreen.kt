package com.rzh.valo.ui.team

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rzh.valo.data.formatCnDate
import com.rzh.valo.data.minusMonths
import com.rzh.valo.data.todayCn
import com.rzh.valo.ui.BindValoHeaderActions
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.Route
import com.rzh.valo.ui.ValoLazyDetailPage
import com.rzh.valo.ui.components.DateRangePickerDialog
import com.rzh.valo.ui.components.MatchCard
import com.rzh.valo.ui.components.OnResumeEffect
import com.rzh.valo.ui.schedule.ScheduleFilter
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableAction
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableConfiguration
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableView
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderAction
import io.github.neoruaa.glasmio.scaffold.GlasmioProgressIndicator
import io.github.neoruaa.glasmio.scaffold.GlasmioPullToRefreshBox
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalContentPadding
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalEdgeToEdge
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioFlingBehavior
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioSearchBar
import io.github.neoruaa.glasmio.ui.GlasmioSheetToolbarButton
import io.github.neoruaa.glasmio.ui.GlasmioSheetTopToolbar
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetContentPadding
import androidx.compose.runtime.State
import com.kyant.shapes.Capsule
import com.rzh.valo.ui.components.SkeletonBlock
import com.rzh.valo.ui.components.SkeletonDayHeader
import com.rzh.valo.ui.components.SkeletonMatchCard
import com.rzh.valo.ui.components.rememberSkeletonPulse
import com.rzh.valo.ui.components.skeletonRegionSemantics
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
fun TeamScheduleScreen(
    route: Route.TeamSchedule,
    bottomPadding: Dp,
    onOpenMatch: (String) -> Unit,
    onOpenTournament: (String, String) -> Unit = { _, _ -> },
) {
    val container = LocalAppContainer.current
    val viewModel: TeamScheduleViewModel = viewModel(key = "teamsched_${route.teamId}") {
        TeamScheduleViewModel(container.repository, route.teamId, route.name, route.short, route.icon.takeIf { it.isNotBlank() })
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 回到前台时静默再验证，与赛程页保持一致
    OnResumeEffect { viewModel.onResume() }
    val listState = rememberLazyListState()
    var showFilterSheet by remember { mutableStateOf(false) }
    var showRangePicker by remember { mutableStateOf(false) }

    // 滚动接近列表尾部时自动向历史回溯（仅默认"全部"视图生效）
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= 0 && last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd) { if (nearEnd) viewModel.loadMore() }

    BindValoHeaderActions(
        listOf(
            GlasmioHeaderAction(
                key = "team.schedule.filter",
                visualKey = "line.3.horizontal.decrease",
                contentDescription = "筛选",
                onClick = { showFilterSheet = true },
            ) {
                SfIcon(
                    "line.3.horizontal.decrease",
                    null,
                    tint = if (state.hasActiveFilters) {
                        GlasmioTheme.colors.accent
                    } else {
                        GlasmioTheme.colors.content
                    },
                )
            },
        ),
    )

    ValoLazyDetailPage(bottomPadding = bottomPadding, listState = listState) { padding, _ ->
        when {
            state.loading || (state.loadingMore && state.groups.isEmpty() && state.tabs.isEmpty()) -> TeamScheduleSkeleton(padding)

            state.error != null && state.groups.isEmpty() -> ErrorPane(
                modifier = Modifier.fillMaxSize().padding(padding),
                message = state.error!!,
                onRetry = viewModel::retry,
            )

            else -> GlasmioPullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize(),
                indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
            ) {
                TeamList(state, listState, viewModel, onOpenMatch, onOpenTournament, padding)
            }
        }

        FilterSheet(
            visible = showFilterSheet,
            state = state,
            viewModel = viewModel,
            onPickCustomRange = {
                showFilterSheet = false
                showRangePicker = true
            },
            onDismiss = { showFilterSheet = false },
        )
        DateRangePickerDialog(
            visible = showRangePicker,
            initialStart = state.rangeStart,
            initialEnd = state.rangeEnd,
            onConfirm = { start, end ->
                viewModel.setRange("custom", "${formatCnDate(start)} – ${formatCnDate(end)}", start, end)
                showRangePicker = false
            },
            onDismiss = { showRangePicker = false },
        )
    }
}

/** 战队赛程首屏骨架：独立列表状态，复用比赛骨架卡与日期头 */
@Composable
internal fun TeamScheduleSkeleton(
    padding: PaddingValues,
    pulse: State<Float> = rememberSkeletonPulse(),
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = rememberLazyListState(),
        modifier = modifier
            .fillMaxSize()
            .glasmioHorizontalEdgeToEdge()
            .consumeWindowInsets(padding)
            .skeletonRegionSemantics("正在加载战队赛程"),
        contentPadding = glasmioHorizontalContentPadding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "tabs") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            ) {
                SkeletonBlock(Modifier.size(58.dp, 28.dp), pulse, Capsule())
                SkeletonBlock(Modifier.size(96.dp, 28.dp), pulse, Capsule())
                SkeletonBlock(Modifier.size(84.dp, 28.dp), pulse, Capsule())
            }
        }
        item(key = "day_0") { SkeletonDayHeader(pulse, 124.dp, verticalPadding = 0.dp) }
        items(count = 2, key = { "a_$it" }) { SkeletonMatchCard(pulse) }
        item(key = "day_1") { SkeletonDayHeader(pulse, 116.dp, verticalPadding = 0.dp) }
        items(count = 2, key = { "b_$it" }) { SkeletonMatchCard(pulse) }
    }
}

/** 切赛事 Tab / 日期区间且列表为空时的骨架：上方真实 TournamentTabs 保留 */
@Composable
private fun TeamScheduleInlineSkeleton(pulse: State<Float> = rememberSkeletonPulse()) {
    Column(
        modifier = Modifier.fillMaxWidth().skeletonRegionSemantics("正在加载比赛"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SkeletonDayHeader(pulse, 124.dp, verticalPadding = 0.dp)
        repeat(2) { SkeletonMatchCard(pulse) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TeamList(
    state: TeamScheduleUiState,
    listState: LazyListState,
    viewModel: TeamScheduleViewModel,
    onOpenMatch: (String) -> Unit,
    onOpenTournament: (String, String) -> Unit,
    padding: PaddingValues,
) {
    LazyColumn(
        state = listState,
        flingBehavior = rememberGlasmioFlingBehavior(),
        modifier = Modifier
            .fillMaxSize()
            .glasmioHorizontalEdgeToEdge()
            .consumeWindowInsets(padding),
        contentPadding = glasmioHorizontalContentPadding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "tabs") { TournamentTabs(state, viewModel, onOpenTournament) }

        if (state.groups.isEmpty()) {
            if (state.loadingMore) {
                item(key = "loading_more") { TeamScheduleInlineSkeleton() }
            } else {
                item(key = "empty") { EmptyPane(state, viewModel) }
            }
        } else {
            state.groups.forEach { group ->
                item(key = "day_${group.date}") { GroupHeader(group) }
                items(group.matches, key = { it.id }) { match ->
                    MatchCard(
                        item = match,
                        onClick = { onOpenMatch(match.id) },
                    )
                }
            }
            item(key = "footer") { ListFooter(state, viewModel) }
        }
    }
}

/** 赛事 tab：全部 + 该战队出现过的赛事（按最近一场时间倒序）；选中赛事时可进入赛事主页 */
@Composable
private fun TournamentTabs(
    state: TeamScheduleUiState,
    viewModel: TeamScheduleViewModel,
    onOpenTournament: (String, String) -> Unit,
) {
    if (state.tabs.isEmpty()) return
    Column {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        ) {
            item(key = "all") {
                FilterChip(
                    label = "全部",
                    selected = state.selectedTabId == null,
                    onClick = { viewModel.selectTab(null) },
                )
            }
            items(state.tabs, key = { it.tournamentId }) { tab ->
                FilterChip(
                    label = tab.label,
                    selected = state.selectedTabId == tab.tournamentId,
                    onClick = { viewModel.selectTab(tab.tournamentId) },
                )
            }
        }
        val selectedTab = state.tabs.find { it.tournamentId == state.selectedTabId }
        if (selectedTab != null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                GlasmioButton(
                    onClick = { onOpenTournament(selectedTab.tournamentId, selectedTab.label) },
                    size = GlasmioButtonSize.Small,
                ) {
                    Text("查看「${selectedTab.label}」赛事主页")
                }
            }
        }
    }
}

/** Glasmio 筛选胶囊：选中为强调玻璃 */
@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    GlasmioButton(
        onClick = onClick,
        emphasis = if (selected) GlassEmphasis.Prominent else GlassEmphasis.Regular,
        size = GlasmioButtonSize.Small,
    ) {
        Text(
            label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 统一筛选弹层：对手搜索 + 比赛状态 + 时间范围（赛事筛选在页面的 tab 行） */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(
    visible: Boolean,
    state: TeamScheduleUiState,
    viewModel: TeamScheduleViewModel,
    onPickCustomRange: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf(TextFieldValue(state.query)) }
    LaunchedEffect(visible, state.query) {
        if (visible && query.text != state.query) {
            query = TextFieldValue(state.query)
        }
    }
    val hasSheetFilters = state.statusFilter != ScheduleFilter.ALL ||
        state.query.isNotBlank() ||
        state.rangeStart != null
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        visible = visible,
        title = "筛选",
        fitContent = true,
        topBar = {
            GlasmioSheetTopToolbar(
                title = "筛选",
                navigation = if (hasSheetFilters) {
                    {
                        GlasmioButton(
                            onClick = {
                                query = TextFieldValue("")
                                viewModel.resetSheetFilters()
                            },
                            size = GlasmioButtonSize.Small,
                        ) {
                            Text("重置")
                        }
                    }
                } else {
                    null
                },
                actions = {
                    GlasmioSheetToolbarButton(onClick = onDismiss) {
                        SfIcon("xmark", "关闭")
                    }
                },
            )
        },
    ) {
        val sheetPadding = LocalGlasmioSheetContentPadding.current
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                // 顶栏悬浮在内容上方，内容需让出顶栏高度
                .padding(top = sheetPadding.calculateTopPadding(), bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlasmioSearchBar(
                query = query,
                onQueryChange = {
                    query = it
                    viewModel.setQuery(it.text)
                },
                active = true,
                onActiveChange = {},
                onClose = {
                    query = TextFieldValue("")
                    viewModel.setQuery("")
                },
                placeholder = "搜索对手或赛事",
                closeContentDescription = "清空搜索",
            )
            Column {
                Text(
                    "比赛状态",
                    style = GlasmioTheme.textStyles.footnote,
                    color = GlasmioTheme.colors.secondaryContent,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        label = "全部",
                        selected = state.statusFilter == ScheduleFilter.ALL,
                        onClick = { viewModel.setStatusFilter(ScheduleFilter.ALL) },
                    )
                    FilterChip(
                        label = "未开始",
                        selected = state.statusFilter == ScheduleFilter.SCHEDULED,
                        onClick = { viewModel.setStatusFilter(ScheduleFilter.SCHEDULED) },
                    )
                    FilterChip(
                        label = "已结束",
                        selected = state.statusFilter == ScheduleFilter.FINISHED,
                        onClick = { viewModel.setStatusFilter(ScheduleFilter.FINISHED) },
                    )
                }
            }
            Column {
                Text(
                    "时间范围",
                    style = GlasmioTheme.textStyles.footnote,
                    color = GlasmioTheme.colors.secondaryContent,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val today = todayCn()
                    FilterChip(
                        label = "不限",
                        selected = state.rangePreset == null,
                        onClick = { viewModel.setRange(null, null, null, null) },
                    )
                    FilterChip(
                        label = "近3个月",
                        selected = state.rangePreset == "3m",
                        onClick = {
                            viewModel.setRange("3m", "近3个月", today.minusMonths(3), today)
                        },
                    )
                    FilterChip(
                        label = "今年",
                        selected = state.rangePreset == "year",
                        onClick = {
                            viewModel.setRange(
                                "year",
                                "今年",
                                kotlinx.datetime.LocalDate(today.year, 1, 1),
                                kotlinx.datetime.LocalDate(today.year, 12, 31),
                            )
                        },
                    )
                    FilterChip(
                        label = "去年",
                        selected = state.rangePreset == "last",
                        onClick = {
                            val y = today.year - 1
                            viewModel.setRange(
                                "last",
                                "去年",
                                kotlinx.datetime.LocalDate(y, 1, 1),
                                kotlinx.datetime.LocalDate(y, 12, 31),
                            )
                        },
                    )
                    FilterChip(
                        label = "自定义…",
                        selected = state.rangePreset == "custom",
                        onClick = onPickCustomRange,
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(group: TeamMatchGroup) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (group.isToday) {
            Text(
                "今天",
                style = GlasmioTheme.textStyles.body,
                color = GlasmioTheme.colors.accent,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            com.rzh.valo.data.formatCnDateWithWeekday(group.date),
            style = GlasmioTheme.textStyles.body,
            color = if (group.isToday) {
                GlasmioTheme.colors.secondaryContent
            } else {
                GlasmioTheme.colors.accent
            },
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ListFooter(state: TeamScheduleUiState, viewModel: TeamScheduleViewModel) {
    when {
        state.loadingMore -> Box(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) { GlasmioProgressIndicator() }

        // 赛事/范围视图的数据已完整，无需加载更多
        state.rangeStart != null || state.selectedTabId != null -> Unit

        state.endReached -> Text(
            "已经翻到最早的比赛了",
            style = GlasmioTheme.textStyles.body,
            color = GlasmioTheme.colors.secondaryContent,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        )

        else -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            GlasmioButton(onClick = viewModel::loadMore, size = GlasmioButtonSize.Small) {
                Text("加载更早的比赛")
            }
        }
    }
}

@Composable
private fun EmptyPane(state: TeamScheduleUiState, viewModel: TeamScheduleViewModel) {
    val base = if (state.hasActiveFilters) {
        GlasmioContentUnavailableConfiguration.search(
            text = "没有符合条件的比赛",
            secondaryText = "试试调整筛选条件或搜索关键词",
        )
    } else {
        GlasmioContentUnavailableConfiguration.empty("没有符合条件的比赛")
    }
    // 仅默认视图能继续向历史回溯
    val canLoadEarlier = state.rangeStart == null && state.selectedTabId == null && !state.endReached
    GlasmioContentUnavailableView(
        if (canLoadEarlier) {
            base.copy(button = GlasmioContentUnavailableAction("加载更早的比赛", viewModel::loadMore))
        } else {
            base
        },
        Modifier.padding(vertical = 24.dp),
    )
}

@Composable
private fun ErrorPane(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(32.dp),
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
