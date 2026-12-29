package com.rzh.valo.ui.detail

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyant.capsule.ContinuousRoundedRectangle
import com.rzh.valo.data.LinkInfo
import com.rzh.valo.data.MatchItem
import com.rzh.valo.data.MatchStatus
import com.rzh.valo.data.Participant
import com.rzh.valo.data.RoundData
import com.rzh.valo.data.formatFullTime
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.ValoLazyDetailPage
import com.rzh.valo.ui.components.StatusPill
import com.rzh.valo.ui.components.SkeletonBarShape
import com.rzh.valo.ui.components.SkeletonBlock
import com.rzh.valo.ui.components.SkeletonTableBand
import com.rzh.valo.ui.components.TeamLogo
import com.rzh.valo.ui.components.rememberSkeletonPulse
import com.rzh.valo.ui.components.skeletonRegionSemantics
import com.rzh.valo.ui.components.squircleShape
import com.rzh.valo.ui.components.tableZebraColor
import com.rzh.valo.ui.components.valoChipColor
import com.rzh.valo.ui.components.bouncyPress
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosPageHorizontalPadding
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.scaffold.GlasmioPullToRefreshBox
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalContentPadding
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalEdgeToEdge
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioFlingBehavior
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.State
import com.kyant.shapes.Capsule
import io.github.neoruaa.glasmio.ui.GlasmioCard
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** 页面内容区的水平内边距 */
internal val PAGE_PADDING = IosPageHorizontalPadding

/**
 * 让横向列表越出父级 [PAGE_PADDING] 内边距、占满屏宽，
 * 配合等宽 contentPadding 使内容对齐、滚动在屏幕边缘裁切。
 */
internal fun Modifier.fullBleed(horizontal: Dp = PAGE_PADDING): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(maxWidth = constraints.maxWidth + (horizontal * 2).roundToPx())
    )
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

@Composable
fun MatchDetailScreen(
    matchId: String,
    bottomPadding: Dp,
    onOpenTeamInfo: (Participant?) -> Unit = {},
    onOpenPlayer: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenTournament: (String, String) -> Unit = { _, _ -> },
) {
    val container = LocalAppContainer.current
    val viewModel: MatchDetailViewModel = viewModel(key = "match_$matchId") {
        MatchDetailViewModel(container.repository, matchId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    ValoLazyDetailPage(bottomPadding = bottomPadding) { padding, listState ->
        when {
            state.loading -> MatchDetailSkeleton(padding)

            state.error != null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize().padding(padding).padding(32.dp),
            ) {
                Text(
                    state.error!!,
                    style = GlasmioTheme.textStyles.body,
                    color = GlasmioTheme.colors.secondaryContent,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                GlasmioButton(onClick = { viewModel.retry() }, size = GlasmioButtonSize.Medium) {
                    Text("重试")
                }
            }

            else -> state.item?.let { item ->
                GlasmioPullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = viewModel::refresh,
                    modifier = Modifier.fillMaxSize(),
                    indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
                ) {
                    DetailContent(
                        item = item,
                        round = state.round,
                        foresight = state.foresight,
                        padding = padding,
                        listState = listState,
                        onTeamClick = onOpenTeamInfo,
                        onOpenPlayer = onOpenPlayer,
                        onOpenTournament = onOpenTournament,
                    )
                }
            }
        }
    }
}

/** 首屏加载骨架：头部对阵区行高与实卡一致，下方预算两队数据卡各 3 行，不响应点击 */
@Composable
internal fun MatchDetailSkeleton(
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
            .skeletonRegionSemantics("正在加载比赛详情"),
        contentPadding = glasmioHorizontalContentPadding(padding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") { MatchDetailHeaderSkeleton(pulse) }
        item(key = "map_tab") {
            Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "比赛数据",
                    style = GlasmioTheme.textStyles.title3,
                    fontWeight = FontWeight.SemiBold,
                    color = GlasmioTheme.colors.content,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .clip(Capsule())
                        .background(valoChipColor())
                        .padding(3.dp),
                ) {
                    repeat(3) {
                        Box(Modifier.width(64.dp).height(32.dp), contentAlignment = Alignment.Center) {
                            SkeletonBlock(Modifier.size(38.dp, 13.dp), pulse, SkeletonBarShape)
                        }
                    }
                }
            }
        }
        item(key = "team_stats_0") { MatchTeamStatsCardSkeleton(pulse, rows = 3) }
        item(key = "team_stats_1") { MatchTeamStatsCardSkeleton(pulse, rows = 3) }
    }
}

