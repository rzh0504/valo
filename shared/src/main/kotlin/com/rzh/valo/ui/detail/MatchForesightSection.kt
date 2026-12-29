package com.rzh.valo.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.rzh.valo.data.MapRecord
import com.rzh.valo.data.MatchItem
import com.rzh.valo.data.Participant
import com.rzh.valo.data.epochToLocalDate
import com.rzh.valo.data.formatCnDate
import com.rzh.valo.ui.components.SkeletonBarShape
import com.rzh.valo.ui.components.SkeletonBlock
import com.rzh.valo.ui.components.StatsTableCard
import com.rzh.valo.ui.components.StatsTableCell
import com.rzh.valo.ui.components.StatsTableHeaderRow
import com.rzh.valo.ui.components.StatusPill
import com.rzh.valo.ui.components.TeamLogo
import com.rzh.valo.ui.components.tableZebraColor
import com.rzh.valo.ui.components.valoChipColor
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosCardGroupSpacing
import io.github.neoruaa.glasmio.ui.GlasmioCard
import kotlin.math.roundToInt
import androidx.compose.runtime.State
import com.rzh.valo.ui.components.rememberSkeletonPulse
import com.rzh.valo.ui.components.skeletonRegionSemantics
import androidx.compose.foundation.layout.size

// ---------- 赛前前瞻 ----------

/** 赛前前瞻加载骨架：外层“赛前前瞻”标题保留，卡内预算交手汇总 + 3 行左右数据条 */
@Composable
internal fun ForesightSkeletonCard(
    pulse: State<Float> = rememberSkeletonPulse(),
    modifier: Modifier = Modifier,
) {
    GlasmioCard(modifier.fillMaxWidth().skeletonRegionSemantics("正在加载赛前前瞻")) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    SkeletonBlock(Modifier.fillMaxWidth(0.5f).height(13.dp), pulse, SkeletonBarShape)
                }
                Spacer(Modifier.width(12.dp))
                SkeletonBlock(Modifier.size(56.dp, 22.dp), pulse, SkeletonBarShape)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    SkeletonBlock(Modifier.fillMaxWidth(0.5f).height(13.dp), pulse, SkeletonBarShape)
                }
            }
            Spacer(Modifier.height(14.dp))
            repeat(3) {
                Row(
                    Modifier.fillMaxWidth().height(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SkeletonBlock(Modifier.size(52.dp, 12.dp), pulse, SkeletonBarShape)
                    Spacer(Modifier.weight(1f))
                    SkeletonBlock(Modifier.size(72.dp, 12.dp), pulse, SkeletonBarShape)
                }
            }
        }
    }
}

@Composable
internal fun ForesightSection(foresight: ForesightUiState, main: Participant, guest: Participant) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            "赛前前瞻",
            style = GlasmioTheme.textStyles.title3,
            fontWeight = FontWeight.SemiBold,
            color = GlasmioTheme.colors.content,
        )
        Spacer(Modifier.height(10.dp))
        when {
            foresight.loading -> ForesightSkeletonCard()

            foresight.failed -> GlasmioCard(Modifier.fillMaxWidth()) {
                Text(
                    "前瞻数据加载失败",
                    style = GlasmioTheme.textStyles.body,
                    color = GlasmioTheme.colors.secondaryContent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                )
            }

            else -> Column(verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing)) {
                foresight.fight?.let { fight ->
                    StatsTableCard(title = "历史交手") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    main.displayName,
                                    style = GlasmioTheme.textStyles.footnote,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                )
                                Spacer(Modifier.width(6.dp))
                                TeamLogo(main.icon, size = 22)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "${fight.mainScoreCount?.win ?: 0} : ${fight.guestScoreCount?.win ?: 0}",
                                style = GlasmioTheme.textStyles.title3,
                                fontWeight = FontWeight.Bold,
                                color = GlasmioTheme.colors.content,
                            )
                            Spacer(Modifier.width(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                TeamLogo(guest.icon, size = 22)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    guest.displayName,
                                    style = GlasmioTheme.textStyles.footnote,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        StatsTableHeaderRow(
                            "对手",
                            listOf("日期" to 56.dp, "比分" to 64.dp, "结果" to 52.dp),
                        )
                        fight.matchList.forEachIndexed { index, match ->
                            TeamRecentRow(index, main, match)
                        }
                    }
                }

                val maps = foresight.maps
                if (maps.isNotEmpty()) {
                    StatsTableCard(title = "地图胜率") {
                        StatsTableHeaderRow(
                            "地图",
                            listOf(main.displayName to 72.dp, guest.displayName to 72.dp),
                        )
                        maps.forEachIndexed { index, map ->
                            MapRecordRow(index, map)
                        }
                    }
                }
            }
        }
    }
}

