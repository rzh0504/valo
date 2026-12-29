package com.rzh.valo.ui.team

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
import com.rzh.valo.data.TeamReward
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.Route
import com.rzh.valo.ui.ValoLazyDetailPage
import com.rzh.valo.ui.components.TeamLogo
import io.github.neoruaa.glasmio.core.GlasmioTheme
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
import com.rzh.valo.ui.components.SkeletonBarShape
import com.rzh.valo.ui.components.SkeletonBlock
import com.rzh.valo.ui.components.SkeletonLineSlot
import com.rzh.valo.ui.components.rememberSkeletonPulse
import com.rzh.valo.ui.components.skeletonRegionSemantics
import com.rzh.valo.ui.components.squircleShape
import androidx.compose.runtime.getValue

/** 战队全部赛事名次：与详情页共用行组件与仓库缓存 */
@Composable
fun TeamRewardsScreen(
    route: Route.TeamRewards,
    bottomPadding: Dp,
) {
    val container = LocalAppContainer.current
    val viewModel: TeamRewardsViewModel = viewModel(key = "teamrewards_${route.teamId}") {
        TeamRewardsViewModel(container.repository, route.teamId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    ValoLazyDetailPage(bottomPadding = bottomPadding) { padding, listState ->
        when {
            state.loading -> TeamRewardsSkeleton(padding)

            state.error != null && state.rewards.isEmpty() -> ErrorPane(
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
                RewardsList(state.rewards, padding, listState)
            }
        }
    }
}

/** 全部赛事名次首屏骨架：行高与原名次卡一致（实测 70.55dp），不绑定业务列表状态 */
@Composable
internal fun TeamRewardsSkeleton(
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
            .skeletonRegionSemantics("正在加载赛事名次"),
        contentPadding = glasmioHorizontalContentPadding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "count") {
            Box(Modifier.fillMaxWidth().height(18.5.dp), contentAlignment = Alignment.CenterStart) {
                SkeletonBlock(Modifier.size(88.dp, 12.dp), pulse, SkeletonBarShape)
            }
        }
        items(count = 7, key = { "reward_$it" }) { RewardCardSkeleton(pulse) }
    }
}

@Composable
internal fun RewardCardSkeleton(pulse: State<Float>) {
    GlasmioCard(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            SkeletonBlock(Modifier.size(40.dp), pulse, squircleShape(8.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                SkeletonLineSlot(pulse, 24.dp, 0.62f, 15.dp)
                Spacer(Modifier.height(4.dp))
                SkeletonLineSlot(pulse, 18.5.dp, 0.42f, 12.dp)
            }
            Spacer(Modifier.width(12.dp))
            SkeletonBlock(Modifier.size(30.dp, 12.dp), pulse, SkeletonBarShape)
        }
    }
}

@Composable
private fun RewardsList(
    rewards: List<TeamReward>,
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
        if (rewards.isEmpty()) {
            item(key = "empty") {
                GlasmioContentUnavailableView(
                    GlasmioContentUnavailableConfiguration.empty("暂无赛事名次"),
                    Modifier.padding(vertical = 32.dp),
                )
            }
        } else {
            item(key = "count") {
                Text(
                    "共 ${rewards.size} 项赛事",
                    style = GlasmioTheme.textStyles.footnote,
                    color = GlasmioTheme.colors.secondaryContent,
                )
            }
            items(
                items = rewards,
                key = { it.id.ifBlank { "${it.group?.id}_${it.rewardTime}" } },
            ) { reward ->
                RewardCard(reward)
            }
        }
    }
}

/** 全部名次用卡片展示：徽标 + 赛事名/日期/战绩 + 名次（不展示奖金） */
@Composable
private fun RewardCard(reward: TeamReward) {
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
