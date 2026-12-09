package com.rzh.valo.ui.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.BindValoHeaderActions
import com.rzh.valo.ui.ValoPinnedTabPage
import com.rzh.valo.ui.components.DateRangePickerDialog
import com.rzh.valo.ui.components.MatchCard
import com.rzh.valo.ui.components.OnResumeEffect
import com.rzh.valo.ui.components.SkeletonBlock
import com.rzh.valo.ui.components.SkeletonMatchCard
import com.rzh.valo.ui.components.rememberSkeletonPulse
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderAction
import io.github.neoruaa.glasmio.scaffold.GlasmioPullToRefreshBox
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalContentPadding
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalEdgeToEdge
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

@Composable
fun ScheduleScreen(
    onOpenMatch: (String) -> Unit,
    onOpenScheduleFilter: () -> Unit,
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
    var scrolledToToday by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(state.days, scrolledToToday) {
        if (!scrolledToToday && state.days.isNotEmpty()) {
            val index = state.days.indexOfFirst { it.isToday }
            val target = if (index >= 0) index else {
                state.days.indexOfFirst { !it.date.isBeforeToday() }
            }
            if (target > 0) {
                listState.scrollToItem(headerOffset(state, target))
            }
            scrolledToToday = true
        }
    }

    BindValoHeaderActions(
        listOf(
            GlasmioHeaderAction(
                key = "schedule.filter",
                visualKey = "line.3.horizontal.decrease",
                contentDescription = "赛程过滤",
                onClick = onOpenScheduleFilter,
            ) {
                SfIcon(
                    "line.3.horizontal.decrease",
                    null,
                    tint = if (state.filterActive) {
                        GlasmioTheme.colors.accent
                    } else {
                        GlasmioTheme.colors.content
                    },
                )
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

    ValoPinnedTabPage(
        bottomPadding = bottomPadding,
        listState = listState,
        pinned = {
            val showDivider by remember { derivedStateOf { listState.canScrollBackward } }
            Column(Modifier.fillMaxWidth()) {
                // 日期区间指示器：固定在标题下方，不随列表滚动
                ScheduleFilterRow(
                    state = state,
                    viewModel = viewModel,
                    onBackToDefault = {
                        scrolledToToday = false
                        viewModel.backToDefault()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp),
                )
                if (showDivider) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(GlasmioTheme.colors.separator),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            when {
                state.loading -> ScheduleSkeleton(padding)

                else -> GlasmioPullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = { viewModel.refresh() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (state.error != null && state.days.isEmpty()) {
                        ErrorPane(
                            message = state.error!!,
                            onRetry = { viewModel.refresh() },
                            modifier = Modifier.fillMaxSize().padding(padding),
                        )
                    } else {
                        ScheduleList(
                            state = state,
                            listState = listState,
                            padding = padding,
                            onOpenMatch = onOpenMatch,
                            onOpenScheduleFilter = onOpenScheduleFilter,
                        )
                    }
                }
            }
            TodayFab(
                state = state,
                listState = listState,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = bottomPadding + 12.dp),
            )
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

private fun LocalDate.isBeforeToday(): Boolean = this < com.rzh.valo.data.todayCn()

/** 加载骨架：周切换条固定展示，含日期头 + 比赛卡占位，与 [ScheduleList] 逐项对齐不闪动 */
@Composable
private fun ScheduleSkeleton(padding: PaddingValues) {
    val pulse = rememberSkeletonPulse()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .glasmioHorizontalEdgeToEdge()
            .consumeWindowInsets(padding),
        contentPadding = glasmioHorizontalContentPadding(
            PaddingValues(
                start = io.github.neoruaa.glasmio.core.IosPageHorizontalPadding,
                end = io.github.neoruaa.glasmio.core.IosPageHorizontalPadding,
                bottom = padding.calculateBottomPadding(),
            ),
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "day_0") {
            Box(Modifier.height(34.dp), contentAlignment = Alignment.CenterStart) {
                SkeletonBlock(Modifier.size(112.dp, 16.dp), pulse)
            }
        }
        items(count = 2, key = { "card_a_$it" }) { SkeletonMatchCard(pulse) }
        item(key = "day_1") {
            Box(Modifier.height(34.dp), contentAlignment = Alignment.CenterStart) {
                SkeletonBlock(Modifier.size(96.dp, 16.dp), pulse)
            }
        }
        items(count = 2, key = { "card_b_$it" }) { SkeletonMatchCard(pulse) }
    }
}

/** 目标日期头在 LazyColumn 中的 index：每天占「日期头 + 当日场次」项 */
private fun headerOffset(state: ScheduleUiState, dayIndex: Int): Int =
    state.days.take(dayIndex).sumOf { it.matches.size + 1 }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScheduleList(
    state: ScheduleUiState,
    listState: androidx.compose.foundation.lazy.LazyListState,
    padding: PaddingValues,
    onOpenMatch: (String) -> Unit,
    onOpenScheduleFilter: () -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .glasmioHorizontalEdgeToEdge()
            .consumeWindowInsets(padding),
        contentPadding = glasmioHorizontalContentPadding(
            PaddingValues(
                start = io.github.neoruaa.glasmio.core.IosPageHorizontalPadding,
                end = io.github.neoruaa.glasmio.core.IosPageHorizontalPadding,
                bottom = padding.calculateBottomPadding(),
            ),
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.days.isEmpty()) {
            item(key = "empty") {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (state.filterActive) "当前过滤条件下暂无比赛" else "该时间段内暂无比赛",
                            style = GlasmioTheme.textStyles.body,
                            color = GlasmioTheme.colors.secondaryContent,
                        )
                        if (state.filterActive) {
                            Spacer(Modifier.height(8.dp))
                            GlasmioButton(
                                onClick = onOpenScheduleFilter,
                                size = GlasmioButtonSize.Small,
                            ) {
                                Text("调整过滤")
                            }
                        }
                    }
                }
            }
        }

        state.days.forEach { day ->
            stickyHeader(key = "day_${day.date}") { DayHeader(day) }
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
            // 吸顶时遮住下方的卡片，必须是不透明底色
            .background(GlasmioTheme.colors.groupedBackground)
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

/** 滚离今天后显示的悬浮按钮：点击回到今天的日期头 */
@Composable
private fun TodayFab(
    state: ScheduleUiState,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val todayIndex = remember(state.days) {
        state.days.indexOfFirst { it.isToday }.takeIf { it >= 0 }
    }
    val visible by remember(state.days, todayIndex) {
        derivedStateOf {
            // 布局信息未就绪的首帧不显示，避免进页时 FAB 闪现
            todayIndex != null &&
                listState.layoutInfo.visibleItemsInfo.isNotEmpty() &&
                listState.layoutInfo.visibleItemsInfo.none { it.key == "day_${state.days[todayIndex].date}" }
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.8f),
        exit = fadeOut() + scaleOut(targetScale = 0.8f),
        modifier = modifier,
    ) {
        GlasmioButton(
            onClick = {
                todayIndex?.let {
                    scope.launch { listState.animateScrollToItem(headerOffset(state, it)) }
                }
            },
            emphasis = GlassEmphasis.Prominent,
            size = GlasmioButtonSize.Medium,
        ) {
            SfIcon("calendar", null)
            Spacer(Modifier.width(6.dp))
            Text("回到今天")
        }
    }
}

/** 日期区间指示器：周平移 + 时间窗展示（日期选择在顶栏右上角） */
@Composable
private fun ScheduleFilterRow(
    state: ScheduleUiState,
    viewModel: ScheduleViewModel,
    onBackToDefault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            GlasmioIconButton(onClick = { viewModel.shiftWeek(-1) }, enabled = state.canShiftWeek) {
                SfIcon("chevron.left", "上一周")
            }
            Text(
                state.windowLabel,
                style = GlasmioTheme.textStyles.body,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            GlasmioIconButton(onClick = { viewModel.shiftWeek(1) }, enabled = state.canShiftWeek) {
                SfIcon("chevron.right", "下一周")
            }
        }
        if (!state.isDefaultWindow) {
            Text(
                if (state.customStart != null) "自定义区间 · 点击回到近期" else "点击回到近期",
                style = GlasmioTheme.textStyles.footnote,
                color = GlasmioTheme.colors.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onBackToDefault)
                    .padding(vertical = 6.dp),
                textAlign = TextAlign.Center,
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
