package com.rzh.valo.ui.tournament

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rzh.valo.data.MatchStatus
import com.rzh.valo.data.TOURNAMENT_LEVELS
import com.rzh.valo.data.TOURNAMENT_ZONE_OPTIONS
import com.rzh.valo.data.TournamentItem
import com.rzh.valo.data.TournamentZones
import com.rzh.valo.data.epochToLocalDate
import com.rzh.valo.ui.BindValoHeaderActions
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.ValoLazyDetailPage
import com.rzh.valo.ui.components.OnResumeEffect
import com.rzh.valo.ui.components.SkeletonBlock
import com.rzh.valo.ui.components.TeamLogo
import com.rzh.valo.ui.components.ValoCard
import com.rzh.valo.ui.components.rememberSkeletonPulse
import com.rzh.valo.ui.components.squircleShape
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray4
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableConfiguration
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableView
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderAction
import io.github.neoruaa.glasmio.scaffold.GlasmioPullToRefreshBox
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalContentPadding
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalEdgeToEdge
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioFlingBehavior
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioSheetToolbarButton
import io.github.neoruaa.glasmio.ui.GlasmioSheetTopToolbar
import io.github.neoruaa.glasmio.ui.GlasmioSwitch
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetContentPadding
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/** 该列表筛选是否有偏离默认设置（用于入口高亮） */
private fun TournamentListUiState.filterActive(): Boolean =
    zone != TournamentZones.ALL || level != null || year != null || status != 0

