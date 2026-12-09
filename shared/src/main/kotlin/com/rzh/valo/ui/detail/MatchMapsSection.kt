package com.rzh.valo.ui.detail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.capsule.ContinuousRoundedRectangle
import com.rzh.valo.data.MapRoundData
import com.rzh.valo.data.RoundData
import com.rzh.valo.data.RoundEntry
import com.rzh.valo.data.RoundTeam
import com.rzh.valo.ui.components.TeamLogo
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioCard

// ---------- 地图与小局 ----------

@Composable
internal fun MapsSection(
    round: RoundData,
    mainSeriesScore: String?,
    guestSeriesScore: String?,
    onOpenPlayer: (String, String, String) -> Unit,
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(round) { selected = 0 }
    // 全场数据固定为第一个页签，地图页签依次后移
    val mapOffset = if (round.all.isNotEmpty()) 1 else 0
    val tabCount = round.list.size + mapOffset
    val index = selected.coerceIn(0, tabCount - 1)
    val fullMatchIndex = if (round.all.isNotEmpty()) 0 else -1

    Column(Modifier.fillMaxWidth()) {
        Text(
            "比赛数据",
            style = GlasmioTheme.textStyles.title3,
            fontWeight = FontWeight.SemiBold,
            color = GlasmioTheme.colors.content,
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = PAGE_PADDING),
            modifier = Modifier.align(Alignment.CenterHorizontally).fullBleed(),
        ) {
            if (round.all.isNotEmpty()) {
                item(key = "full") {
                    MapPill(
                        label = "全场数据",
                        selected = index == fullMatchIndex,
                        onClick = { selected = fullMatchIndex },
                    )
                }
            }
            itemsIndexed(round.list) { i, mapData ->
                MapPill(
                    label = mapData.map?.displayName ?: "地图 ${i + 1}",
                    selected = index == i + mapOffset,
                    onClick = { selected = i + mapOffset },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        AnimatedContent(
            targetState = index,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "mapSwitch",
        ) { i ->
            if (i == fullMatchIndex) {
                val first = round.list.firstOrNull()
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TeamStatsCard(
                        team = first?.mainTeam,
                        score = mainSeriesScore,
                        columns = FULL_STAT_COLUMNS,
                        rows = fullTeamRows(round.all, main = true),
                        onOpenPlayer = onOpenPlayer,
                    )
                    TeamStatsCard(
                        team = first?.guestTeam,
                        score = guestSeriesScore,
                        columns = FULL_STAT_COLUMNS,
                        rows = fullTeamRows(round.all, main = false),
                        onOpenPlayer = onOpenPlayer,
                    )
                }
            } else {
                val map = round.list[i - mapOffset]
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MapPanel(map)
                    TeamStatsCard(
                        team = map.mainTeam,
                        score = map.mainScore?.total?.toString(),
                        columns = MAP_STAT_COLUMNS,
                        rows = mapTeamRows(map, main = true),
                        onOpenPlayer = onOpenPlayer,
                    )
                    TeamStatsCard(
                        team = map.guestTeam,
                        score = map.guestScore?.total?.toString(),
                        columns = MAP_STAT_COLUMNS,
                        rows = mapTeamRows(map, main = false),
                        onOpenPlayer = onOpenPlayer,
                    )
                }
            }
        }
    }
}

/** 地图选择胶囊：选中为强调玻璃，未选中为常规玻璃 */
@Composable
private fun MapPill(label: String, selected: Boolean, onClick: () -> Unit) {
    GlasmioButton(
        onClick = onClick,
        emphasis = if (selected) GlassEmphasis.Prominent else GlassEmphasis.Regular,
        size = GlasmioButtonSize.Medium,
    ) {
        Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun MapPanel(map: MapRoundData) {
    val colors = GlasmioTheme.colors
    GlasmioCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    map.map?.displayName ?: "地图",
                    style = GlasmioTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold,
                    color = colors.content,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${map.mainScore?.total ?: 0} : ${map.guestScore?.total ?: 0}",
                    style = GlasmioTheme.textStyles.title2,
                    fontWeight = FontWeight.Bold,
                    color = colors.content,
                )
            }
            Text(
                map.map?.nameEn.orEmpty(),
                style = GlasmioTheme.textStyles.body,
                color = colors.secondaryContent,
            )
            if (map.isOvertime) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "加时赛",
                    style = GlasmioTheme.textStyles.footnote,
                    color = colors.accent,
                )
            }

            Spacer(Modifier.height(14.dp))
            if (map.rounds.isNotEmpty()) {
                RoundGrid(map)
                Spacer(Modifier.height(10.dp))
                RoundGridLegend(showUnplayed = !map.isEnd)
            }
        }
    }
}

