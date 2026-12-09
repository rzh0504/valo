package com.rzh.valo.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.IosPageHorizontalPadding
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.createAnimatedBlurComposeRenderEffect
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderAction
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderCollapseDefaults
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderScrollState
import io.github.neoruaa.glasmio.scaffold.GlasmioPageBody
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioHeaderCollapseState
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioHeaderScrollEdgeState
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 页面实例键：同一路由重复进入时也要有独立身份（返回栈、顶栏与滚动状态都按实例保存）。
 * [tab] 为进入时所在页签，[level] 为该实例在页签栈中的深度（0 表示页签根页）。
 */
@Serializable
internal data class EntryKey(val route: Route, val tab: Route, val uid: String, val level: Int) :
    java.io.Serializable

internal fun entryKey(route: Route, tab: Route = route, level: Int = 0): EntryKey =
    EntryKey(route, tab, UUID.randomUUID().toString(), level)

/** 顶栏与滚动状态归属单个页面实例 */
internal class ValoHeaderEntry(val alwaysCompact: Boolean) {
    var collapseProgress by mutableStateOf<State<Float>?>(null)
    val scroll = GlasmioHeaderScrollState(
        collapseProgress = { collapseProgress?.value ?: if (alwaysCompact) 1f else 0f },
    )
    var actions by mutableStateOf<List<GlasmioHeaderAction>?>(null)
    var pageScroll by mutableStateOf<ScrollableState?>(null)
}

internal val LocalValoHeaderEntry = staticCompositionLocalOf<ValoHeaderEntry> { error("Missing header entry") }
internal val LocalValoBodyPadding = staticCompositionLocalOf { PaddingValues() }

/** 顶栏渐进模糊开关（设置页可关闭） */
internal val LocalHeaderBlurEnabled = staticCompositionLocalOf { true }

/** 把页面自身的滚动容器交给底栏收起/展开手势与顶栏材质 */
@Composable
internal fun BindValoPageScroll(scroll: ScrollableState) {
    val entry = LocalValoHeaderEntry.current
    DisposableEffect(entry, scroll) {
        entry.pageScroll = scroll
        onDispose { if (entry.pageScroll === scroll) entry.pageScroll = null }
    }
}

/** 页面把顶栏操作注册到共享顶栏（离开页面时自动清空） */
@Composable
internal fun BindValoHeaderActions(actions: List<GlasmioHeaderAction>) {
    val entry = LocalValoHeaderEntry.current
    SideEffect { entry.actions = actions }
    DisposableEffect(entry) { onDispose { entry.actions = null } }
}

/** 跨页签切换走淡入淡出；同一页签内的推入/弹出走 iOS 位移 */
internal fun usesTabTransition(from: EntryKey, to: EntryKey): Boolean {
    if (from.tab != to.tab) return true
    if (from == to) return false
    return from.level == 0 && to.level == 0
}

internal val entryJson = Json { ignoreUnknownKeys = true }

/** 页签根页布局：大标题随滚动折叠 */
internal data class ValoPageLayout(
    val title: String,
    val padding: PaddingValues,
    val listState: LazyListState,
    val collapseProgress: State<Float>,
)

/** 页签根页：懒列表 + 可折叠大标题 + 滚动边缘模糊；内容可叠加悬浮元素（如回今天按钮） */
@Composable
internal fun ValoTabPage(
    title: String,
    bottomPadding: Dp,
    listState: LazyListState = rememberLazyListState(),
    content: @Composable BoxScope.(ValoPageLayout) -> Unit,
) {
    val entry = LocalValoHeaderEntry.current
    BindValoPageScroll(listState)
    val collapseProgress = rememberGlasmioHeaderCollapseState(listState)
    SideEffect { entry.collapseProgress = collapseProgress }
    val scrollEdge = rememberGlasmioHeaderScrollEdgeState(listState)
    val blurEnabled = LocalHeaderBlurEnabled.current
    GlasmioPageBody(
        contentPadding = valoBodyPadding(bottomPadding),
        scrollBarState = listState,
        topBarBlurProgress = { if (blurEnabled) scrollEdge.value else 0f },
    ) { padding ->
        content(ValoPageLayout(title, padding, listState, collapseProgress))
    }
}