@Composable
internal fun MatchDetailHeaderSkeleton(pulse: State<Float>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(29.dp), contentAlignment = Alignment.Center) {
            SkeletonBlock(Modifier.size(150.dp, 19.dp), pulse, SkeletonBarShape)
        }
        Spacer(Modifier.height(2.dp))
        Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            SkeletonBlock(Modifier.size(140.dp, 15.dp), pulse, SkeletonBarShape)
        }
        Spacer(Modifier.height(20.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            MatchDetailTeamBlockSkeleton(pulse, Modifier.weight(1f))
            Box(Modifier.width(120.dp), contentAlignment = Alignment.Center) {
                SkeletonBlock(Modifier.size(40.dp, 26.dp), pulse, SkeletonBarShape)
            }
            MatchDetailTeamBlockSkeleton(pulse, Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            SkeletonBlock(Modifier.size(60.dp, 26.5.dp), pulse, Capsule())
            Spacer(Modifier.width(10.dp))
            SkeletonBlock(Modifier.size(132.dp, 14.dp), pulse, SkeletonBarShape)
            Spacer(Modifier.width(10.dp))
            SkeletonBlock(Modifier.size(30.dp, 14.dp), pulse, SkeletonBarShape)
        }
    }
}

@Composable
private fun MatchDetailTeamBlockSkeleton(pulse: State<Float>, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(vertical = 4.dp, horizontal = 4.dp),
    ) {
        SkeletonBlock(Modifier.size(60.dp), pulse, squircleShape(8.dp))
        Spacer(Modifier.height(8.dp))
        Box(Modifier.height(22.dp), contentAlignment = Alignment.Center) {
            SkeletonBlock(Modifier.size(64.dp, 15.dp), pulse, SkeletonBarShape)
        }
    }
}

