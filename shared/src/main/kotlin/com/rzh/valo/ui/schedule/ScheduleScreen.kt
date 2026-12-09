package com.rzh.valo.ui.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.rzh.valo.ui.ValoLargeTitle
import com.rzh.valo.ui.ValoPageLayout
import com.rzh.valo.ui.ValoTabPage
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
import kotlinx.coroutines.launch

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
    var showDatePicker by remember { mutableStateOf(false) }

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
        TodayFab(
            state = state,
            listState = listState,
            onBackToDefault = { viewModel.backToDefault() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = bottomPadding + 12.dp),
        )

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

/** 加载骨架：与 [ScheduleList] 相同的标题与大标题位置，含日期头 + 比赛卡占位，不闪动 */
@Composable
private fun ScheduleSkeleton(layout: ValoPageLayout) {
    val pulse = rememberSkeletonPulse()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .glasmioHorizontalEdgeToEdge()
            .consumeWindowInsets(layout.padding),
        contentPadding = glasmioHorizontalContentPadding(layout.padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") { ValoLargeTitle(layout.title, layout.collapseProgress) }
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

/** 悬浮按钮：滚离今天后回到今天；自定义区间下常驻，点击回到默认的近程窗口 */
@Composable
private fun TodayFab(
    state: ScheduleUiState,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onBackToDefault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val todayIndex = remember(state.days) {
        state.days.indexOfFirst { it.isToday }.takeIf { it >= 0 }
    }
    val scrolledPastToday by remember(state.days, todayIndex) {
        derivedStateOf {
            // 布局信息未就绪的首帧不显示，避免进页时 FAB 闪现
            todayIndex != null &&
                listState.layoutInfo.visibleItemsInfo.isNotEmpty() &&
                listState.layoutInfo.visibleItemsInfo.none { it.key == "day_${state.days[todayIndex].date}" }
        }
    }
    val customWindow = state.isCustomWindow
    AnimatedVisibility(
        visible = customWindow || scrolledPastToday,
        enter = fadeIn() + scaleIn(initialScale = 0.8f),
        exit = fadeOut() + scaleOut(targetScale = 0.8f),
        modifier = modifier,
    ) {
        GlasmioButton(
            onClick = {
                if (customWindow) {
                    onBackToDefault()
                } else {
                    todayIndex?.let {
                        scope.launch { listState.animateScrollToItem(headerOffset(state, it)) }
                    }
                }
            },
            emphasis = GlassEmphasis.Prominent,
            size = GlasmioButtonSize.Medium,
        ) {
            SfIcon("calendar", null)
            Spacer(Modifier.width(6.dp))
            Text(if (customWindow) "回到近期" else "回到今天")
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
