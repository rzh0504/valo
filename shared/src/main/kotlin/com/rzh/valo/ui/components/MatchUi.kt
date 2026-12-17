package com.rzh.valo.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.kyant.shapes.Capsule
import com.rzh.valo.data.HaojiaoApi
import com.rzh.valo.data.MatchItem
import com.rzh.valo.data.MatchStatus
import com.rzh.valo.data.Participant
import com.rzh.valo.data.formatTime
import com.rzh.valo.data.resolveTeamLogo
import com.rzh.valo.ui.LocalTeamLogoMap
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray4
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableConfiguration
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableView

/** 未开赛的相对开赛时间；已到点/已开赛返回 null */
fun relativeStartLabel(startTime: Long, now: Long = com.rzh.valo.data.nowMillis()): String? {
    val minutes = (startTime - now) / 60_000
    return when {
        startTime <= now -> null
        minutes < 1 -> "即将开始"
        minutes < 60 -> "$minutes 分钟后"
        else -> "${minutes / 60} 小时后"
    }
}

/** 按压回弹：按下去轻微缩小，松手弹回 */
fun Modifier.bouncyPress(interactionSource: MutableInteractionSource): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 800f),
        label = "pressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** 队伍/英雄图标：原样展示不裁切、不加底框；传入 [teamNames] 时优先使用虎扑队徽，加载失败自动回退号角原图 */
@Composable
fun TeamLogo(
    path: String?,
    size: Int,
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    teamNames: List<String?> = emptyList(),
) {
    val fallbackUrl = HaojiaoApi.imageUrl(path)
    val primaryUrl = if (teamNames.isNotEmpty()) resolveTeamLogo(LocalTeamLogoMap.current, teamNames) else null
    var primaryFailed by remember(primaryUrl) { mutableStateOf(false) }
    val activeUrl = if (primaryUrl != null && !primaryFailed) primaryUrl else fallbackUrl
    val resolvedShape = shape ?: squircleShape(8.dp)
    if (activeUrl != null) {
        AsyncImage(
            model = activeUrl,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            onError = {
                if (primaryUrl != null && !primaryFailed && fallbackUrl != null && fallbackUrl != primaryUrl) {
                    primaryFailed = true
                }
            },
            modifier = modifier
                .size(size.dp)
                .clip(resolvedShape),
        )
    } else {
        Box(modifier.size(size.dp))
    }
}

@Composable
fun StatusPill(status: Int, modifier: Modifier = Modifier) {
    val colors = GlasmioTheme.colors
    val (label, container, content) = when {
        status == MatchStatus.LIVE -> Triple(
            "进行中",
            colors.accent.copy(alpha = 0.16f),
            colors.accent,
        )
        status == MatchStatus.FINISHED -> Triple("已结束", colors.systemGray5, colors.secondaryContent)
        else -> Triple("未开始", colors.systemGray5, colors.content)
    }
    Box(
        modifier = modifier
            .clip(Capsule())
            .background(container),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            if (status == MatchStatus.LIVE) LiveDot(color = content)
            Text(
                label,
                style = GlasmioTheme.textStyles.footnote,
                fontWeight = FontWeight.SemiBold,
                color = content,
            )
        }
    }
}

@Composable
fun LiveDot(color: Color = GlasmioTheme.colors.accent) {
    // A static marker avoids one frame-clock animation per live card on the home list.
    Box(
        Modifier
            .padding(end = 6.dp)
            .size(7.dp)
            .clip(Capsule())
            .background(color),
    )
}

/** 骨架屏透明度脉冲；交给 graphicsLayer 读取，避免每帧重组 */
@Composable
fun rememberSkeletonPulse(): State<Float> {
    val transition = rememberInfiniteTransition(label = "skeleton")
    return transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "skeletonPulse",
    )
}

/** 骨架灰块（卡片底色为 systemGray5，占位块用深一档的 systemGray4 保证可见） */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, pulse: State<Float>, shape: Shape = Capsule()) {
    Box(
        modifier
            .clip(shape)
            .background(GlasmioTheme.colors.systemGray4)
            .graphicsLayer { alpha = pulse.value },
    )
}

/** 比赛卡统一连续圆角：骨架卡与实卡共用，避免加载前后圆角不一致 */
private val MatchCardShape = squircleShape(20.dp)

