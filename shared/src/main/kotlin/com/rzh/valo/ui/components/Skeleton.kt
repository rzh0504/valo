package com.rzh.valo.ui.components

import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule

/** 文本占位条统一连续圆角 */
internal val SkeletonBarShape: Shape = squircleShape(4.dp)

/**
 * 骨架屏透明度脉冲；系统动画缩放为 0（减少动态效果）时返回静态 1f 且不启动无限动画。
 */
@Composable
fun rememberSkeletonPulse(animate: Boolean = true): State<Float> {
    val context = LocalContext.current
    val scale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
    val staticPulse = remember { mutableFloatStateOf(1f) }
    if (!animate || scale == 0f) return staticPulse
    val transition = rememberInfiniteTransition(label = "skeleton")
    return transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "skeletonPulse",
    )
}

/** 骨架灰块（对无障碍隐藏，由外层区域统一播报一次加载中） */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, pulse: State<Float>, shape: Shape = Capsule()) {
    Box(
        modifier
            .clearAndSetSemantics { }
            .clip(shape)
            .background(valoSkeletonColor())
            .graphicsLayer { alpha = pulse.value },
    )
}

/** 独立加载区域语义：读屏聚焦一次并报不确定进度，内部灰块不单独聚焦 */
internal fun Modifier.skeletonRegionSemantics(label: String): Modifier =
    semantics(mergeDescendants = false) {
        contentDescription = label
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    }

/** 文本行槽位：外层行高盒对齐真实 Text 行高，内部按比例画短条并垂直居中 */
@Composable
internal fun SkeletonLineSlot(
    pulse: State<Float>,
    lineHeight: Dp,
    fraction: Float,
    barHeight: Dp,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.CenterStart,
) {
    Box(modifier.fillMaxWidth().height(lineHeight), contentAlignment = contentAlignment) {
        SkeletonBlock(Modifier.fillMaxWidth(fraction).height(barHeight), pulse, SkeletonBarShape)
    }
}

/** 赛程日期头占位：24dp 文本行高盒 + 上下内边距（ScheduleScreen 传 6dp，无内边距日期头传 0dp） */
@Composable
internal fun SkeletonDayHeader(
    pulse: State<Float>,
    width: Dp,
    modifier: Modifier = Modifier,
    verticalPadding: Dp = 6.dp,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(vertical = verticalPadding).height(24.dp),
    ) {
        SkeletonBlock(Modifier.size(width, 16.dp), pulse, SkeletonBarShape)
    }
}

/** 表格表头带占位：保留 32dp 带底色与左侧一根标签条，不画右侧碎列条 */
@Composable
internal fun SkeletonTableBand(
    pulse: State<Float>,
    labelWidth: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxWidth().height(32.dp).background(tableHeaderBandColor()),
        contentAlignment = Alignment.CenterStart,
    ) {
        SkeletonBlock(Modifier.padding(start = 12.dp).size(labelWidth, 11.dp), pulse, SkeletonBarShape)
    }
}

/**
 * 比赛骨架卡：外容器圆角、底色、内边距与行高同 [MatchCard]，不响应点击。
 */
@Composable
fun SkeletonMatchCard(pulse: State<Float>, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MatchCardShape)
            .background(valoCardColor())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clearAndSetSemantics { },
    ) {
        // 行高由 StatusPill（实测 26.5dp）撑开：时间条 + 状态胶囊 + BO 条
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(26.5.dp),
        ) {
            SkeletonBlock(Modifier.size(34.dp, 14.dp), pulse, SkeletonBarShape)
            Spacer(Modifier.width(8.dp))
            SkeletonBlock(Modifier.size(60.dp, 26.5.dp), pulse, Capsule())
            Spacer(Modifier.weight(1f))
            SkeletonBlock(Modifier.size(26.dp, 14.dp), pulse, SkeletonBarShape)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(30.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    SkeletonBlock(Modifier.fillMaxWidth(0.62f).height(16.dp), pulse, SkeletonBarShape)
                }
                Spacer(Modifier.width(8.dp))
                SkeletonBlock(Modifier.size(30.dp), pulse, squircleShape(8.dp))
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.width(76.dp), contentAlignment = Alignment.Center) {
                SkeletonBlock(Modifier.size(40.dp, 24.dp), pulse, SkeletonBarShape)
            }
            Spacer(Modifier.width(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                SkeletonBlock(Modifier.size(30.dp), pulse, squircleShape(8.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    SkeletonBlock(Modifier.fillMaxWidth(0.62f).height(16.dp), pulse, SkeletonBarShape)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SkeletonLineSlot(pulse, lineHeight = 22.dp, fraction = 0.55f, barHeight = 14.dp)
    }
}