/** 赛事列表（赛程页右上角入口推入）：按年份分组，弹层筛选，点击进入赛事详情 */
@Composable
fun TournamentListScreen(
    onOpenTournament: (String, String) -> Unit,
    bottomPadding: Dp,
) {
    val container = LocalAppContainer.current
    val viewModel: TournamentListViewModel = viewModel(key = "tournament_list") {
        TournamentListViewModel(container.repository, container.settingsStore)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnResumeEffect { viewModel.onResume() }
    var showFilterSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    BindValoHeaderActions(
        listOf(
            GlasmioHeaderAction(
                key = "tournaments.filter",
                visualKey = "line.3.horizontal.decrease",
                contentDescription = "筛选",
                onClick = { showFilterSheet = true },
            ) {
                SfIcon(
                    "line.3.horizontal.decrease",
                    null,
                    tint = if (state.filterActive()) {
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
            state.loading -> TournamentSkeleton(padding, listState)

            else -> GlasmioPullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier.fillMaxSize(),
                indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
            ) {
                if (state.error != null && state.items.isEmpty()) {
                    ErrorPane(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        message = state.error!!,
                        onRetry = { viewModel.refresh() },
                    )
                } else {
                    TournamentList(state, padding, listState, onOpenTournament)
                }
            }
        }

        FilterSheet(
            visible = showFilterSheet,
            state = state,
            viewModel = viewModel,
            onDismiss = { showFilterSheet = false },
        )
    }
}

/** 筛选弹层：赛区 / 等级 / 年份 / 状态 + 顶栏「保存筛选」（对齐号角网页赛事页，全为客户端过滤） */
@Composable
private fun FilterSheet(
    visible: Boolean,
    state: TournamentListUiState,
    viewModel: TournamentListViewModel,
    onDismiss: () -> Unit,
) {
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        visible = visible,
        title = "筛选",
        fitContent = true,
        topBar = {
            GlasmioSheetTopToolbar(
                title = "筛选",
                navigation = if (state.filterActive()) {
                    {
                        GlasmioButton(
                            onClick = { viewModel.resetFilters() },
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "保存筛选",
                    style = GlasmioTheme.textStyles.body,
                )
                Spacer(Modifier.weight(1f))
                GlasmioSwitch(
                    checked = state.saveFilters,
                    onCheckedChange = { viewModel.setSaveFilters(it) },
                )
            }
            FilterSection("赛区") {
                item(key = "zone_all") {
                    FilterChip("全部", state.zone == TournamentZones.ALL) {
                        viewModel.selectZone(TournamentZones.ALL)
                    }
                }
                items(TOURNAMENT_ZONE_OPTIONS, key = { it.label }) { option ->
                    FilterChip(option.label, state.zone == option.zone) { viewModel.selectZone(option.zone) }
                }
            }
            FilterSection("等级") {
                item(key = "level_all") {
                    FilterChip("全部", state.level == null) { viewModel.selectLevel(null) }
                }
                items(TOURNAMENT_LEVELS, key = { "level_$it" }) { level ->
                    FilterChip("${level}级", state.level == level) { viewModel.selectLevel(level) }
                }
            }
            FilterSection("年份") {
                item(key = "year_all") {
                    FilterChip("全部", state.year == null) { viewModel.selectYear(null) }
                }
                items(state.yearOptions, key = { "year_$it" }) { year ->
                    FilterChip("$year", state.year == year) { viewModel.selectYear(year) }
                }
            }
            FilterSection("状态") {
                items(
                    listOf(
                        0 to "全部",
                        MatchStatus.SCHEDULED to "未开始",
                        MatchStatus.LIVE to "进行中",
                        MatchStatus.FINISHED to "已结束",
                    ),
                    key = { it.second },
                ) { (value, label) ->
                    FilterChip(label, state.status == value) { viewModel.selectStatus(value) }
                }
            }
        }
    }
}

/** 一行筛选：左侧维度标签 + 横向滚动胶囊（单行不换行） */
@Composable
private fun FilterSection(label: String, chips: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = GlasmioTheme.textStyles.footnote,
            color = GlasmioTheme.colors.secondaryContent,
            modifier = Modifier.width(36.dp),
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
            modifier = Modifier.weight(1f),
            content = chips,
        )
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
        )
    }
}

/** 加载骨架：含年份头 + 赛事卡占位，加载完成时不跳版 */
@Composable
private fun TournamentSkeleton(padding: PaddingValues, listState: LazyListState) {
    val pulse = rememberSkeletonPulse()
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .glasmioHorizontalEdgeToEdge()
            .consumeWindowInsets(padding),
        contentPadding = glasmioHorizontalContentPadding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "year_0") {
            Box(Modifier.height(34.dp), contentAlignment = Alignment.CenterStart) {
                SkeletonBlock(Modifier.size(56.dp, 16.dp), pulse)
            }
        }
        items(count = 5, key = { "card_$it" }) { SkeletonTournamentCard(pulse) }
    }
}

