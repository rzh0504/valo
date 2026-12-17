package com.rzh.valo.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.kyant.capsule.ContinuousRoundedRectangle
import com.rzh.valo.data.MapRoundData
import com.rzh.valo.data.PlayerMapStats
import com.rzh.valo.data.PlayerMatchStats
import com.rzh.valo.data.RoundTeam
import com.rzh.valo.data.formatFixed
import com.rzh.valo.ui.components.TeamLogo
import com.rzh.valo.ui.components.tableHeaderBandColor
import com.rzh.valo.ui.components.tableZebraColor
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.ui.GlasmioCard

// ---------- 数据面板：分队卡片 + 固定选手列 + 可横向滚动的数据列 ----------

/** 数据列定义：表头文案 + 固定列宽 */
internal data class StatColumn(val label: String, val width: Dp = 68.dp)

/** 表格一行的视图数据：左侧英雄区 + 姓名（可跳转选手详情）+ 各数据列取值 */
internal data class StatsRow(
    val heroIcons: List<String?>,
    val name: String,
    val playerId: String?,
    val playerIcon: String?,
    val cells: List<String>,
)

/** 单图数据列 */
internal val MAP_STAT_COLUMNS = listOf(
    StatColumn("K/D/A"),
    StatColumn("首杀/首死"),
    StatColumn("ACS"),
    StatColumn("ADR"),
    StatColumn("KAST"),
    StatColumn("HS"),
)

/** 全场数据列：末尾多一个回合数 */
internal val FULL_STAT_COLUMNS = MAP_STAT_COLUMNS + StatColumn("回合")

/** 接口对未统计的数值/百分比字段回 0，统一显示为 — */
private fun Double?.statText(percent: Boolean = false): String =
    if (this == null || this <= 0.0) "—" else formatFixed(0) + if (percent) "%" else ""

private fun PlayerMapStats.toStatsRow(): StatsRow = StatsRow(
    heroIcons = listOf(hero?.icon),
    name = career?.idName?.takeIf { it.isNotBlank() } ?: player?.realName.orEmpty(),
    playerId = player?.id,
    playerIcon = player?.icon,
    cells = listOf(
        "$kills/$deaths/$assists",
        "$fk/$fd",
        acs.statText(),
        adr.statText(),
        kast.statText(percent = true),
        hs.statText(percent = true),
    ),
)

private fun PlayerMatchStats.toStatsRow(): StatsRow = StatsRow(
    heroIcons = hero.map { it.icon },
    name = career?.idName?.takeIf { it.isNotBlank() } ?: player?.realName.orEmpty(),
    playerId = player?.id,
    playerIcon = player?.icon,
    cells = listOf(
        "$kills/$deaths/$assists",
        "$fk/$fd",
        acs.statText(),
        adr.statText(),
        kast.statText(percent = true),
        hs.statText(percent = true),
        rounds.toString(),
    ),
)

/** 单队选手行（按 ACS 降序） */
internal fun mapTeamRows(map: MapRoundData, main: Boolean): List<StatsRow> =
    map.players.filter { it.isMain == main }.sortedByDescending { it.acs ?: 0.0 }.map { it.toStatsRow() }

internal fun fullTeamRows(all: List<PlayerMatchStats>, main: Boolean): List<StatsRow> =
    all.filter { it.isMain == main }.sortedByDescending { it.acs ?: 0.0 }.map { it.toStatsRow() }

/**
 * 单队数据卡（参照喵扑比赛数据面板）：队头为队标 + 队名 + 比分；
 * 「选手」列固定不滚动，仅数据列可横向滚动，姓名始终可见；斑马行分隔。
 */
@Composable
internal fun TeamStatsCard(
    team: RoundTeam?,
    score: String?,
    columns: List<StatColumn>,
    rows: List<StatsRow>,
    onOpenPlayer: (String, String, String) -> Unit,
) {
    val colors = GlasmioTheme.colors
    val statsScroll = rememberScrollState()
    val headerBand = tableHeaderBandColor()
    GlasmioCard(Modifier.fillMaxWidth()) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                TeamLogo(
                    team?.icon,
                    size = 22,
                    teamNames = listOf(team?.short, team?.name),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    team?.short ?: team?.name ?: "队伍",
                    style = GlasmioTheme.textStyles.body,
                    fontWeight = FontWeight.Bold,
                    color = colors.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (score != null) {
                    Text(
                        score,
                        style = GlasmioTheme.textStyles.body,
                        fontWeight = FontWeight.Bold,
                        color = colors.content,
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.width(132.dp)) {
                    Box(
                        Modifier.fillMaxWidth().height(32.dp).background(headerBand),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            "选手",
                            style = GlasmioTheme.textStyles.footnote,
                            color = colors.secondaryContent,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                    rows.forEachIndexed { index, row ->
                        val playerId = row.playerId?.takeIf { it.isNotBlank() }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .background(tableZebraColor(index))
                                .then(
                                    if (playerId != null) {
                                        Modifier.clickable {
                                            onOpenPlayer(playerId, row.name, row.playerIcon.orEmpty())
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(start = 12.dp),
                        ) {
                            Box(Modifier.width(40.dp)) {
                                row.heroIcons.take(3).forEachIndexed { j, icon ->
                                    TeamLogo(
                                        icon,
                                        size = 18,
                                        shape = ContinuousRoundedRectangle(6.dp),
                                        modifier = Modifier.offset(x = (j * 12).dp).zIndex(-j.toFloat()),
                                    )
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                row.name,
                                style = GlasmioTheme.textStyles.footnote,
                                color = colors.content,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f).horizontalScroll(statsScroll)) {
                    Row(Modifier.height(32.dp)) {
                        columns.forEach { column ->
                            StatCell(column.label, header = true, width = column.width)
                        }
                    }
                    rows.forEachIndexed { index, row ->
                        Row(
                            Modifier
                                .height(36.dp)
                                .background(tableZebraColor(index)),
                        ) {
                            row.cells.forEach { StatCell(it, header = false, width = 68.dp) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun StatCell(value: String, header: Boolean, width: Dp) {
    val colors = GlasmioTheme.colors
    Box(Modifier.width(width).fillMaxHeight(), contentAlignment = Alignment.Center) {
        Text(
            value,
            style = GlasmioTheme.textStyles.footnote,
            fontWeight = if (header) FontWeight.Normal else FontWeight.Medium,
            color = if (header) colors.secondaryContent else colors.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
