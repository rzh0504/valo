package com.rzh.valo.ui.skeleton

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import com.rzh.valo.data.GroupInfo
import com.rzh.valo.data.MatchItem
import com.rzh.valo.data.MatchStatus
import com.rzh.valo.data.Participant
import com.rzh.valo.data.StageInfo
import com.rzh.valo.data.TeamReward
import com.rzh.valo.data.TournamentInfo
import com.rzh.valo.data.TournamentItem
import com.rzh.valo.data.VersusInfo
import com.rzh.valo.data.epochToLocalDate
import com.rzh.valo.data.formatCnDate
import com.rzh.valo.data.formatFullTime
import com.rzh.valo.data.formatTime
import com.rzh.valo.ui.components.StatsTableCard
import com.rzh.valo.ui.components.StatsTableCell
import com.rzh.valo.ui.components.StatsTableHeaderRow
import com.rzh.valo.ui.components.StatusPill
import com.rzh.valo.ui.components.TeamLogo
import com.rzh.valo.ui.components.ValoCard
import com.rzh.valo.ui.components.squircleShape
import com.rzh.valo.ui.components.tableZebraColor
import com.rzh.valo.ui.components.valoSkeletonColor
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.ui.GlasmioCard
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/**
 * 本地静态 fixture：icon 传 null 避免预览时发起网络图片请求；TeamLogo 对 null 路径仍保留原尺寸空槽。
 * 私有卡片的 Original 对照按生产源码原样复刻纯布局。
 */

fun fixtureMatch(
    id: String,
    status: Int = MatchStatus.SCHEDULED,
    main: String = "EDG",
    guest: String = "BLG",
    mainScore: String? = null,
    guestScore: String? = null,
    isMainWin: Int = 0,
    boNum: Int = 3,
): MatchItem = MatchItem(
    id = id,
    tournament = TournamentInfo(id = "t1", nameMain = "VCT CN 联赛"),
    group = GroupInfo(nameMain = "VCT CN 联赛"),
    stage = StageInfo(name = "第一赛段"),
    scheduleName = "常规赛",
    boNum = boNum,
    startTime = 1_800_000_000_000L,
    status = status,
    versus = VersusInfo(
        mainCamp = listOf(Participant(nameShort = main, nameMain = main)),
        guestCamp = listOf(Participant(nameShort = guest, nameMain = guest)),
        mainScore = mainScore,
        guestScore = guestScore,
        isMainWin = isMainWin,
    ),
)

fun fixtureTournament(
    label: String = "启点赛",
    level: String? = "S",
    status: Int = MatchStatus.SCHEDULED,
    zoneName: String? = "CN赛区",
): TournamentItem = TournamentItem(
    id = "t_$label",
    name = "2026",
    icon = null,
    startDate = 1_768_000_000_000L,
    endDate = 1_769_500_000_000L,
    status = status,
    level = level,
    zoneName = zoneName,
    suppleText = "",
    group = GroupInfo(nameMain = label),
    series = com.rzh.valo.data.TournamentSeriesInfo(nameEnSub = "VCT CN"),
)

/** 1:1 复刻 TournamentListScreen.kt 的私有 TournamentCard */
@Composable
fun OriginalTournamentCardFixture(item: TournamentItem, onClick: () -> Unit = {}) {
    Box {
        ValoCard(onClick = onClick) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeamLogo(item.icon, size = 36)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.displayName,
                            style = GlasmioTheme.textStyles.body,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                    OriginalLevelBadge(item.level)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        fixtureTournamentDateRange(item),
                        style = GlasmioTheme.textStyles.footnote,
                        color = GlasmioTheme.colors.secondaryContent,
                    )
                    Spacer(Modifier.weight(1f))
                }
            }
        }
        if (item.isLive) {
            Box(
                Modifier
                    .matchParentSize()
                    .border(1.dp, GlasmioTheme.colors.accent, squircleShape(20.dp)),
            )
        }
    }
}