/** 页签根页（固定条版）：列表上方有常驻控件条（如赛程的日期区间），粘性头固定在常驻条下方 */
@Composable
internal fun ValoPinnedTabPage(
    bottomPadding: Dp,
    listState: LazyListState = rememberLazyListState(),
    pinned: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    BindValoPageScroll(listState)
    val scrollEdge = rememberGlasmioHeaderScrollEdgeState(listState)
    val blurEnabled = LocalHeaderBlurEnabled.current
    GlasmioPageBody(
        contentPadding = valoBodyPadding(bottomPadding),
        scrollBarState = listState,
        topBarBlurProgress = { if (blurEnabled) scrollEdge.value else 0f },
    ) { padding ->
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(padding.calculateTopPadding()))
            pinned()
            content(padding)
        }
    }
}

/** 详情页：标题常驻顶栏（不折叠），滚动时顶栏材质连续渐显 */
@Composable
internal fun ValoDetailPage(
    bottomPadding: Dp,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable BoxScope.(PaddingValues, ScrollState) -> Unit,
) {
    BindValoPageScroll(scrollState)
    val edgePx = with(LocalDensity.current) { GlasmioHeaderCollapseDefaults.EnterBreakpoint.toPx() }
    val scrollEdge = remember(scrollState, edgePx) {
        derivedStateOf { (scrollState.value / edgePx).coerceIn(0f, 1f) }
    }
    val blurEnabled = LocalHeaderBlurEnabled.current
    GlasmioPageBody(
        contentPadding = valoBodyPadding(bottomPadding),
        scrollBarState = scrollState,
        topBarBlurProgress = { if (blurEnabled) scrollEdge.value else 0f },
        content = { padding -> content(padding, scrollState) },
    )
}

/** 详情页（懒加载列表版）：长列表页面用它替代整段 Column 滚动 */
@Composable
internal fun ValoLazyDetailPage(
    bottomPadding: Dp,
    listState: LazyListState = rememberLazyListState(),
    content: @Composable BoxScope.(PaddingValues, LazyListState) -> Unit,
) {
    BindValoPageScroll(listState)
    val scrollEdge = rememberGlasmioHeaderScrollEdgeState(listState)
    val blurEnabled = LocalHeaderBlurEnabled.current
    GlasmioPageBody(
        contentPadding = valoBodyPadding(bottomPadding),
        scrollBarState = listState,
        topBarBlurProgress = { if (blurEnabled) scrollEdge.value else 0f },
        content = { padding -> content(padding, listState) },
    )
}

@Composable
private fun valoBodyPadding(bottomPadding: Dp): PaddingValues {
    val hostPadding = LocalValoBodyPadding.current
    return PaddingValues(
        start = IosPageHorizontalPadding,
        top = hostPadding.calculateTopPadding(),
        end = IosPageHorizontalPadding,
        bottom = bottomPadding + 24.dp,
    )
}

/** 随滚动折叠的大标题：淡出 + 轻微缩小 + 模糊 */
@Composable
internal fun ValoLargeTitle(title: String, collapse: State<Float>) {
    Text(
        title,
        style = IosTypography.largeTitle,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val progress = collapse.value.coerceIn(0f, 1f)
                alpha = 1f - progress
                scaleX = 1f - 0.04f * progress
                scaleY = scaleX
                transformOrigin = TransformOrigin(0f, 0.5f)
                val blurPx = 6.dp.toPx() * progress
                clip = blurPx >= 0.5f
                renderEffect = if (blurPx >= 0.5f) {
                    createAnimatedBlurComposeRenderEffect(blurPx, android.graphics.Shader.TileMode.CLAMP, size)
                } else {
                    null
                }
            }
            .offset(y = (-10).dp)
            .padding(horizontal = 4.dp, vertical = 6.dp),
    )
}