/** 单张地图的双方历史胜率行（斑马行），占优一侧高亮 */
@Composable
private fun MapRecordRow(index: Int, map: MapRecord) {
    val colors = GlasmioTheme.colors
    val mainBetter = map.mainWins * map.guestMatches > map.guestWins * map.mainMatches
    val guestBetter = map.guestWins * map.mainMatches > map.mainWins * map.guestMatches
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(tableZebraColor(index))
            .padding(start = 12.dp),
    ) {
        TeamLogo(map.icon, size = 22)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                map.displayName,
                style = GlasmioTheme.textStyles.body,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!map.nameEn.isNullOrBlank() && map.nameEn != map.displayName) {
                Text(
                    map.nameEn,
                    style = GlasmioTheme.textStyles.caption2,
                    color = colors.secondaryContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        MapRateCell(map.mainWins, map.mainMatches, mainBetter)
        MapRateCell(map.guestWins, map.guestMatches, guestBetter)
    }
}

/** 单侧胜率单元格：有场次显示百分比（占优高亮），无数据显示占位符 */
@Composable
private fun MapRateCell(wins: Int, matches: Int, highlight: Boolean) {
    val colors = GlasmioTheme.colors
    Box(Modifier.width(72.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
        Text(
            if (matches > 0) "${(wins * 100.0 / matches).roundToInt()}%" else "—",
            style = GlasmioTheme.textStyles.body,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
                highlight -> colors.accent
                matches == 0 -> colors.secondaryContent
                else -> colors.content
            },
            maxLines = 1,
        )
    }
}

// ---------- H2H 交手列表行 ----------

/** 历史交手表行（以 [team] 视角，斑马行）：对手 | 日期 | 比分 | 结果 */
@Composable
private fun TeamRecentRow(index: Int, team: Participant, match: MatchItem) {
    val colors = GlasmioTheme.colors
    val versus = match.versus ?: return
    val side = teamSide(versus, team)
    if (side == 0) return
    val teamScore = if (side == 1) versus.mainScore else versus.guestScore
    val oppScore = if (side == 1) versus.guestScore else versus.mainScore
    val won = versus.isMainWin == side
    val opponent = (if (side == 1) versus.guestCamp else versus.mainCamp)?.firstOrNull()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(tableZebraColor(index))
            .padding(start = 12.dp),
    ) {
        TeamLogo(opponent?.icon, size = 22)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                opponent?.displayName ?: "待定",
                style = GlasmioTheme.textStyles.body,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                match.group?.nameMain ?: match.tournament?.nameMain.orEmpty(),
                style = GlasmioTheme.textStyles.caption2,
                color = colors.secondaryContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        StatsTableCell(formatCnDate(epochToLocalDate(match.startTime)), 56.dp, secondary = true)
        StatsTableCell("${teamScore ?: "0"} : ${oppScore ?: "0"}", 64.dp, emphasized = won, secondary = !won)
        Box(Modifier.width(52.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            if (match.isFinished) ResultPill(won) else StatusPill(match.status)
        }
    }
}

/** 胜负结果胶囊：胜用主色容器，负用中性灰 */
@Composable
private fun ResultPill(won: Boolean) {
    val colors = GlasmioTheme.colors
    Box(
        modifier = Modifier
            .background(
                color = if (won) colors.accent.copy(alpha = 0.16f) else valoChipColor(),
                shape = Capsule(),
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            if (won) "胜" else "负",
            style = GlasmioTheme.textStyles.footnote,
            fontWeight = FontWeight.SemiBold,
            color = if (won) colors.accent else colors.secondaryContent,
        )
    }
}
