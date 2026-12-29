package com.rzh.valo.ui.skeleton

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rzh.valo.data.MatchStatus
import com.rzh.valo.data.ThemeMode
import com.rzh.valo.data.formatCnDateWithWeekday
import com.rzh.valo.data.todayCn
import com.rzh.valo.ui.ValoLargeTitle
import com.rzh.valo.ui.ValoPageLayout
import com.rzh.valo.ui.components.MatchCard
import com.rzh.valo.ui.components.SkeletonBlock
import com.kyant.shapes.Capsule
import com.rzh.valo.ui.components.SkeletonMatchCard
import com.rzh.valo.ui.components.rememberSkeletonPulse
import com.rzh.valo.ui.detail.ForesightSkeletonCard
import com.rzh.valo.ui.detail.MatchDetailHeaderSkeleton
import com.rzh.valo.ui.detail.MatchDetailSkeleton
import com.rzh.valo.ui.home.HomeSkeletonCards
import com.rzh.valo.ui.icons.ValoSymbolResolver
import com.rzh.valo.ui.player.PlayerDetailSkeleton
import com.rzh.valo.ui.schedule.ScheduleSkeleton
import com.rzh.valo.ui.team.DetailsSkeleton
import com.rzh.valo.ui.team.RewardCardSkeleton
import com.rzh.valo.ui.team.TeamDetailSkeleton
import com.rzh.valo.ui.team.TeamRewardsSkeleton
import com.rzh.valo.ui.team.TeamScheduleSkeleton
import com.rzh.valo.ui.theme.ValoTheme
import com.rzh.valo.ui.tournament.IntegralTableSkeleton
import com.rzh.valo.ui.tournament.SkeletonTournamentCard
import com.rzh.valo.ui.tournament.TournamentDetailSkeleton
import com.rzh.valo.ui.tournament.TournamentSkeleton
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosCardGroupSpacing
import io.github.neoruaa.glasmio.core.IosPageHorizontalPadding
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.icons.GlasmioIconProvider
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalContentPadding

/**
 * 预览全部直接渲染生产 src/main 的骨架实现；fixture 与对照标签只存在于 src/debug。
 * 静态 pulse = 1f 输出 Still 图；HomeSkeletonDark 使用真实 rememberSkeletonPulse 校验动画运行路径。
 */

private val StillPulse = mutableFloatStateOf(1f)

@Composable
private fun PreviewRoot(mode: ThemeMode, content: @Composable () -> Unit) {
    ValoTheme(themeMode = mode, liquidGlassEnabled = false) {
        GlasmioIconProvider(resolver = ValoSymbolResolver) {
            val bg = GlasmioTheme.colors.groupedBackground
            GlasmioBackdropHost(
                sampledColor = bg,
                modifier = Modifier.fillMaxSize().background(bg),
            ) { _ -> content() }
        }
    }
}

private fun pagePadding(top: Float = 16f) = PaddingValues(
    horizontal = IosPageHorizontalPadding,
    vertical = top.dp,
)

// ---------- 1. 比赛卡对照：实卡 / 已接入骨架 ----------

@Composable
private fun MatchCardCompareContent(mode: ThemeMode) {
    PreviewRoot(mode) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("实卡 Original", color = GlasmioTheme.colors.secondaryContent, style = GlasmioTheme.textStyles.footnote)
            MatchCard(fixtureMatch("1", main = "EDG", guest = "BLG"), onClick = {})
            Text("已接入比赛骨架", color = GlasmioTheme.colors.secondaryContent, style = GlasmioTheme.textStyles.footnote)
            SkeletonMatchCard(pulse = StillPulse)
        }
    }
}

@Preview(name = "SkelEcho MatchCard Compare Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 380)
@Composable
private fun MatchCardCompareLight() = MatchCardCompareContent(ThemeMode.LIGHT)

@Preview(name = "SkelEcho MatchCard Compare Dark", showBackground = true, backgroundColor = 0xFF0D0E12, widthDp = 393, heightDp = 380)
@Composable
private fun MatchCardCompareDark() = MatchCardCompareContent(ThemeMode.DARK)

@Preview(name = "SkelEcho MatchCard FontScale 1.3", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 480, fontScale = 1.3f)
@Composable
private fun MatchCardCompareFontScale() = MatchCardCompareContent(ThemeMode.LIGHT)

// ---------- 2. 赛事卡对照 ----------

@Composable
private fun TournamentCardCompareContent(mode: ThemeMode) {
    PreviewRoot(mode) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("实卡 Original（未开始 + 等级 + 赛区）", color = GlasmioTheme.colors.secondaryContent, style = GlasmioTheme.textStyles.footnote)
            OriginalTournamentCardFixture(fixtureTournament("启点赛"))
            Text("已接入赛事骨架", color = GlasmioTheme.colors.secondaryContent, style = GlasmioTheme.textStyles.footnote)
            SkeletonTournamentCard(pulse = StillPulse)
            Text("实卡 Original（已结束 + 无等级 + 无赛区）", color = GlasmioTheme.colors.secondaryContent, style = GlasmioTheme.textStyles.footnote)
            OriginalTournamentCardFixture(fixtureTournament("源能亚洲邀请赛", level = null, status = MatchStatus.FINISHED, zoneName = null))
        }
    }
}

