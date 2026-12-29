package com.rzh.valo.ui.tournament

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rzh.valo.data.IntegralRow
import com.rzh.valo.data.formatCnDateWithWeekday
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.ValoLazyDetailPage
import com.rzh.valo.ui.components.MatchCard
import com.rzh.valo.ui.components.OnResumeEffect
import com.rzh.valo.ui.components.TeamLogo
import com.rzh.valo.ui.team.TeamMatchGroup
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableConfiguration
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableView
import io.github.neoruaa.glasmio.scaffold.GlasmioPullToRefreshBox
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalContentPadding
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalEdgeToEdge
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioFlingBehavior
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioCard
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.State
import com.kyant.shapes.Capsule
import com.rzh.valo.ui.components.SkeletonBarShape
import com.rzh.valo.ui.components.SkeletonBlock
import com.rzh.valo.ui.components.SkeletonDayHeader
import com.rzh.valo.ui.components.SkeletonMatchCard
import com.rzh.valo.ui.components.rememberSkeletonPulse
import com.rzh.valo.ui.components.skeletonRegionSemantics
import com.rzh.valo.ui.components.squircleShape
import androidx.compose.runtime.getValue

@Composable
fun TournamentScreen(
    tournamentId: String,
    tournamentName: String,
    onOpenMatch: (String) -> Unit,
    bottomPadding: Dp,
) {
    val container = LocalAppContainer.current
    val viewModel: TournamentViewModel = viewModel(key = "tournament_$tournamentId") {
        TournamentViewModel(container.repository, tournamentId, tournamentName)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnResumeEffect { viewModel.onResume() }

    ValoLazyDetailPage(bottomPadding = bottomPadding) { padding, listState ->
        when {
            state.loading -> TournamentDetailSkeleton(padding)

            state.error != null -> ErrorPane(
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
                TournamentList(state, viewModel, onOpenMatch, padding, listState)
            }
        }
    }
}

/** 赛事详情首屏骨架：阶段胶囊位 + 保留真实「赛程」标题 + 日期头与比赛卡占位 */
@Composable
internal fun TournamentDetailSkeleton(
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
            .skeletonRegionSemantics("正在加载赛事信息"),
        contentPadding = glasmioHorizontalContentPadding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "stages") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            ) {
                SkeletonBlock(Modifier.size(58.dp, 28.dp), pulse, Capsule())
                SkeletonBlock(Modifier.size(88.dp, 28.dp), pulse, Capsule())
                SkeletonBlock(Modifier.size(76.dp, 28.dp), pulse, Capsule())
            }
        }
        item(key = "match_title") { SectionTitle("赛程") }
        item(key = "day_0") { SkeletonDayHeader(pulse, 124.dp, verticalPadding = 0.dp) }
        items(count = 2, key = { "a_$it" }) { SkeletonMatchCard(pulse) }
        item(key = "day_1") { SkeletonDayHeader(pulse, 124.dp, verticalPadding = 0.dp) }
        items(count = 2, key = { "b_$it" }) { SkeletonMatchCard(pulse) }
    }
}

