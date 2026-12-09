package com.rzh.valo.ui.home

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rzh.valo.data.MatchItem
import com.rzh.valo.data.MatchStatus
import com.rzh.valo.data.formatCnDateWithWeekday
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.ValoLargeTitle
import com.rzh.valo.ui.ValoPageLayout
import com.rzh.valo.ui.ValoTabPage
import com.rzh.valo.ui.components.MatchCard
import com.rzh.valo.ui.components.OnResumeEffect
import com.rzh.valo.ui.components.SkeletonBlock
import com.rzh.valo.ui.components.SkeletonMatchCard
import com.rzh.valo.ui.components.rememberSkeletonPulse
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.scaffold.GlasmioPullToRefreshBox
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalContentPadding
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalEdgeToEdge
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    onOpenMatch: (String) -> Unit,
    // 悬浮底栏高度：让列表末项能滚出栏顶
    bottomPadding: Dp,
) {
    val container = LocalAppContainer.current
    val viewModel: HomeViewModel = viewModel(key = "home") {
        HomeViewModel(container.repository, container.settingsStore)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var nowMs by remember { mutableLongStateOf(com.rzh.valo.data.nowMillis()) }

    // 有未开赛场次时按分钟推进时钟，避免倒计时标签停留在旧值
    LaunchedEffect(state.scheduled.isNotEmpty()) {
        if (!state.scheduled.isNotEmpty()) return@LaunchedEffect
        nowMs = com.rzh.valo.data.nowMillis()
        while (true) {
            delay(60_000L)
            nowMs = com.rzh.valo.data.nowMillis()
        }
    }

    // 回到前台时静默再验证，进程存活的热启动不再滞留旧数据
    OnResumeEffect {
        nowMs = com.rzh.valo.data.nowMillis()
        viewModel.onResume()
    }

    // 每次回到本页（切回页签 / 从详情返回）同样静默再验证；是否真正联网由 TTL 决定
    LaunchedEffect(Unit) {
        nowMs = com.rzh.valo.data.nowMillis()
        viewModel.onResume()
    }

    // 冷启动命中快照时跳过骨架：短延迟内数据就绪则完全不显示骨架卡片
    var skeletonVisible by remember { mutableStateOf(false) }
    LaunchedEffect(state.loading) {
        if (state.loading) {
            delay(200)
            skeletonVisible = true
        } else {
            skeletonVisible = false
        }
    }

    ValoTabPage(title = "今天", bottomPadding = bottomPadding) { layout ->
        GlasmioPullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = layout.padding.calculateTopPadding()),
        ) {
            when {
                state.loading -> HomeSkeleton(state, viewModel, layout, showCards = skeletonVisible)
                state.error != null && !state.hasMatches -> HomeError(
                    message = state.error!!,
                    onRetry = { viewModel.refresh() },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(layout.padding),
                )
                else -> HomeContent(state, viewModel, onOpenMatch, layout, nowMs)
            }
        }
    }
}