/** 赛事骨架卡：行高与结构对齐 [TournamentCard]，加载完成时不跳版 */
@Composable
private fun SkeletonTournamentCard(pulse: androidx.compose.runtime.State<Float>) {
    ValoCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(40.dp),
            ) {
                SkeletonBlock(Modifier.size(36.dp), pulse, squircleShape(8.dp))
                Spacer(Modifier.width(10.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(16.dp), pulse, squircleShape(4.dp))
                    SkeletonBlock(Modifier.fillMaxWidth(0.3f).height(12.dp), pulse, squircleShape(4.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(18.dp),
            ) {
                SkeletonBlock(Modifier.size(18.dp, 16.dp), pulse, squircleShape(4.dp))
                Spacer(Modifier.width(6.dp))
                SkeletonBlock(Modifier.size(88.dp, 13.dp), pulse)
                Spacer(Modifier.weight(1f))
                SkeletonBlock(Modifier.size(64.dp, 14.dp), pulse)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TournamentList(
    state: TournamentListUiState,
    padding: PaddingValues,
    listState: LazyListState,
    onOpenTournament: (String, String) -> Unit,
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
        val groups = state.groups
        if (groups.isEmpty()) {
            item(key = "empty") {
                GlasmioContentUnavailableView(
                    GlasmioContentUnavailableConfiguration.empty("暂无赛事"),
                    Modifier.padding(vertical = 32.dp),
                )
            }
        }
        groups.forEach { group ->
            stickyHeader(key = "year_${group.year}") { YearHeader(group.year) }
            items(
                items = group.tournaments,
                key = { it.id },
            ) { item ->
                TournamentCard(
                    item = item,
                    onClick = { onOpenTournament(item.id, item.displayName) },
                )
            }
        }
    }
}

@Composable
private fun YearHeader(year: Int) {
    Text(
        "${year}年",
        style = GlasmioTheme.textStyles.body,
        color = GlasmioTheme.colors.accent,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .fillMaxWidth()
            // 吸顶时遮住下方的卡片，必须是不透明底色
            .background(GlasmioTheme.colors.groupedBackground)
            .padding(vertical = 6.dp),
    )
}

@Composable
private fun TournamentCard(
    item: TournamentItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        ValoCard(onClick = onClick) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeamLogo(item.icon, size = 36)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        // 完整赛事名（网页 name_full 规则），单行截断
                        Text(
                            item.displayName,
                            style = GlasmioTheme.textStyles.body,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        // 副标题统一展示赛区（去掉「赛区」后缀）
                        item.zoneName?.let { zone ->
                            Text(
                                zone.removeSuffix("赛区").trim(),
                                style = GlasmioTheme.textStyles.footnote,
                                color = GlasmioTheme.colors.secondaryContent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LevelBadge(item.level)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tournamentDateRange(item),
                        style = GlasmioTheme.textStyles.footnote,
                        color = GlasmioTheme.colors.secondaryContent,
                    )
                    Spacer(Modifier.weight(1f))
                    // 已结束赛事：右下角奖杯 + 冠军队标 + 队名
                    if (item.isFinished && item.champion != null) {
                        SfIcon(
                            "trophy",
                            "冠军",
                            size = 14.dp,
                            tint = GlasmioTheme.colors.accent,
                        )
                        Spacer(Modifier.width(4.dp))
                        TeamLogo(
                            item.champion.icon,
                            size = 18,
                            teamNames = listOf(item.champion.nameShort, item.champion.name),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            item.champion.displayName,
                            style = GlasmioTheme.textStyles.footnote,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        // 进行中赛事：主题色描边高亮（替代状态药丸）
        if (item.isLive) {
            Box(
                Modifier
                    .matchParentSize()
                    .border(1.dp, GlasmioTheme.colors.accent, squircleShape(20.dp)),
            )
        }
    }
}

/** 等级徽标（S/A/B/C，数据缺失时不展示） */
@Composable
private fun LevelBadge(level: String?) {
    if (level.isNullOrBlank()) return
    Box(
        Modifier
            // 卡片本身是浅灰底，徽标用更深一档的灰保证可读
            .background(GlasmioTheme.colors.systemGray4, squircleShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            level,
            style = GlasmioTheme.textStyles.caption2,
            fontWeight = FontWeight.SemiBold,
            color = GlasmioTheme.colors.secondaryContent,
        )
    }
}

/** 09/03 短日期（年份由分组头提供） */
private fun shortDate(date: LocalDate): String =
    "${date.month.number.toString().padStart(2, '0')}/${date.day.toString().padStart(2, '0')}"

/** 起止日期展示；数据粗糙时（end 早于 start，如未公布的远期赛事）只展示开始日 */
private fun tournamentDateRange(item: TournamentItem): String {
    if (item.startDate <= 0L) return "时间待定"
    val start = epochToLocalDate(item.startDate)
    if (item.endDate < item.startDate) return shortDate(start)
    val end = epochToLocalDate(item.endDate)
    return when {
        end == start -> shortDate(start)
        end.year == start.year -> "${shortDate(start)} - ${shortDate(end)}"
        else -> "${start.year}/${shortDate(start)} - ${end.year}/${shortDate(end)}"
    }
}

@Composable
private fun ErrorPane(modifier: Modifier = Modifier, message: String, onRetry: () -> Unit) {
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