/** 积分榜加载骨架：对齐 IntegralTable 行高（40dp）与列位，右侧只留两根数值条 */
@Composable
internal fun IntegralTableSkeleton(
    pulse: State<Float> = rememberSkeletonPulse(),
    rows: Int = 5,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().skeletonRegionSemantics("正在加载积分榜")) {
        SectionTitle("积分榜")
        Spacer(Modifier.height(12.dp))
        GlasmioCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(18.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.width(50.dp))
                    SkeletonBlock(Modifier.size(24.dp, 11.dp), pulse, SkeletonBarShape)
                }
                Spacer(Modifier.height(8.dp))
                repeat(rows) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .padding(horizontal = 14.dp),
                    ) {
                        Spacer(Modifier.width(28.dp))
                        SkeletonBlock(Modifier.size(22.dp), pulse, squircleShape(8.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            SkeletonBlock(Modifier.size(56.dp, 13.dp), pulse, SkeletonBarShape)
                        }
                        Box(Modifier.width(36.dp), contentAlignment = Alignment.Center) {
                            SkeletonBlock(Modifier.size(14.dp, 12.dp), pulse, SkeletonBarShape)
                        }
                        Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
                            SkeletonBlock(Modifier.size(20.dp, 12.dp), pulse, SkeletonBarShape)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TournamentList(
    state: TournamentUiState,
    viewModel: TournamentViewModel,
    onOpenMatch: (String) -> Unit,
    padding: PaddingValues,
    listState: androidx.compose.foundation.lazy.LazyListState,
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
        item(key = "stages") { StageTabs(state, viewModel) }

        // 积分榜（仅选中具体阶段且该阶段有积分数据时展示）
        if (state.selectedStageId != null) {
            when {
                state.integralLoading && state.integralGroups.isEmpty() -> item(key = "integral_loading") { IntegralTableSkeleton() }

                state.integralGroups.isNotEmpty() -> {
                    item(key = "integral_title") {
                        SectionTitle("积分榜")
                    }
                    state.integralGroups.forEach { group ->
                        if (group.groupName != null && !group.groupName.startsWith("默认")) {
                            item(key = "gn_${group.groupName}") {
                                Text(
                                    group.groupName,
                                    style = GlasmioTheme.textStyles.body,
                                    color = GlasmioTheme.colors.accent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        item(key = "it_${group.groupName}") { IntegralTable(group.rows) }
                    }
                }
            }
        }

        // 赛程
        item(key = "match_title") { SectionTitle("赛程") }
        if (state.groups.isEmpty()) {
            item(key = "empty") {
                GlasmioContentUnavailableView(
                    GlasmioContentUnavailableConfiguration.empty(
                        if (state.selectedStageId == null) "该赛事暂无比赛" else "该阶段暂无比赛",
                    ),
                    Modifier.padding(vertical = 24.dp),
                )
            }
        } else {
            state.groups.forEach { group ->
                item(key = "day_${group.date}") { DateHeader(group) }
                items(group.matches, key = { it.id }) { match ->
                    MatchCard(
                        item = match,
                        onClick = { onOpenMatch(match.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StageTabs(state: TournamentUiState, viewModel: TournamentViewModel) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    ) {
        item(key = "all") {
            FilterChip(
                label = "全部",
                selected = state.selectedStageId == null,
                onClick = { viewModel.selectStage(null) },
            )
        }
        items(state.stages, key = { it.id }) { stage ->
            FilterChip(
                label = stage.name.orEmpty(),
                selected = state.selectedStageId == stage.id,
                onClick = { viewModel.selectStage(stage.id) },
            )
        }
    }
}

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

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        style = GlasmioTheme.textStyles.title3,
        fontWeight = FontWeight.SemiBold,
    )
}

/** 阶段积分榜：名次 / 队伍 / 胜 / 负 / 回合净胜 */
@Composable
private fun IntegralTable(rows: List<IntegralRow>) {
    val colors = GlasmioTheme.colors
    GlasmioCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                Spacer(Modifier.width(50.dp))
                Text(
                    "队伍",
                    style = GlasmioTheme.textStyles.footnote,
                    color = colors.secondaryContent,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "胜",
                    style = GlasmioTheme.textStyles.footnote,
                    color = colors.secondaryContent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(28.dp),
                )
                Text(
                    "负",
                    style = GlasmioTheme.textStyles.footnote,
                    color = colors.secondaryContent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(28.dp),
                )
                Text(
                    "回合",
                    style = GlasmioTheme.textStyles.footnote,
                    color = colors.secondaryContent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(44.dp),
                )
            }
            rows.forEachIndexed { index, row ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        "${index + 1}",
                        style = GlasmioTheme.textStyles.footnote,
                        color = colors.secondaryContent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    TeamLogo(row.team?.icon, size = 22)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        row.team?.displayName ?: "待定",
                        style = GlasmioTheme.textStyles.body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${row.win}",
                        style = GlasmioTheme.textStyles.body,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(28.dp),
                    )
                    Text(
                        "${row.lose}",
                        style = GlasmioTheme.textStyles.body,
                        color = colors.secondaryContent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(28.dp),
                    )
                    Text(
                        row.roundDiff.let { if (it > 0) "+$it" else "$it" },
                        style = GlasmioTheme.textStyles.body,
                        color = if (row.roundDiff > 0) colors.accent else colors.secondaryContent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(44.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DateHeader(group: TeamMatchGroup) {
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
            formatCnDateWithWeekday(group.date),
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