@Preview(name = "SkelEcho TournamentCard Compare Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 470)
@Composable
private fun TournamentCardCompareLight() = TournamentCardCompareContent(ThemeMode.LIGHT)

@Preview(name = "SkelEcho TournamentCard Compare Dark", showBackground = true, backgroundColor = 0xFF0D0E12, widthDp = 393, heightDp = 470)
@Composable
private fun TournamentCardCompareDark() = TournamentCardCompareContent(ThemeMode.DARK)

// ---------- 3. 详情头部与表格对照 ----------

@Preview(name = "SkelEcho MatchDetail Header Original Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 270)
@Composable
private fun MatchDetailHeaderOriginalLight() = PreviewRoot(ThemeMode.LIGHT) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = IosPageHorizontalPadding, vertical = 16.dp)) {
        OriginalMatchDetailHeaderFixture(fixtureMatch("m1", status = MatchStatus.LIVE, mainScore = "1", guestScore = "0"))
    }
}

@Preview(name = "SkelEcho MatchDetail Header Skeleton Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 270)
@Composable
private fun MatchDetailHeaderSkeletonLight() = PreviewRoot(ThemeMode.LIGHT) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = IosPageHorizontalPadding, vertical = 16.dp)) {
        MatchDetailHeaderSkeleton(StillPulse)
    }
}

@Preview(name = "SkelEcho TeamTables Original Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 700)
@Composable
private fun TeamTablesOriginalLight() = PreviewRoot(ThemeMode.LIGHT) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = IosPageHorizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing),
    ) {
        OriginalRecentMatchesTableFixture()
        OriginalMapTableFixture()
    }
}

@Preview(name = "SkelEcho TeamTables Skeleton Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 700)
@Composable
private fun TeamTablesSkeletonLight() = PreviewRoot(ThemeMode.LIGHT) {
    DetailsSkeleton(
        pulse = StillPulse,
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = IosPageHorizontalPadding, vertical = 12.dp),
    )
}

@Preview(name = "SkelEcho RewardCard Compare Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 280)
@Composable
private fun RewardCardCompareLight() = PreviewRoot(ThemeMode.LIGHT) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = IosPageHorizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("实卡名次卡 Original", style = GlasmioTheme.textStyles.footnote, color = GlasmioTheme.colors.secondaryContent)
        OriginalRewardCardFixture(fixtureReward())
        Text("已接入名次骨架卡", style = GlasmioTheme.textStyles.footnote, color = GlasmioTheme.colors.secondaryContent)
        RewardCardSkeleton(StillPulse)
    }
}

@Preview(name = "SkelEcho SubSection Skeletons Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 640)
@Composable
private fun SubSectionSkeletonsLight() = PreviewRoot(ThemeMode.LIGHT) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = IosPageHorizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column {
            Text("赛前前瞻", style = GlasmioTheme.textStyles.title3, fontWeight = FontWeight.SemiBold, color = GlasmioTheme.colors.content)
            Box(Modifier.padding(top = 10.dp)) { ForesightSkeletonCard(StillPulse) }
        }
        IntegralTableSkeleton(StillPulse, rows = 5)
    }
}

// ---------- 4. 整屏骨架（直接调用各 Screen 的生产骨架） ----------

@Composable
private fun HomePagePreview(pulse: State<Float>, mode: ThemeMode) {
    PreviewRoot(mode) {
        val padding = pagePadding(24f)
        LazyColumn(
            state = rememberLazyListState(),
            modifier = Modifier.fillMaxSize().consumeWindowInsets(padding),
            contentPadding = glasmioHorizontalContentPadding(padding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") { ValoLargeTitle("今天", remember { mutableFloatStateOf(0f) }) }
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        formatCnDateWithWeekday(todayCn()),
                        style = GlasmioTheme.textStyles.subheadline,
                        color = GlasmioTheme.colors.secondaryContent,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) { SkeletonBlock(Modifier.size(88.dp, 28.dp), pulse, Capsule()) }
                    }
                }
            }
            item(key = "loading_skeleton") { HomeSkeletonCards(pulse) }
        }
    }
}