/** 加载骨架：标题与筛选项等控件直接渲染；数据卡片占位延迟出现，缓存秒开时不闪骨架 */
@Composable
private fun HomeSkeleton(
    state: HomeUiState,
    viewModel: HomeViewModel,
    layout: ValoPageLayout,
    showCards: Boolean,
) {
    val pulse = rememberSkeletonPulse()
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
        item(key = "date") { DateLine(state.date) }
        item(key = "hero") { HeroHeader(state, viewModel) }
        if (showCards) {
            item(key = "section_0") {
                Box(
                    Modifier
                        .padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
                        .height(25.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    SkeletonBlock(Modifier.size(64.dp, 18.dp), pulse)
                }
            }
            items(count = 4, key = { "card_$it" }) { SkeletonMatchCard(pulse) }
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    viewModel: HomeViewModel,
    onOpenMatch: (String) -> Unit,
    layout: ValoPageLayout,
    nowMs: Long,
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
        item(key = "date") { DateLine(state.date) }
        item(key = "hero") { HeroHeader(state, viewModel) }

        if (!state.hasMatches) {
            item(key = "empty") { EmptyToday() }
            return@LazyColumn
        }

        val filter = state.filter
        val shownSections = listOf(
            Triple(MatchStatus.LIVE, "进行中", state.live),
            Triple(MatchStatus.SCHEDULED, "未开始", state.scheduled),
            Triple(MatchStatus.FINISHED, "已结束", state.finished),
        ).filter { filter == null || it.first == filter }

        shownSections.forEach { (status, title, matches) ->
            section(
                key = "s$status",
                title = title,
                matches = matches,
                nowMs = nowMs,
                onOpenMatch = onOpenMatch,
            )
        }

        if (shownSections.all { it.third.isEmpty() }) {
            item(key = "filterEmpty") {
                Text(
                    "该状态下今天没有比赛",
                    style = GlasmioTheme.textStyles.body,
                    color = GlasmioTheme.colors.secondaryContent,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun LazyListScope.section(
    key: String,
    title: String,
    matches: List<MatchItem>,
    nowMs: Long,
    onOpenMatch: (String) -> Unit,
) {
    if (matches.isEmpty()) return
    item(key = "header_$key") {
        SectionTitle(title, count = matches.size)
    }
    items(matches, key = { "home_${key}_${it.id}" }) { match ->
        MatchCard(
            item = match,
            onClick = { onOpenMatch(match.id) },
            showCountdown = true,
            nowMillis = nowMs,
        )
    }
}

@Composable
private fun DateLine(date: kotlinx.datetime.LocalDate) {
    Text(
        formatCnDateWithWeekday(date),
        style = GlasmioTheme.textStyles.subheadline,
        color = GlasmioTheme.colors.secondaryContent,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    )
}

@Composable
private fun HeroHeader(state: HomeUiState, viewModel: HomeViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SummaryChip(
            label = "进行中",
            count = state.live.size,
            selected = state.filter == MatchStatus.LIVE,
            onClick = { viewModel.toggleFilter(MatchStatus.LIVE) },
        )
        SummaryChip(
            label = "未开始",
            count = state.scheduled.size,
            selected = state.filter == MatchStatus.SCHEDULED,
            onClick = { viewModel.toggleFilter(MatchStatus.SCHEDULED) },
        )
        SummaryChip(
            label = "已结束",
            count = state.finished.size,
            selected = state.filter == MatchStatus.FINISHED,
            onClick = { viewModel.toggleFilter(MatchStatus.FINISHED) },
        )
    }
}

/** 状态筛选胶囊：选中为强调玻璃，计数为 0 且未选中时置灰禁点（避免进入空筛选态） */
@Composable
private fun SummaryChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    GlasmioButton(
        onClick = onClick,
        enabled = count > 0 || selected,
        emphasis = if (selected) GlassEmphasis.Prominent else GlassEmphasis.Regular,
        size = GlasmioButtonSize.Medium,
    ) {
        Text(label, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(4.dp))
        Text("$count")
    }
}

@Composable
private fun SectionTitle(title: String, count: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp),
    ) {
        Text(
            title,
            style = GlasmioTheme.textStyles.title3,
            fontWeight = FontWeight.SemiBold,
            color = GlasmioTheme.colors.content,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            "$count",
            style = GlasmioTheme.textStyles.footnote,
            color = GlasmioTheme.colors.secondaryContent,
        )
    }
}

@Composable
private fun EmptyToday() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 96.dp),
    ) {
        Text(
            "今天没有比赛",
            style = GlasmioTheme.textStyles.title3,
            color = GlasmioTheme.colors.secondaryContent,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "近期比赛会显示在赛程中",
            style = GlasmioTheme.textStyles.body,
            color = GlasmioTheme.colors.secondaryContent,
        )
    }
}

@Composable
private fun HomeError(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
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