/** 逐回合网格图例 */
@Composable
private fun RoundGridLegend(showUnplayed: Boolean) {
    val colors = GlasmioTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LegendCell(DEFENSE_WIN_COLOR, "防守胜")
            LegendCell(ATTACK_WIN_COLOR, "进攻胜")
            LegendCell(colors.systemGray5, "落败")
            if (showUnplayed) {
                val shape = ContinuousRoundedRectangle(3.dp)
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(shape)
                        .border(1.dp, colors.tertiaryContent, shape),
                )
                Text(
                    "未赛",
                    style = GlasmioTheme.textStyles.caption2,
                    color = colors.secondaryContent,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LegendIcon(MODE_ELIMINATE, "歼灭")
            LegendIcon(MODE_DETONATE, "引爆")
            LegendIcon(MODE_DEFUSE, "拆除")
            LegendIcon(MODE_TIME, "时间耗尽")
        }
    }
}

@Composable
private fun LegendCell(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(ContinuousRoundedRectangle(3.dp)).background(color))
        Spacer(Modifier.width(4.dp))
        Text(
            label,
            style = GlasmioTheme.textStyles.caption2,
            color = GlasmioTheme.colors.secondaryContent,
        )
    }
}

@Composable
private fun LegendIcon(mode: Int, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        WinIcon(mode, size = 11, tint = GlasmioTheme.colors.secondaryContent)
        Spacer(Modifier.width(4.dp))
        Text(
            label,
            style = GlasmioTheme.textStyles.caption2,
            color = GlasmioTheme.colors.secondaryContent,
        )
    }
}

// ---------- 逐回合网格（进攻红 / 防守绿 / 落败灰） ----------

private val ATTACK_WIN_COLOR = Color(0xFFE5484D)
private val DEFENSE_WIN_COLOR = Color(0xFF2FA356)

/** mode 实测语义：1 时间耗尽 · 2 引爆 · 3 歼灭 · 4 拆除 */
private const val MODE_TIME = 1
private const val MODE_DETONATE = 2
private const val MODE_ELIMINATE = 3
private const val MODE_DEFUSE = 4

private const val ROUND_GROUP_SIZE = 12

/** 网格总格数：完赛按实际回合数，未完赛补空位到整组，方便看出剩余回合 */
internal fun gridCellCount(map: MapRoundData): Int {
    val size = map.rounds.size
    if (map.isEnd || size == 0) return size
    return ((size + ROUND_GROUP_SIZE - 1) / ROUND_GROUP_SIZE) * ROUND_GROUP_SIZE
}