@Preview(name = "SkelEcho Home Skeleton Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 852)
@Composable
private fun HomeSkeletonLight() = HomePagePreview(StillPulse, ThemeMode.LIGHT)

@Preview(name = "SkelEcho Home Skeleton Dark", showBackground = true, backgroundColor = 0xFF0D0E12, widthDp = 393, heightDp = 852)
@Composable
private fun HomeSkeletonDark() = HomePagePreview(rememberSkeletonPulse(animate = true), ThemeMode.DARK)

@Preview(name = "SkelEcho Schedule Skeleton Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 852)
@Composable
private fun ScheduleSkeletonLight() = PreviewRoot(ThemeMode.LIGHT) {
    ScheduleSkeleton(ValoPageLayout("赛程", pagePadding(24f), rememberLazyListState(), mutableFloatStateOf(0f)), StillPulse)
}

@Preview(name = "SkelEcho Schedule Skeleton Dark", showBackground = true, backgroundColor = 0xFF0D0E12, widthDp = 393, heightDp = 852)
@Composable
private fun ScheduleSkeletonDark() = PreviewRoot(ThemeMode.DARK) {
    ScheduleSkeleton(ValoPageLayout("赛程", pagePadding(24f), rememberLazyListState(), mutableFloatStateOf(0f)), StillPulse)
}

@Preview(name = "SkelEcho TournamentList Skeleton Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 852)
@Composable
private fun TournamentListSkeletonLight() = PreviewRoot(ThemeMode.LIGHT) {
    TournamentSkeleton(pagePadding(24f), StillPulse)
}

@Preview(name = "SkelEcho MatchDetail Skeleton Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 852)
@Composable
private fun MatchDetailSkeletonLight() = PreviewRoot(ThemeMode.LIGHT) {
    MatchDetailSkeleton(pagePadding(24f), StillPulse)
}

@Preview(name = "SkelEcho MatchDetail Skeleton Dark", showBackground = true, backgroundColor = 0xFF0D0E12, widthDp = 393, heightDp = 852)
@Composable
private fun MatchDetailSkeletonDark() = PreviewRoot(ThemeMode.DARK) {
    MatchDetailSkeleton(pagePadding(24f), StillPulse)
}

@Preview(name = "SkelEcho TournamentDetail Skeleton Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 852)
@Composable
private fun TournamentDetailSkeletonLight() = PreviewRoot(ThemeMode.LIGHT) {
    TournamentDetailSkeleton(pagePadding(24f), StillPulse)
}

@Preview(name = "SkelEcho TeamDetail Skeleton Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 852)
@Composable
private fun TeamDetailSkeletonLight() = PreviewRoot(ThemeMode.LIGHT) {
    TeamDetailSkeleton(pagePadding(24f), iconPath = null, pulse = StillPulse)
}

@Preview(name = "SkelEcho TeamDetail Skeleton Dark", showBackground = true, backgroundColor = 0xFF0D0E12, widthDp = 393, heightDp = 852)
@Composable
private fun TeamDetailSkeletonDark() = PreviewRoot(ThemeMode.DARK) {
    TeamDetailSkeleton(pagePadding(24f), iconPath = null, pulse = StillPulse)
}

@Preview(name = "SkelEcho PlayerDetail Skeleton Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 852)
@Composable
private fun PlayerDetailSkeletonLight() = PreviewRoot(ThemeMode.LIGHT) {
    PlayerDetailSkeleton(pagePadding(24f), fallbackName = "ZmjjKK", fallbackIcon = "", pulse = StillPulse)
}

@Preview(name = "SkelEcho PlayerDetail Skeleton Dark", showBackground = true, backgroundColor = 0xFF0D0E12, widthDp = 393, heightDp = 852)
@Composable
private fun PlayerDetailSkeletonDark() = PreviewRoot(ThemeMode.DARK) {
    PlayerDetailSkeleton(pagePadding(24f), fallbackName = "ZmjjKK", fallbackIcon = "", pulse = StillPulse)
}

@Preview(name = "SkelEcho TeamSchedule Skeleton Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 852)
@Composable
private fun TeamScheduleSkeletonLight() = PreviewRoot(ThemeMode.LIGHT) {
    TeamScheduleSkeleton(pagePadding(24f), StillPulse)
}

@Preview(name = "SkelEcho TeamRewards Skeleton Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 852)
@Composable
private fun TeamRewardsSkeletonLight() = PreviewRoot(ThemeMode.LIGHT) {
    TeamRewardsSkeleton(pagePadding(24f), StillPulse)
}

// ---------- 5. 窄屏与无名称兜底校验 ----------

@Preview(name = "SkelEcho Narrow 320 MatchDetail Skeleton", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 320, heightDp = 852)
@Composable
private fun NarrowMatchDetailSkeleton() = PreviewRoot(ThemeMode.LIGHT) {
    MatchDetailSkeleton(pagePadding(24f), StillPulse)
}

@Preview(name = "SkelEcho PlayerDetail Skeleton NoFallback Light", showBackground = true, backgroundColor = 0xFFF5F6F8, widthDp = 393, heightDp = 852)
@Composable
private fun PlayerDetailSkeletonNoFallback() = PreviewRoot(ThemeMode.LIGHT) {
    PlayerDetailSkeleton(pagePadding(24f), fallbackName = "", fallbackIcon = "", pulse = StillPulse)
}