/** 骨架比赛卡：圆角、内边距与三行高度同 [MatchCard]，内部灰块做简化 */
@Composable
fun SkeletonMatchCard(pulse: State<Float>, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MatchCardShape)
            .background(valoCardColor())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(26.dp),
        ) {
            SkeletonBlock(Modifier.size(96.dp, 16.dp), pulse)
            Spacer(Modifier.weight(1f))
            SkeletonBlock(Modifier.size(28.dp, 14.dp), pulse)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(30.dp),
        ) {
            SkeletonBlock(Modifier.weight(1f).height(16.dp), pulse, squircleShape(4.dp))
            Spacer(Modifier.width(8.dp))
            SkeletonBlock(Modifier.size(30.dp), pulse, squircleShape(8.dp))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.width(76.dp), contentAlignment = Alignment.Center) {
                SkeletonBlock(Modifier.size(40.dp, 24.dp), pulse, squircleShape(4.dp))
            }
            Spacer(Modifier.width(10.dp))
            SkeletonBlock(Modifier.size(30.dp), pulse, squircleShape(8.dp))
            Spacer(Modifier.width(8.dp))
            SkeletonBlock(Modifier.weight(1f).height(16.dp), pulse, squircleShape(4.dp))
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.height(20.dp), contentAlignment = Alignment.CenterStart) {
            SkeletonBlock(Modifier.fillMaxWidth(0.55f).height(14.dp), pulse)
        }
    }
}

@Composable
fun LoadingPane(modifier: Modifier = Modifier, label: String = "正在获取赛程") {
    GlasmioContentUnavailableView(
        GlasmioContentUnavailableConfiguration.loading(label),
        modifier,
    )
}

@Composable
fun MatchCard(
    item: MatchItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 未开赛时在时间旁追加相对开赛时间（仅今天页使用，跨天窗口无意义） */
    showCountdown: Boolean = false,
    nowMillis: Long = com.rzh.valo.data.nowMillis(),
) {
    val colors = GlasmioTheme.colors
    val versus = item.versus
    val main = versus?.mainCamp?.firstOrNull()
    val guest = versus?.guestCamp?.firstOrNull()
    val mainWon = item.isFinished && versus?.isMainWin == 1
    val guestWon = item.isFinished && versus?.isMainWin == 2

    Column(
        modifier
            .fillMaxWidth()
            .clip(MatchCardShape)
            .background(valoCardColor())
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                formatTime(item.startTime),
                style = GlasmioTheme.textStyles.footnote,
                color = colors.secondaryContent,
            )
            Spacer(Modifier.width(8.dp))
            StatusPill(item.status)
            if (showCountdown && item.status == MatchStatus.SCHEDULED) {
                relativeStartLabel(item.startTime, nowMillis)?.let { label ->
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label,
                        style = GlasmioTheme.textStyles.footnote,
                        color = colors.accent,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                "BO${item.boNum}",
                style = GlasmioTheme.textStyles.footnote,
                color = colors.secondaryContent,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamSide(main, mainWon, alignEnd = true, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            ScoreCenter(item, modifier = Modifier.width(76.dp))
            Spacer(Modifier.width(10.dp))
            TeamSide(guest, guestWon, alignEnd = false, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            subtitle(item),
            style = GlasmioTheme.textStyles.subheadline,
            color = colors.secondaryContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun subtitle(item: MatchItem): String {
    val parts = listOfNotNull(
        item.group?.nameMain,
        item.stage?.name,
        item.scheduleName?.takeIf { it.isNotBlank() },
    )
    return parts.joinToString(" · ").ifBlank { item.tournament?.nameMain.orEmpty() }
}

@Composable
private fun TeamSide(participant: Participant?, winner: Boolean, alignEnd: Boolean, modifier: Modifier = Modifier) {
    val colors = GlasmioTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (alignEnd) {
            Text(
                participant?.displayName ?: "待定",
                style = GlasmioTheme.textStyles.body,
                fontWeight = if (winner) FontWeight.Bold else FontWeight.Normal,
                color = if (winner) colors.accent else colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
            )
            Spacer(Modifier.width(8.dp))
        }
        TeamLogo(
            participant?.icon,
            size = 30,
            teamNames = listOf(participant?.nameShort, participant?.nameMain),
        )
        if (!alignEnd) {
            Spacer(Modifier.width(8.dp))
            Text(
                participant?.displayName ?: "待定",
                style = GlasmioTheme.textStyles.body,
                fontWeight = if (winner) FontWeight.Bold else FontWeight.Normal,
                color = if (winner) colors.accent else colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ScoreCenter(item: MatchItem, modifier: Modifier = Modifier) {
    val versus = item.versus
    val colors = GlasmioTheme.colors
    val showScore = (item.isLive || item.isFinished) && versus?.mainCamp?.isNotEmpty() == true
    Box(modifier, contentAlignment = Alignment.Center) {
        if (showScore) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScoreText(versus.mainScore ?: "0", item.isFinished && versus.isMainWin == 1)
                Text(
                    " : ",
                    style = GlasmioTheme.textStyles.body,
                    color = colors.secondaryContent,
                )
                ScoreText(versus.guestScore ?: "0", item.isFinished && versus.isMainWin == 2)
            }
        } else {
            Text(
                "vs",
                style = GlasmioTheme.textStyles.body,
                color = colors.secondaryContent,
            )
        }
    }
}

@Composable
private fun ScoreText(score: String, isWinner: Boolean) {
    val colors = GlasmioTheme.colors
    Text(
        score,
        style = GlasmioTheme.textStyles.title2,
        fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Normal,
        color = if (isWinner) colors.accent else colors.content,
    )
}