@Composable
private fun RoundGrid(map: MapRoundData) {
    val colors = GlasmioTheme.colors
    val total = gridCellCount(map)
    val horizontalScroll = rememberScrollState()
    LaunchedEffect(map.map?.nameEn, map.map?.nameZh) {
        horizontalScroll.scrollTo(0)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(horizontalScroll),
    ) {
        // 回合号
        Row {
            Spacer(Modifier.width(64.dp))
            repeat(total) { i ->
                if (i > 0 && i % ROUND_GROUP_SIZE == 0) Spacer(Modifier.width(8.dp))
                Box(Modifier.width(CELL_SIZE), contentAlignment = Alignment.Center) {
                    Text(
                        "${i + 1}",
                        fontSize = 8.sp,
                        lineHeight = 10.sp,
                        maxLines = 1,
                        color = colors.secondaryContent,
                    )
                }
                if (i < total - 1) Spacer(Modifier.width(2.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        RoundTeamRow(map.mainTeam, map, total, teamId = 1)
        Spacer(Modifier.height(4.dp))
        RoundTeamRow(map.guestTeam, map, total, teamId = 2)
    }
}

@Composable
private fun RoundTeamRow(team: RoundTeam?, map: MapRoundData, total: Int, teamId: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TeamSlot(team)
        repeat(total) { i ->
            if (i > 0 && i % ROUND_GROUP_SIZE == 0) Spacer(Modifier.width(8.dp))
            RoundCellBox(entry = map.rounds.getOrNull(i), teamId = teamId)
            if (i < total - 1) Spacer(Modifier.width(2.dp))
        }
    }
}

private val CELL_SIZE = 20.dp

/** 行首队伍槽：logo 20 + 间距 6 + 队名 38，固定 64dp 供回合号行对齐 */
@Composable
private fun TeamSlot(team: RoundTeam?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.width(64.dp),
    ) {
        TeamLogo(team?.icon, size = 20)
        Spacer(Modifier.width(6.dp))
        Text(
            team?.short ?: team?.name.orEmpty(),
            style = GlasmioTheme.textStyles.caption2,
            fontWeight = FontWeight.SemiBold,
            color = GlasmioTheme.colors.secondaryContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(38.dp),
        )
    }
}

@Composable
private fun RoundCellBox(entry: RoundEntry?, teamId: Int) {
    val colors = GlasmioTheme.colors
    val shape = ContinuousRoundedRectangle(3.dp)
    when {
        entry == null || entry.winTeam == 0 -> Box(
            Modifier
                .size(CELL_SIZE)
                .clip(shape)
                .border(1.dp, colors.tertiaryContent, shape),
        )
        entry.winTeam != teamId -> Box(
            Modifier
                .size(CELL_SIZE)
                .clip(shape)
                .background(colors.systemGray5),
        )
        else -> {
            val bg = when (entry.winCamp) {
                1 -> DEFENSE_WIN_COLOR
                2 -> ATTACK_WIN_COLOR
                else -> colors.accent
            }
            Box(
                Modifier
                    .size(CELL_SIZE)
                    .clip(shape)
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                WinIcon(entry.mode, size = 12)
            }
        }
    }
}

/** 获胜方式小图标（白色绘于色块上，图例中可换色） */
@Composable
private fun WinIcon(mode: Int, size: Int, tint: Color = Color.White) {
    Canvas(Modifier.size(size.dp)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
        when (mode) {
            MODE_DETONATE -> {
                // 爆能器：束身瓶体 + 宽底座
                drawPath(
                    Path().apply {
                        moveTo(w * 0.38f, h * 0.82f)
                        lineTo(w * 0.38f, h * 0.4f)
                        quadraticTo(w * 0.5f, h * 0.12f, w * 0.62f, h * 0.4f)
                        lineTo(w * 0.62f, h * 0.82f)
                        close()
                    },
                    tint,
                )
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * 0.24f, h * 0.82f),
                    size = Size(w * 0.52f, h * 0.14f),
                    cornerRadius = CornerRadius(w * 0.06f),
                )
            }
            MODE_DEFUSE -> {
                // 剪线钳：交叉刀刃 + 双圆环手柄
                drawLine(tint, Offset(w * 0.14f, h * 0.08f), Offset(w * 0.5f, h * 0.56f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.86f, h * 0.08f), Offset(w * 0.5f, h * 0.56f), stroke.width, StrokeCap.Round)
                drawCircle(tint, radius = w * 0.13f, center = Offset(w * 0.3f, h * 0.82f), style = stroke)
                drawCircle(tint, radius = w * 0.13f, center = Offset(w * 0.7f, h * 0.82f), style = stroke)
            }
            MODE_TIME -> {
                // 沙漏
                drawPath(
                    Path().apply {
                        moveTo(w * 0.2f, h * 0.1f)
                        lineTo(w * 0.8f, h * 0.1f)
                        lineTo(w * 0.5f, h * 0.5f)
                        close()
                    },
                    tint,
                )
                drawPath(
                    Path().apply {
                        moveTo(w * 0.2f, h * 0.9f)
                        lineTo(w * 0.8f, h * 0.9f)
                        lineTo(w * 0.5f, h * 0.5f)
                        close()
                    },
                    tint,
                )
            }
            else -> {
                // 歼灭：交叉剑
                drawLine(tint, Offset(w * 0.16f, h * 0.12f), Offset(w * 0.84f, h * 0.88f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.84f, h * 0.12f), Offset(w * 0.16f, h * 0.88f), stroke.width, StrokeCap.Round)
            }
        }
    }
}