@Composable
private fun OriginalLevelBadge(level: String?) {
    if (level.isNullOrBlank()) return
    Box(
        Modifier
            .background(valoSkeletonColor(), squircleShape(4.dp))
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

private fun fixtureShortDate(date: LocalDate): String =
    "${date.month.number.toString().padStart(2, '0')}/${date.day.toString().padStart(2, '0')}"

private fun fixtureTournamentDateRange(item: TournamentItem): String {
    if (item.startDate <= 0L) return "时间待定"
    val start = epochToLocalDate(item.startDate)
    if (item.endDate < item.startDate) return fixtureShortDate(start)
    val end = epochToLocalDate(item.endDate)
    return "${fixtureShortDate(start)} – ${fixtureShortDate(end)}"
}

/** 1:1 复刻 MatchDetailScreen DetailContent 的 header item（含私有 TeamBlock/ScoreBlock） */
@Composable
fun OriginalMatchDetailHeaderFixture(item: MatchItem, onClick: () -> Unit = {}) {
    val colors = GlasmioTheme.colors
    val versus = item.versus
    val main = versus?.mainCamp?.firstOrNull()
    val guest = versus?.guestCamp?.firstOrNull()
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier) {
            Text(
                item.group?.nameMain ?: item.tournament?.nameMain.orEmpty(),
                style = GlasmioTheme.textStyles.title3,
                fontWeight = FontWeight.SemiBold,
                color = colors.content,
                textAlign = TextAlign.Center,
            )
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
            OriginalDetailTeamBlock(main, item.isFinished && versus?.isMainWin == 1, Modifier.weight(1f))
            OriginalDetailScoreBlock(item, Modifier.width(120.dp))
            OriginalDetailTeamBlock(guest, item.isFinished && versus?.isMainWin == 2, Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            StatusPill(item.status)
            Spacer(Modifier.width(10.dp))
            Text(formatFullTime(item.startTime), style = GlasmioTheme.textStyles.body, color = colors.secondaryContent)
            Spacer(Modifier.width(10.dp))
            Text("BO${item.boNum}", style = GlasmioTheme.textStyles.body, color = colors.secondaryContent)
        }
    }
}

@Composable
private fun OriginalDetailTeamBlock(
    participant: Participant?,
    winner: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = GlasmioTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(ContinuousRoundedRectangle(12.dp))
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
private fun OriginalDetailScoreBlock(item: MatchItem, modifier: Modifier = Modifier) {
    val versus = item.versus
    val colors = GlasmioTheme.colors
    val showScore = (item.isLive || item.isFinished) && versus?.mainCamp?.isNotEmpty() == true
    Box(modifier, contentAlignment = Alignment.Center) {
        if (showScore) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    versus.mainScore ?: "0",
                    style = GlasmioTheme.textStyles.title1,
                    fontWeight = if (item.isFinished && versus.isMainWin == 1) FontWeight.Bold else FontWeight.Normal,
                    color = colors.content,
                )
                Text(" : ", style = GlasmioTheme.textStyles.title3, color = colors.secondaryContent)
                Text(
                    versus.guestScore ?: "0",
                    style = GlasmioTheme.textStyles.title1,
                    fontWeight = if (item.isFinished && versus.isMainWin == 2) FontWeight.Bold else FontWeight.Normal,
                    color = colors.content,
                )
            }
        } else {
            Text("vs", style = GlasmioTheme.textStyles.title2, color = colors.secondaryContent)
        }
    }
}

/** 1:1 复刻 TeamDetailScreen RecentMatchesSection 的非空表格结构 */
@Composable
fun OriginalRecentMatchesTableFixture() {
    StatsTableCard(title = "近期比赛", action = {
        Text(
            "全部赛程",
            style = GlasmioTheme.textStyles.footnote,
            color = GlasmioTheme.colors.accent,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
        )
    }) {
        StatsTableHeaderRow("对阵", listOf("比分" to 64.dp))
        repeat(5) { index ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tableZebraColor(index))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    TeamLogo(null, size = 20)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("对手战队 $index", style = GlasmioTheme.textStyles.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "VCT CN · 12/20 18:00",
                            style = GlasmioTheme.textStyles.footnote,
                            color = GlasmioTheme.colors.secondaryContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                StatsTableCell("2 : 1", 64.dp)
            }
        }
    }
}

/** 1:1 复刻 TeamDetailScreen TeamMapCard 结构 */
@Composable
fun OriginalMapTableFixture() {
    StatsTableCard(title = "地图胜率") {
        StatsTableHeaderRow("地图", listOf("场次" to 56.dp, "胜率" to 56.dp))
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
                    TeamLogo(null, size = 20)
                    Spacer(Modifier.width(8.dp))
                    Text("隐世修所", style = GlasmioTheme.textStyles.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                StatsTableCell("12局", 56.dp, secondary = true)
                StatsTableCell("58%", 56.dp)
            }
        }
    }
}

/** 1:1 复刻 TeamRewardsScreen RewardCard */
@Composable
fun OriginalRewardCardFixture(reward: TeamReward) {
    val meta = listOfNotNull(
        reward.date?.substringBefore(' ')?.takeIf { it.isNotBlank() },
        "${reward.matchWinCount}胜${reward.matchCount - reward.matchWinCount}负",
    ).joinToString(" · ")
    GlasmioCard(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            TeamLogo(reward.group?.icon, size = 40)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    reward.group?.nameMain.orEmpty(),
                    style = GlasmioTheme.textStyles.body,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    meta,
                    style = GlasmioTheme.textStyles.footnote,
                    color = GlasmioTheme.colors.secondaryContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!reward.rank.isNullOrBlank()) {
                Spacer(Modifier.width(12.dp))
                Text(
                    reward.rank,
                    style = GlasmioTheme.textStyles.footnote,
                    fontWeight = FontWeight.SemiBold,
                    color = GlasmioTheme.colors.accent,
                    maxLines = 1,
                )
            }
        }
    }
}

fun fixtureReward(name: String = "VCT CN 联赛第一赛段季后赛"): TeamReward = TeamReward(
    id = "r1",
    rank = "冠军",
    date = "2026-12-20 20:00",
    group = GroupInfo(nameMain = name),
    matchCount = 12,
    matchWinCount = 10,
)
