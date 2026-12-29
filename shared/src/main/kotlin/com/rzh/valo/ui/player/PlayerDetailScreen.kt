package com.rzh.valo.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import com.rzh.valo.data.PlayerAchievement
import com.rzh.valo.data.PlayerBase
import com.rzh.valo.data.PlayerCareer
import com.rzh.valo.data.PlayerCareerStats
import com.rzh.valo.data.PlayerHeroStat
import com.rzh.valo.data.TeamRef
import com.rzh.valo.data.formatFixed
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.ValoDetailPage
import com.rzh.valo.ui.components.SectionCard
import com.rzh.valo.ui.components.StatsTableCard
import com.rzh.valo.ui.components.StatsTableCell
import com.rzh.valo.ui.components.StatsTableHeaderRow
import com.rzh.valo.ui.components.TeamLogo
import com.rzh.valo.ui.components.squircleShape
import com.rzh.valo.ui.components.tableZebraColor
import com.rzh.valo.ui.components.valoChipColor
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosCardGroupSpacing
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.scaffold.GlasmioPullToRefreshBox
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioFlingBehavior
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioCard
import io.github.neoruaa.glasmio.ui.GlasmioCardTitle
import androidx.compose.runtime.State
import com.rzh.valo.ui.components.SkeletonBarShape
import com.rzh.valo.ui.components.SkeletonBlock
import com.rzh.valo.ui.components.SkeletonLineSlot
import com.rzh.valo.ui.components.SkeletonTableBand
import com.rzh.valo.ui.components.rememberSkeletonPulse
import com.rzh.valo.ui.components.skeletonRegionSemantics
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip

/** 选手详情：基础资料、职业生涯、所属战队、生涯数据、特工数据与赛事成绩 */
@Composable
fun PlayerDetailScreen(
    playerId: String,
    fallbackName: String,
    fallbackIcon: String,
    bottomPadding: Dp,
    onOpenTeam: (String, String, String, String) -> Unit,
    onOpenMatch: (String) -> Unit,
) {
    val container = LocalAppContainer.current
    val viewModel: PlayerDetailViewModel = viewModel(key = "player_$playerId") {
        PlayerDetailViewModel(container.repository, playerId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    ValoDetailPage(bottomPadding = bottomPadding) { padding, scrollState ->
        when {
            state.loading -> PlayerDetailSkeleton(
                padding = padding,
                fallbackName = fallbackName,
                fallbackIcon = fallbackIcon,
            )

            state.failed -> ErrorPane(
                modifier = Modifier.fillMaxSize().padding(padding),
                onRetry = viewModel::retry,
            )

            else -> GlasmioPullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize(),
                indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
            ) {
                PlayerContent(
                    state = state,
                    fallbackName = fallbackName,
                    fallbackIcon = fallbackIcon,
                    padding = padding,
                    scrollState = scrollState,
                    onOpenTeam = onOpenTeam,
                    onOpenMatch = onOpenMatch,
                )
            }
        }
    }
}

/** 首屏骨架：已知头像/昵称直接呈现，其余分区用真实卡片标题与行结构预算 */
@Composable
internal fun PlayerDetailSkeleton(
    padding: PaddingValues,
    fallbackName: String,
    fallbackIcon: String,
    pulse: State<Float> = rememberSkeletonPulse(),
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(padding)
            .skeletonRegionSemantics("正在加载选手资料"),
    ) {
        GlasmioCard(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                if (fallbackIcon.isNotBlank()) {
                    TeamLogo(fallbackIcon, size = 72, shape = CircleShape)
                } else {
                    SkeletonBlock(Modifier.size(72.dp), pulse, CircleShape)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    if (fallbackName.isNotBlank()) {
                        Text(
                            fallbackName,
                            style = GlasmioTheme.textStyles.title3,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = colors.content,
                        )
                    } else {
                        Box(Modifier.height(29.dp), contentAlignment = Alignment.CenterStart) {
                            SkeletonBlock(Modifier.size(120.dp, 19.dp), pulse, SkeletonBarShape)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Box(Modifier.height(18.5.dp), contentAlignment = Alignment.CenterStart) {
                        SkeletonBlock(Modifier.size(140.dp, 12.dp), pulse, SkeletonBarShape)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.height(18.5.dp), contentAlignment = Alignment.CenterStart) {
                        SkeletonBlock(Modifier.size(110.dp, 12.dp), pulse, SkeletonBarShape)
                    }
                }
            }
        }

        Spacer(Modifier.height(IosCardGroupSpacing))
        GlasmioCardTitle("职业生涯")
        GlasmioCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
                repeat(2) { index ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkeletonBlock(Modifier.size(30.dp), pulse, squircleShape(8.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            SkeletonLineSlot(pulse, 24.dp, 0.45f, 15.dp)
                            SkeletonLineSlot(pulse, 18.dp, 0.35f, 12.dp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(IosCardGroupSpacing))
        GlasmioCardTitle("生涯数据")
        GlasmioCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(4) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) { col ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(squircleShape(20.dp))
                                    .background(valoChipColor())
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Box(Modifier.fillMaxWidth().height(18.5.dp), contentAlignment = Alignment.CenterStart) {
                                    SkeletonBlock(Modifier.fillMaxWidth(0.55f).height(11.dp), pulse, SkeletonBarShape)
                                }
                                Spacer(Modifier.height(2.dp))
                                Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.CenterStart) {
                                    SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(15.dp), pulse, SkeletonBarShape)
                                }
                                Box(Modifier.fillMaxWidth().height(18.5.dp), contentAlignment = Alignment.CenterStart) {
                                    if (row == 0 && col == 0) {
                                        SkeletonBlock(Modifier.fillMaxWidth(0.45f).height(11.dp), pulse, SkeletonBarShape)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(IosCardGroupSpacing))
        GlasmioCardTitle("特工数据")
        GlasmioCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) {
                SkeletonTableBand(pulse, labelWidth = 28.dp)
                repeat(4) { index ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .background(tableZebraColor(index)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(start = 12.dp),
                        ) {
                            SkeletonBlock(Modifier.size(22.dp), pulse, squircleShape(8.dp))
                            Spacer(Modifier.width(8.dp))
                            SkeletonBlock(Modifier.size(40.dp, 13.dp), pulse, SkeletonBarShape)
                        }
                        Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) {
                            SkeletonBlock(Modifier.size(22.dp, 12.dp), pulse, SkeletonBarShape)
                        }
                        Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) {
                            SkeletonBlock(Modifier.size(28.dp, 12.dp), pulse, SkeletonBarShape)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PlayerContent(
    state: PlayerDetailUiState,
    fallbackName: String,
    fallbackIcon: String,
    padding: PaddingValues,
    scrollState: androidx.compose.foundation.ScrollState,
    onOpenTeam: (String, String, String, String) -> Unit,
    onOpenMatch: (String) -> Unit,
) {
    val base = state.base
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState, flingBehavior = rememberGlasmioFlingBehavior())
            .padding(padding),
    ) {
        PlayerHeaderCard(base, fallbackName, fallbackIcon)

        if (state.careers.isNotEmpty()) {
            Spacer(Modifier.height(IosCardGroupSpacing))
            SectionCard("职业生涯") {
                Column {
                    state.careers.forEachIndexed { index, career ->
                        if (index > 0) Spacer(Modifier.height(10.dp))
                        CareerRow(career, onOpenTeam)
                    }
                }
            }
        }

        base?.team?.takeIf { it.id.isNotBlank() }?.let { team ->
            Spacer(Modifier.height(IosCardGroupSpacing))
            SectionCard("所属战队") { TeamRow(team, onOpenTeam) }
        }

        state.careerStats?.let { stats ->
            Spacer(Modifier.height(IosCardGroupSpacing))
            CareerStatsCard(stats)
        }

        state.heroData?.heroes?.takeIf { it.isNotEmpty() }?.let { heroes ->
            Spacer(Modifier.height(IosCardGroupSpacing))
            HeroStatsCard(heroes)
        }

        if (state.achievements.isNotEmpty()) {
            Spacer(Modifier.height(IosCardGroupSpacing))
            PlayerTableSection("赛事成绩") {
                state.achievements.forEachIndexed { index, achievement ->
                    AchievementRow(achievement, index, onOpenMatch)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PlayerHeaderCard(base: PlayerBase?, fallbackName: String, fallbackIcon: String) {
    val icon = base?.icon?.takeIf { it.isNotBlank() } ?: fallbackIcon.takeIf { it.isNotBlank() }
    val name = base?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName.ifBlank { "选手" }
    val realName = base?.realName?.takeIf { it.isNotBlank() }
        ?: base?.realNameEn?.takeIf { it.isNotBlank() }
    val meta = listOfNotNull(
        base?.nationality?.takeIf { it.isNotBlank() },
        base?.birth?.takeIf { it.isNotBlank() }?.let { "生日 $it" },
        base?.position?.takeIf { it.isNotBlank() },
        base?.role?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    GlasmioCard(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
            TeamLogo(icon, size = 72, shape = CircleShape)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = GlasmioTheme.textStyles.title3,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (realName != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        realName,
                        style = GlasmioTheme.textStyles.footnote,
                        color = GlasmioTheme.colors.secondaryContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        base?.nationalityIcon?.takeIf { it.isNotBlank() }?.let {
                            TeamLogo(it, size = 14)
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            meta,
                            style = GlasmioTheme.textStyles.footnote,
                            color = GlasmioTheme.colors.secondaryContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamRow(team: TeamRef, onOpenTeam: (String, String, String, String) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onOpenTeam(team.id, team.name.orEmpty(), team.short.orEmpty(), team.icon.orEmpty())
            },
    ) {
        TeamLogo(team.icon, size = 32)
        Spacer(Modifier.width(10.dp))
        Text(
            team.name.orEmpty(),
            style = GlasmioTheme.textStyles.body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        SfIcon(
            "chevron.right",
            contentDescription = "进入战队主页",
            tint = GlasmioTheme.colors.tertiaryContent,
            size = 14.dp,
        )
    }
}

@Composable
private fun CareerRow(career: PlayerCareer, onOpenTeam: (String, String, String, String) -> Unit) {
    val team = career.team
    val clickable = team?.id?.isNotBlank() == true
    val range = listOfNotNull(
        career.startDate?.takeIf { it.isNotBlank() },
        career.endDate?.takeIf { it.isNotBlank() },
    ).joinToString(" – ")
    val meta = listOfNotNull(
        career.roleLabel.takeIf { it.isNotBlank() },
        range.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (clickable) {
                    Modifier.clickable {
                        onOpenTeam(
                            team.id,
                            team.name.orEmpty(),
                            team.short.orEmpty(),
                            team.icon.orEmpty(),
                        )
                    }
                } else {
                    Modifier
                }
            ),
    ) {
        TeamLogo(team?.icon, size = 30)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                team?.name.orEmpty().ifBlank { "—" },
                style = GlasmioTheme.textStyles.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Text(
                    meta,
                    style = GlasmioTheme.textStyles.footnote,
                    color = GlasmioTheme.colors.secondaryContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (clickable) {
            SfIcon(
                "chevron.right",
                contentDescription = "进入战队主页",
                tint = GlasmioTheme.colors.tertiaryContent,
                size = 14.dp,
            )
        }
    }
}

/** 生涯数据（S 级赛事）：总战绩一行，个人指标三行 */
@Composable
private fun CareerStatsCard(stats: PlayerCareerStats) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlasmioCardTitle("生涯数据", Modifier.weight(1f))
            Text(
                "仅统计 S 级赛事",
                style = GlasmioTheme.textStyles.footnote,
                color = GlasmioTheme.colors.tertiaryContent,
                modifier = Modifier.padding(end = 20.dp),
            )
        }
        GlasmioCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile(
                        "总场次",
                        stats.matchCount.toString(),
                        "${stats.matchWinCount}胜 ${stats.matchCount - stats.matchWinCount}负",
                        Modifier.weight(1f),
                    )
                    StatTile("总回合", stats.roundCount.toString(), modifier = Modifier.weight(1f))
                    StatTile("回合胜率", stats.roundWinRateText(), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("击杀", stats.kills.toString(), modifier = Modifier.weight(1f))
                    StatTile("助攻", stats.assists.toString(), modifier = Modifier.weight(1f))
                    StatTile("阵亡", stats.deaths.toString(), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("KMAX", stats.maxKills.toString(), modifier = Modifier.weight(1f))
                    StatTile("ACS", stats.acs.statText(1), modifier = Modifier.weight(1f))
                    StatTile("ADR", stats.adr.statText(1), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("KD", stats.kd.statText(2), modifier = Modifier.weight(1f))
                    StatTile("KDA", stats.kda.statText(2), modifier = Modifier.weight(1f))
                    StatTile("KAST", stats.kast.statText(1, percent = true), modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, sub: String = "", modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(valoChipColor(), squircleShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            style = GlasmioTheme.textStyles.footnote,
            color = GlasmioTheme.colors.secondaryContent,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = GlasmioTheme.textStyles.body,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Text(
            sub,
            style = GlasmioTheme.textStyles.footnote,
            color = GlasmioTheme.colors.secondaryContent,
            maxLines = 1,
        )
    }
}

private fun PlayerCareerStats.roundWinRateText(): String =
    if (roundCount <= 0) "—" else (roundWinCount * 100.0 / roundCount).formatFixed(1) + "%"

private fun Double?.statText(decimals: Int, percent: Boolean = false): String =
    if (this == null || this <= 0.0) "—" else formatFixed(decimals) + if (percent) "%" else ""

/** 特工数据：近三个月各特工的使用回合与核心指标 */
@Composable
private fun HeroStatsCard(heroes: List<PlayerHeroStat>) {
    StatsTableCard(
        title = "特工数据",
        action = {
            Text(
                "近三个月",
                style = GlasmioTheme.textStyles.footnote,
                color = GlasmioTheme.colors.tertiaryContent,
            )
        },
    ) {
        StatsTableHeaderRow(
            "特工",
            listOf("回合" to 48.dp, "ACS" to 48.dp, "K/D/A" to 76.dp, "ADR" to 48.dp),
        )
        heroes.forEachIndexed { index, hero ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(tableZebraColor(index)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                ) {
                    TeamLogo(hero.hero?.icon, size = 20)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        hero.hero?.nameZh?.takeIf { it.isNotBlank() } ?: hero.hero?.nameEn.orEmpty(),
                        style = GlasmioTheme.textStyles.body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StatsTableCell(hero.rounds.toString(), 48.dp, secondary = true)
                StatsTableCell(hero.acs.statText(1), 48.dp, secondary = true)
                StatsTableCell("${hero.kills}/${hero.deaths}/${hero.assists}", 76.dp, secondary = true)
                StatsTableCell(hero.adr.statText(1), 48.dp, secondary = true)
            }
        }
    }
}

@Composable
private fun PlayerTableSection(title: String, content: @Composable () -> Unit) {
    Column {
        GlasmioCardTitle(title)
        GlasmioCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) { content() }
        }
    }
}

/** 成绩行：赛事 + 日期/战绩 + 名次，点击回到该次征程的最近一场比赛 */
@Composable
private fun AchievementRow(
    achievement: PlayerAchievement,
    index: Int,
    onOpenMatch: (String) -> Unit,
) {
    val matchId = achievement.lastMatch?.matchId.orEmpty()
    val meta = listOfNotNull(
        achievement.date?.substringBefore(' ')?.takeIf { it.isNotBlank() },
        "${achievement.matchWinCount}胜${achievement.matchCount - achievement.matchWinCount}负",
    ).joinToString(" · ")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(tableZebraColor(index))
            .then(
                if (matchId.isNotBlank()) Modifier.clickable { onOpenMatch(matchId) } else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        TeamLogo(achievement.group?.icon, size = 28)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                achievement.group?.nameMain.orEmpty(),
                style = GlasmioTheme.textStyles.body,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                meta,
                style = GlasmioTheme.textStyles.footnote,
                color = GlasmioTheme.colors.secondaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            achievement.ranking.orEmpty(),
            style = GlasmioTheme.textStyles.footnote,
            fontWeight = FontWeight.SemiBold,
            color = GlasmioTheme.colors.accent,
            maxLines = 1,
        )
        if (matchId.isNotBlank()) {
            SfIcon(
                "chevron.right",
                contentDescription = "查看比赛",
                tint = GlasmioTheme.colors.tertiaryContent,
                size = 14.dp,
            )
        }
    }
}

@Composable
private fun ErrorPane(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(32.dp),
    ) {
        Text(
            "选手资料加载失败",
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