@Composable
private fun MatchTeamStatsCardSkeleton(pulse: State<Float>, rows: Int = 3) {
    GlasmioCard(Modifier.fillMaxWidth()) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                SkeletonBlock(Modifier.size(22.dp), pulse, squircleShape(8.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f).height(24.dp), contentAlignment = Alignment.CenterStart) {
                    SkeletonBlock(Modifier.fillMaxWidth(0.32f).height(14.dp), pulse, SkeletonBarShape)
                }
            }
            SkeletonTableBand(pulse, labelWidth = 28.dp)
            repeat(rows) { index ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(tableZebraColor(index))
                        .padding(horizontal = 12.dp),
                ) {
                    SkeletonBlock(Modifier.size(64.dp, 12.dp), pulse, SkeletonBarShape)
                    Spacer(Modifier.weight(1f))
                    SkeletonBlock(Modifier.size(20.dp, 12.dp), pulse, SkeletonBarShape)
                    Spacer(Modifier.width(32.dp))
                    SkeletonBlock(Modifier.size(24.dp, 12.dp), pulse, SkeletonBarShape)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun DetailContent(
    item: MatchItem,
    round: RoundData,
    foresight: ForesightUiState?,
    padding: PaddingValues,
    listState: LazyListState,
    onTeamClick: (Participant?) -> Unit,
    onOpenPlayer: (String, String, String) -> Unit,
    onOpenTournament: (String, String) -> Unit,
) {
    val colors = GlasmioTheme.colors
    val versus = item.versus
    val main = versus?.mainCamp?.firstOrNull()
    val guest = versus?.guestCamp?.firstOrNull()
    var selectedMapTab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(round) { selectedMapTab = 0 }

    LazyColumn(
        state = listState,
        flingBehavior = rememberGlasmioFlingBehavior(),
        modifier = Modifier
            .fillMaxSize()
            .glasmioHorizontalEdgeToEdge()
            .consumeWindowInsets(padding),
        contentPadding = glasmioHorizontalContentPadding(padding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // ---- 头部：赛事与对阵（赛事名可点进赛事主页） ----
                val tournamentId = item.tournament?.id
                val tournamentLabel = item.group?.nameMain ?: item.tournament?.nameMain.orEmpty()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = if (tournamentId != null) {
                        Modifier
                            .clip(ContinuousRoundedRectangle(8.dp))
                            .clickable { onOpenTournament(tournamentId, tournamentLabel) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    } else {
                        Modifier
                    },
                ) {
                    Text(
                        tournamentLabel,
                        style = GlasmioTheme.textStyles.title3,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.content,
                        textAlign = TextAlign.Center,
                    )
                    if (tournamentId != null) {
                        Spacer(Modifier.width(2.dp))
                        SfIcon(
                            "chevron.right",
                            contentDescription = "进入赛事主页",
                            tint = colors.secondaryContent,
                            size = 14.dp,
                        )
                    }
                }
                val parts = listOfNotNull(item.stage?.name, item.scheduleName?.takeIf { it.isNotBlank() })
                if (parts.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        parts.joinToString(" · "),
                        style = GlasmioTheme.textStyles.body,
                        color = colors.secondaryContent,
                    )
                }

                Spacer(Modifier.height(20.dp))

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    TeamBlock(
                        main,
                        winner = item.isFinished && versus?.isMainWin == 1,
                        modifier = Modifier.weight(1f),
                        onLogoClick = { onTeamClick(main) },
                    )
                    ScoreBlock(item, modifier = Modifier.width(120.dp))
                    TeamBlock(
                        guest,
                        winner = item.isFinished && versus?.isMainWin == 2,
                        modifier = Modifier.weight(1f),
                        onLogoClick = { onTeamClick(guest) },
                    )
                }

                Spacer(Modifier.height(20.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    StatusPill(item.status)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        formatFullTime(item.startTime),
                        style = GlasmioTheme.textStyles.body,
                        color = colors.secondaryContent,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "BO${item.boNum}",
                        style = GlasmioTheme.textStyles.body,
                        color = colors.secondaryContent,
                    )
                }
            }
        }

        // ---- 赛前前瞻（未开赛且对阵已定时） ----
        if (item.status == MatchStatus.SCHEDULED && foresight != null && main != null && guest != null) {
            item(key = "foresight") {
                Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(12.dp))
                    ForesightSection(foresight, main, guest)
                }
            }
        }

        // ---- 地图小局（分项懒加载） ----
        if (round.list.isNotEmpty() || round.all.isNotEmpty()) {
            mapsSectionItems(
                round = round,
                selected = selectedMapTab,
                onSelect = { selectedMapTab = it },
                mainSeriesScore = versus?.mainScore,
                guestSeriesScore = versus?.guestScore,
                onOpenPlayer = onOpenPlayer,
            )
        } else if (item.status == MatchStatus.SCHEDULED) {
            item(key = "scheduled_hint") {
                Text(
                    "比赛开始后可查看地图与选手数据",
                    style = GlasmioTheme.textStyles.body,
                    color = colors.secondaryContent,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        // ---- 相关链接 ----
        val links = item.links
        if (links.isNotEmpty()) {
            item(key = "links") {
                Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "相关链接",
                        style = GlasmioTheme.textStyles.footnote,
                        color = colors.secondaryContent,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = PAGE_PADDING),
                        modifier = Modifier.fullBleed(),
                    ) {
                        items(links.distinctBy { it.desc + it.url }) { link -> LinkPill(link) }
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(GlasmioTheme.colors.separator),
    )
}

// ---------- 通用块 ----------

@Composable
private fun TeamBlock(
    participant: Participant?,
    winner: Boolean,
    modifier: Modifier = Modifier,
    onLogoClick: (() -> Unit)? = null,
) {
    val colors = GlasmioTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(ContinuousRoundedRectangle(12.dp))
            .then(
                if (participant != null && onLogoClick != null) {
                    Modifier.clickable(onClick = onLogoClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = 4.dp, horizontal = 4.dp),
    ) {
        TeamLogo(participant?.icon, size = 60)
        Spacer(Modifier.height(8.dp))
        Text(
            participant?.nameMain ?: "待定",
            style = GlasmioTheme.textStyles.body,
            fontWeight = if (winner) FontWeight.Bold else FontWeight.Normal,
            color = if (winner) colors.accent else colors.content,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ScoreBlock(item: MatchItem, modifier: Modifier = Modifier) {
    val colors = GlasmioTheme.colors
    val versus = item.versus
    val showScore = (item.isLive || item.isFinished) && versus?.mainCamp?.isNotEmpty() == true
    Box(modifier, contentAlignment = Alignment.Center) {
        if (showScore) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    versus.mainScore ?: "0",
                    style = GlasmioTheme.textStyles.title1,
                    fontWeight = if (item.isFinished && versus.isMainWin == 1) FontWeight.Bold else FontWeight.Normal,
                    color = if (item.isFinished && versus.isMainWin == 1) colors.accent else colors.content,
                )
                Text(
                    " : ",
                    style = GlasmioTheme.textStyles.title3,
                    color = colors.secondaryContent,
                )
                Text(
                    versus.guestScore ?: "0",
                    style = GlasmioTheme.textStyles.title1,
                    fontWeight = if (item.isFinished && versus.isMainWin == 2) FontWeight.Bold else FontWeight.Normal,
                    color = if (item.isFinished && versus.isMainWin == 2) colors.accent else colors.content,
                )
            }
        } else {
            Text(
                "vs",
                style = GlasmioTheme.textStyles.title2,
                color = colors.secondaryContent,
            )
        }
    }
}

/** 低调的外部链接胶囊（打开系统浏览器）；弹性按压替代矩形水波纹 */
@Composable
private fun LinkPill(link: LinkInfo) {
    val colors = GlasmioTheme.colors
    val urlOpener = rememberLocalUrlOpener()
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(ContinuousRoundedRectangle(20.dp))
            .background(valoChipColor())
            .bouncyPress(interaction)
            .clickable(interactionSource = interaction, indication = null) { urlOpener(link.url) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            link.desc ?: "链接",
            style = GlasmioTheme.textStyles.footnote,
            color = colors.secondaryContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(4.dp))
        SfIcon(
            "arrow.up.right.square",
            contentDescription = "打开",
            tint = colors.secondaryContent,
            size = 12.dp,
        )
    }
}

@Composable
private fun rememberLocalUrlOpener(): (String?) -> Unit {
    val handler = LocalUriHandler.current
    return { url -> url?.let { runCatching { handler.openUri(it) } } }
}
