package com.rzh.valo.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.rzh.valo.data.LinkInfo
import com.rzh.valo.data.MatchItem
import com.rzh.valo.data.MatchStatus
import com.rzh.valo.data.Participant
import com.rzh.valo.data.RoundData
import com.rzh.valo.data.formatFullTime
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.components.StatusPill
import com.rzh.valo.ui.components.TeamLogo
import com.rzh.valo.ui.components.bouncyPress
import com.rzh.valo.ui.components.squircleShape
import com.rzh.valo.ui.icons.ValoIcons
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

/** 页面内容区的水平内边距 */
internal val PAGE_PADDING = 20.dp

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
    onBack: () -> Unit,
    onOpenTeamInfo: (Participant?) -> Unit = {},
    onOpenPlayer: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenTournament: (String, String) -> Unit = { _, _ -> },
) {
    val container = LocalAppContainer.current
    val viewModel: MatchDetailViewModel = viewModel(key = "match_$matchId") {
        MatchDetailViewModel(container.repository, matchId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    val scrollBehavior = MiuixScrollBehavior()
    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = "比赛详情",
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(ValoIcons.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    InfiniteProgressIndicator()
                }
                state.error != null -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                ) {
                    Text(state.error!!, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    TextButton(text = "重试", onClick = { viewModel.retry() })
                }
                else -> state.item?.let { item ->
                    PullToRefresh(
                        isRefreshing = state.refreshing,
                        onRefresh = viewModel::refresh,
                        modifier = Modifier.fillMaxSize(),
                        topAppBarScrollBehavior = scrollBehavior,
                    ) {
                        DetailContent(
                            item,
                            state.round,
                            state.foresight,
                            onTeamClick = onOpenTeamInfo,
                            onOpenPlayer = onOpenPlayer,
                            onOpenTournament = onOpenTournament,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailContent(
    item: MatchItem,
    round: RoundData,
    foresight: ForesightUiState?,
    onTeamClick: (Participant?) -> Unit,
    onOpenPlayer: (String, String, String) -> Unit,
    onOpenTournament: (String, String) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val versus = item.versus
    val main = versus?.mainCamp?.firstOrNull()
    val guest = versus?.guestCamp?.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .overScrollVertical()
            .verticalScroll(rememberScrollState())
            .padding(PAGE_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // ---- 头部：赛事与对阵（赛事名可点进赛事主页） ----
        val tournamentId = item.tournament?.id
        val tournamentLabel = item.group?.nameMain ?: item.tournament?.nameMain.orEmpty()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = if (tournamentId != null) {
                Modifier.squircleClip(8.dp).clickable { onOpenTournament(tournamentId, tournamentLabel) }
            } else {
                Modifier
            },
        ) {
            Text(
                tournamentLabel,
                style = MiuixTheme.textStyles.headline2,
                textAlign = TextAlign.Center,
            )
            if (tournamentId != null) {
                Spacer(Modifier.width(2.dp))
                Icon(
                    ValoIcons.KeyboardArrowRight,
                    contentDescription = "进入赛事主页",
                    tint = scheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        val parts = listOfNotNull(item.stage?.name, item.scheduleName?.takeIf { it.isNotBlank() })
        if (parts.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                parts.joinToString(" · "),
                style = MiuixTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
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
                style = MiuixTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "BO${item.boNum}",
                style = MiuixTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
            )
        }

        // ---- 赛前前瞻（未开赛且对阵已定时） ----
        if (item.status == MatchStatus.SCHEDULED && foresight != null && main != null && guest != null) {
            Spacer(Modifier.height(24.dp))
            ForesightSection(foresight, main, guest)
        }

        // ---- 地图小局 ----
        if (round.list.isNotEmpty() || round.all.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            MapsSection(round, versus?.mainScore, versus?.guestScore, onOpenPlayer)
        } else if (item.status == MatchStatus.SCHEDULED) {
            Spacer(Modifier.height(16.dp))
            Text(
                "比赛开始后可查看地图与选手数据",
                style = MiuixTheme.textStyles.body2,
                color = scheme.onSurfaceVariantSummary,
            )
        }

        // ---- 相关链接 ----
        val links = item.links
        if (links.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Text(
                "相关链接",
                style = MiuixTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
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

@Composable
private fun HorizontalDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MiuixTheme.colorScheme.dividerLine),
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
    val scheme = MiuixTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .then(
                    if (participant != null && onLogoClick != null) {
                        Modifier.clickable(onClick = onLogoClick)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            TeamLogo(participant?.icon, size = 60, shape = CircleShape)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            participant?.nameMain ?: "待定",
            style = MiuixTheme.textStyles.body1,
            fontWeight = if (winner) FontWeight.Bold else FontWeight.Normal,
            color = if (winner) scheme.primary else scheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ScoreBlock(item: MatchItem, modifier: Modifier = Modifier) {
    val scheme = MiuixTheme.colorScheme
    val versus = item.versus
    val showScore = (item.isLive || item.isFinished) && versus?.mainCamp?.isNotEmpty() == true
    Box(modifier, contentAlignment = Alignment.Center) {
        if (showScore) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    versus.mainScore ?: "0",
                    style = MiuixTheme.textStyles.title1,
                    fontWeight = if (item.isFinished && versus.isMainWin == 1) FontWeight.Bold else FontWeight.Normal,
                    color = if (item.isFinished && versus.isMainWin == 1) {
                        scheme.primary
                    } else {
                        scheme.onSurface
                    },
                )
                Text(
                    " : ",
                    style = MiuixTheme.textStyles.title3,
                    color = scheme.onSurfaceVariantSummary,
                )
                Text(
                    versus.guestScore ?: "0",
                    style = MiuixTheme.textStyles.title1,
                    fontWeight = if (item.isFinished && versus.isMainWin == 2) FontWeight.Bold else FontWeight.Normal,
                    color = if (item.isFinished && versus.isMainWin == 2) {
                        scheme.primary
                    } else {
                        scheme.onSurface
                    },
                )
            }
        } else {
            Text(
                "vs",
                style = MiuixTheme.textStyles.title2,
                color = scheme.onSurfaceVariantSummary,
            )
        }
    }
}

/** 低调的外部链接胶囊（打开系统浏览器）；弹性按压替代矩形水波纹 */
@Composable
private fun LinkPill(link: LinkInfo) {
    val scheme = MiuixTheme.colorScheme
    val urlOpener = rememberLocalUrlOpener()
    val interaction = remember { MutableInteractionSource() }
    Surface(
        shape = squircleShape(10.dp),
        color = scheme.surfaceContainer,
        modifier = Modifier
            .bouncyPress(interaction)
            .clickable(interactionSource = interaction, indication = null) { urlOpener(link.url) },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                link.desc ?: "链接",
                style = MiuixTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                ValoIcons.ExitToApp,
                contentDescription = "打开",
                tint = scheme.onSurfaceVariantSummary,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

@Composable
private fun rememberLocalUrlOpener(): (String?) -> Unit {
    val handler = LocalUriHandler.current
    return { url -> url?.let { runCatching { handler.openUri(it) } } }
}
