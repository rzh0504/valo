package com.rzh.valo.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplayTransitionEffects
import com.rzh.valo.data.AppContainer
import com.rzh.valo.data.Participant
import com.rzh.valo.data.ThemeMode
import com.rzh.valo.ui.detail.MatchDetailScreen
import com.rzh.valo.ui.home.HomeScreen
import com.rzh.valo.ui.icons.ValoSymbolResolver
import com.rzh.valo.ui.player.PlayerDetailScreen
import com.rzh.valo.ui.schedule.ScheduleScreen
import com.rzh.valo.ui.settings.AboutScreen
import com.rzh.valo.ui.settings.ScheduleFilterScreen
import com.rzh.valo.ui.settings.SettingsScreen
import com.rzh.valo.ui.team.TeamDetailScreen
import com.rzh.valo.ui.team.TeamRewardsScreen
import com.rzh.valo.ui.team.TeamScheduleScreen
import com.rzh.valo.ui.theme.ValoTheme
import com.rzh.valo.ui.tournament.TournamentListScreen
import com.rzh.valo.ui.tournament.TournamentScreen
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.rememberDetachedSharedGlassBackdrop
import io.github.neoruaa.glasmio.glass.rememberSharedGlassBackdrop
import io.github.neoruaa.glasmio.icons.GlasmioIconProvider
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.scaffold.GlasmioAdaptiveNavigationDefaults
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderAction
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderGroup
import io.github.neoruaa.glasmio.scaffold.GlasmioHeaderSpec
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationOperation
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationPhase
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationScaffold
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationScrollState
import io.github.neoruaa.glasmio.scaffold.GlasmioPageTitle
import io.github.neoruaa.glasmio.scaffold.glasmioNavigationBarBottomMargin
import io.github.neoruaa.glasmio.scaffold.glasmioNavigationBarStyle
import io.github.neoruaa.glasmio.scaffold.glasmioNavigationScrollHint
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioDecoratedNavDisplay
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioNavHeaderMotion
import io.github.neoruaa.glasmio.scaffold.navigation.iosPredictivePopTransitionSpec
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioNavigationScrollState
import io.github.neoruaa.glasmio.ui.CompactBottomControlSize
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBarStyle
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.GlasmioTextSelectionHost
import io.github.neoruaa.glasmio.ui.GlasmioToastHost
import io.github.neoruaa.glasmio.ui.GlasmioToastHostState
import io.github.neoruaa.glasmio.ui.rememberGlasmioToastHostState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

internal val LocalValoToastHostState = staticCompositionLocalOf<GlasmioToastHostState?> { null }

/** 底栏悬浮在系统导航栏之上额外留出的间距 */
private val BottomBarMargin = 12.dp

/** 小组件点击比赛行携带的深链；由平台入口写入，App 消费后清空 */
class DeepLinkState {
    var pendingMatchId by mutableStateOf<String?>(null)
}

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("No AppContainer provided") }

val LocalVersionName = staticCompositionLocalOf { "" }

/** 设置变更后刷新桌面小组件的平台回调 */
val LocalWidgetRefresher = staticCompositionLocalOf<(suspend () -> Unit)?> { null }

/** 应用根组件：Glasmio 主题 + Navigation3 导航 */
@Composable
fun App(
    container: AppContainer,
    versionName: String,
    deepLink: DeepLinkState = remember { DeepLinkState() },
    onWidgetDataChanged: (suspend () -> Unit)? = null,
) {
    val themeMode by container.settingsStore.themeMode.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
    val liquidGlassEnabled by container.settingsStore.liquidGlassEnabled.collectAsStateWithLifecycle(true)
    val reduceTransparency by container.settingsStore.reduceTransparency.collectAsStateWithLifecycle(false)
    ValoTheme(
        themeMode = themeMode,
        liquidGlassEnabled = liquidGlassEnabled,
        reduceTransparency = reduceTransparency,
    ) {
        CompositionLocalProvider(
            LocalAppContainer provides container,
            LocalVersionName provides versionName,
            LocalWidgetRefresher provides onWidgetDataChanged,
        ) {
            GlasmioIconProvider(resolver = ValoSymbolResolver) {
                AppRoot(deepLink)
            }
        }
    }
}

@Composable
private fun AppRoot(deepLink: DeepLinkState) {
    val layoutDirection = LocalLayoutDirection.current
    val navigationDensity = LocalDensity.current.density
    // 每个页签各持一条返回栈；切页签只换显示的栈，栈内页面状态（含滚动位置）原样保留
    val tabStacks = rememberSaveable(
        saver = listSaver<Map<Route, SnapshotStateList<EntryKey>>, String>(
            save = { stacks ->
                TopLevelRoutes.map { tab ->
                    stacks.getValue(tab).joinToString("\n") { entryJson.encodeToString(it) }
                }
            },
            restore = { saved ->
                TopLevelRoutes.mapIndexed { index, tab ->
                    val keys = saved.getOrNull(index)
                        ?.split('\n')
                        ?.filter { it.isNotBlank() }
                        ?.map { entryJson.decodeFromString<EntryKey>(it) }
                    tab to (keys?.takeIf { it.firstOrNull()?.route == tab } ?: listOf(entryKey(tab)))
                        .toMutableStateList()
                }.toMap()
            },
        ),
    ) { TopLevelRoutes.associateWith { mutableStateListOf(entryKey(it)) } }
    // 页签数量变化后，旧实例状态里恢复的索引可能越界，归一到有效范围
    var selectedIndex by rememberSaveable(
        stateSaver = Saver<Int, Int>(save = { it }, restore = { it.coerceIn(0, TopLevelRoutes.lastIndex) }),
    ) { mutableIntStateOf(0) }
    val selectedRoot = TopLevelRoutes[selectedIndex]
    val activeStack = tabStacks.getValue(selectedRoot)
    val currentKeyState = rememberUpdatedState(activeStack.last())
    val currentKey = currentKeyState.value
    val retainedTabKeys = remember(tabStacks) { tabStacks.values.map { it.first() }.toSet() }

    val headerEntries = remember { mutableMapOf<EntryKey, ValoHeaderEntry>() }
    fun headerEntry(key: EntryKey): ValoHeaderEntry = headerEntries.getOrPut(key) {
        // 页签根页用可折叠大标题；推入的详情页标题常驻紧凑样式
        ValoHeaderEntry(alwaysCompact = key.level > 0)
    }

    val scope = rememberCoroutineScope()
    val navigationScrollState = rememberGlasmioNavigationScrollState(
        scrollState = headerEntry(currentKey).pageScroll,
    )
    // Glasmio 默认仅在顶/底边缘回弹时展开底栏，容易与下拉刷新冲突；
    // 补充向上滚动监听：列表向回滚动超过阈值或刚到达顶部即展开底栏，无需触发下拉刷新
    val expandThresholdPx = with(LocalDensity.current) { 24.dp.toPx() }
    val expandOnScrollUp = remember(navigationScrollState, expandThresholdPx) {
        object : NestedScrollConnection {
            private var upwardScrollPx = 0f

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (consumed.y > 0f) {
                    upwardScrollPx += consumed.y
                    val atTop = headerEntry(currentKeyState.value).pageScroll?.canScrollBackward == false
                    if (navigationScrollState.isCompact && (upwardScrollPx >= expandThresholdPx || atTop)) {
                        navigationScrollState.expand()
                        upwardScrollPx = 0f
                    }
                } else if (consumed.y < 0f) {
                    upwardScrollPx = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                upwardScrollPx = 0f
                return Velocity.Zero
            }
        }
    }
    // 切换页面/页签时展开悬浮底栏，避免切入短内容页后底栏卡在折叠态
    LaunchedEffect(currentKey) {
        navigationScrollState.expand()
    }

    fun selectTab(index: Int) {
        if (index == selectedIndex) {
            val stack = tabStacks.getValue(TopLevelRoutes[index])
            if (stack.size > 1) {
                stack.subList(1, stack.size).clear()
            } else {
                navigationScrollState.expand()
                when (val scroll = headerEntry(stack.first()).pageScroll) {
                    is LazyListState -> scope.launch { scroll.animateScrollToItem(0) }
                    is ScrollState -> scope.launch { scroll.animateScrollTo(0) }
                }
            }
        } else {
            selectedIndex = index
        }
    }

    fun push(route: Route, tab: Route) {
        val stack = tabStacks.getValue(tab)
        if (stack.last().route != route) {
            stack.add(entryKey(route, tab = tab, level = stack.size))
        }
    }

    // 导航回调可能被各页签的 NavEntry 长期持有（首次组合时捕获），
    // 因此不能捕获 selectedRoot 值，必须在调用时读取当前选中的页签
    val navigate: (Route) -> Unit = remember(tabStacks) {
        { route -> push(route, TopLevelRoutes[selectedIndex]) }
    }
    val navigateBack: () -> Unit = remember(tabStacks) {
        {
            val stack = tabStacks.getValue(TopLevelRoutes[selectedIndex])
            if (stack.size > 1) {
                stack.removeAt(stack.lastIndex)
            } else if (selectedIndex != 0) {
                selectedIndex = 0
            }
        }
    }

    // 小组件深链：回到「今天」页签并打开比赛详情
    LaunchedEffect(deepLink.pendingMatchId) {
        val matchId = deepLink.pendingMatchId ?: return@LaunchedEffect
        deepLink.pendingMatchId = null
        if (selectedIndex != 0) {
            selectedIndex = 0
        }
        push(Route.Match(matchId), Route.Home)
    }

    val navigationBackdrop = rememberLayerBackdrop()
    val headerMotion = remember {
        GlasmioNavHeaderMotion(activeStack.last()) { from, to, pop ->
            if (usesTabTransition(from as EntryKey, to as EntryKey)) {
                GlasmioNavigationOperation.Tab
            } else if (pop) {
                GlasmioNavigationOperation.Pop
            } else {
                GlasmioNavigationOperation.Push
            }
        }
    }
    SideEffect {
        val frame = headerMotion.frame.value
        headerEntries.keys.retainAll(
            tabStacks.values.flatten().toSet() + setOf(frame.fromEntryKey, frame.toEntryKey),
        )
    }

    val bottomBackdrop = rememberSharedGlassBackdrop(navigationBackdrop, navigationBackdrop)
    // 弹层/菜单采样跨窗口缓存纹理而非逐帧重放宿主窗口；底栏与弹层共用同一份共享玻璃背景
    val modalBackdrop = rememberDetachedSharedGlassBackdrop(bottomBackdrop) { true }
    // 短横屏窗口改用 Glasmio 44dp Horizontal 底栏；竖屏保留 iOS 26 悬浮胶囊收窄布局
    val bottomBarStyle = glasmioNavigationBarStyle()
    val horizontalBottomBar = bottomBarStyle == GlasmioNavigationBarStyle.Horizontal
    val bottomBarInsets = if (horizontalBottomBar) {
        WindowInsets.navigationBars.union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom))
            .only(WindowInsetsSides.Bottom)
    } else {
        WindowInsets.navigationBars
    }
    val bottomBarMargin = if (horizontalBottomBar) {
        glasmioNavigationBarBottomMargin(bottomBarInsets)
    } else {
        BottomBarMargin
    }
    val bottomBarSurfaceHeight = bottomBarStyle.surfaceHeight
    val bottomPaddingState = rememberUpdatedState(
        bottomBarInsets.asPaddingValues().calculateBottomPadding() +
            bottomBarSurfaceHeight + bottomBarMargin,
    )
    // 二级页隐藏底部导航栏；隐藏动画结束后移出组合，避免拦截底部触摸
    val bottomBarVisibility by animateFloatAsState(
        targetValue = if (currentKey.level == 0) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "bottomBarVisibility",
    )
    val tabItems = remember {
        listOf(
            GlasmioTabItem<Route>(Route.Home, "今天", SfSymbol.Clock),
            GlasmioTabItem<Route>(Route.Schedule, "赛程", SfSymbol.SquareStack),
            GlasmioTabItem<Route>(Route.Settings, "设置", SfSymbol.Gearshape),
        )
    }

    val toastHostState = rememberGlasmioToastHostState()
    CompositionLocalProvider(LocalValoToastHostState provides toastHostState) {
        GlasmioTextSelectionHost(backdrop = navigationBackdrop) {
            Box(Modifier.fillMaxSize()) {
                GlasmioNavigationScaffold(
                    contentBackdrop = navigationBackdrop,
                    motion = headerMotion,
                    header = { entryKey ->
                        val key = entryKey as EntryKey
                        GlasmioHeaderSpec(
                            title = key.route.pageTitle(),
                            leading = if (key.level == 0) {
                                emptyList()
                            } else {
                                listOf(
                                    GlasmioHeaderGroup(
                                        key = "navigation",
                                        actions = listOf(
                                            GlasmioHeaderAction(
                                                key = "navigation.back",
                                                visualKey = "chevron.backward",
                                                contentDescription = "返回",
                                                onClick = {
                                                    if (tabStacks.getValue(TopLevelRoutes[selectedIndex]).last() == key) {
                                                        navigateBack()
                                                    }
                                                },
                                            ) {
                                                SfIcon(
                                                    SfSymbol.ChevronBack,
                                                    null,
                                                    modifier = Modifier.offset(x = (-2).dp),
                                                    mirrored = true,
                                                )
                                            },
                                        ),
                                    ),
                                )
                            },
                            trailing = listOf(GlasmioHeaderGroup("primary", headerEntry(key).actions.orEmpty())),
                            scrollState = headerEntry(key).scroll,
                        )
                    },
                ) { headerPadding ->
                    CompositionLocalProvider(LocalValoBodyPadding provides headerPadding) {
                        Box(Modifier.fillMaxSize()) {
                            val entryProvider: (EntryKey) -> NavEntry<EntryKey> = remember(
                                currentKeyState,
                                headerMotion,
                                navigationBackdrop,
                                modalBackdrop,
                                navigationScrollState,
                                expandOnScrollUp,
                                bottomPaddingState,
                                navigate,
                            ) {
                                { key ->
                                    NavEntry(key = key, contentKey = key) {
                                        ValoEntryContent(
                                            key = key,
                                            currentKeyState = currentKeyState,
                                            headerMotion = headerMotion,
                                            navigationBackdrop = navigationBackdrop,
                                            modalBackdrop = modalBackdrop,
                                            navigationScrollState = navigationScrollState,
                                            expandOnScrollUp = expandOnScrollUp,
                                            headerEntry = ::headerEntry,
                                            bottomPadding = bottomPaddingState.value,
                                            onNavigate = navigate,
                                        )
                                    }
                                }
                            }
                            // 各页签独立装饰，停在后台的页面仍保有可保存状态
                            val tabEntries = TopLevelRoutes.associateWith { tab ->
                                key(tab) {
                                    rememberDecoratedNavEntries(
                                        backStack = tabStacks.getValue(tab),
                                        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
                                        entryProvider = entryProvider,
                                    )
                                }
                            }
                            val selectedEntries = tabEntries.getValue(selectedRoot)
                            // 对齐 Glasmio 官方示例：非首页签始终以「今天」栈顶兜底，避免连续切 tab 时底层栈频繁变化
                            val activeEntries = if (selectedRoot == Route.Home) {
                                selectedEntries
                            } else {
                                listOf(tabEntries.getValue(Route.Home).last()) + selectedEntries
                            }
                            GlasmioDecoratedNavDisplay(
                                motion = headerMotion,
                                entries = activeEntries,
                                modifier = Modifier.fillMaxSize(),
                                retainedTabKeys = retainedTabKeys,
                                transitionEffects = LightPushTransitionEffects,
                                onBack = navigateBack,
                                transitionSpec = {
                                    if (sceneUsesTabTransition()) {
                                        rootTabTransition()
                                    } else {
                                        detailPushTransition(layoutDirection)
                                    }
                                },
                                popTransitionSpec = {
                                    if (sceneUsesTabTransition()) {
                                        rootTabTransition()
                                    } else {
                                        detailPopTransition(layoutDirection)
                                    }
                                },
                                predictivePopTransitionSpec = { swipeEdge ->
                                    if (sceneUsesTabTransition()) {
                                        rootTabTransition()
                                    } else {
                                        iosPredictivePopTransitionSpec<EntryKey>(layoutDirection, navigationDensity)
                                            .invoke(this, swipeEdge)
                                    }
                                },
                            )
                        }
                    }
                }
                if (bottomBarVisibility > 0.005f) {
                    GlasmioBackdropProvider(bottomBackdrop) {
                        val compactStartMarginPx = with(LocalDensity.current) { 16.dp.toPx() }
                        GlasmioNavigationBar(
                            items = tabItems,
                            selectedKey = selectedRoot,
                            onSelected = { selectTab(TopLevelRoutes.indexOf(it)) },
                            onReselect = { selectTab(TopLevelRoutes.indexOf(it)) },
                            onExpand = navigationScrollState::expand,
                            compactProgress = navigationScrollState.compactProgress,
                            compactSize = CompactBottomControlSize,
                            backdrop = bottomBackdrop,
                            style = bottomBarStyle,
                            modifier = (if (horizontalBottomBar) {
                                Modifier.align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = GlasmioAdaptiveNavigationDefaults.HorizontalLayoutSideMargin)
                                    .padding(bottom = bottomBarMargin)
                                    .windowInsetsPadding(bottomBarInsets)
                                    .glasmioNavigationScrollHint(navigationScrollState.scrollHintProgress)
                            } else {
                                // 对齐 iOS 26 悬浮页签栏：展开时占屏宽 75.6%（每页签 92pt 折算占比）并水平居中；
                                // 收起时随 compactProgress 同步左移至距屏边 16.dp，与右侧底栏按钮对称对齐
                                Modifier.align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(bottom = bottomBarMargin)
                                    .windowInsetsPadding(bottomBarInsets)
                                    .layout { measurable, constraints ->
                                        val parentWidth = constraints.maxWidth
                                        val barWidth = (parentWidth * 0.756f).roundToInt().coerceAtLeast(0)
                                        val placeable = measurable.measure(
                                            constraints.copy(minWidth = barWidth, maxWidth = barWidth),
                                        )
                                        val expandedX = (parentWidth - barWidth) / 2f
                                        val collapsedX = compactStartMarginPx.coerceAtMost(expandedX)
                                        layout(parentWidth, placeable.height) {
                                            val compact = navigationScrollState.compactProgress.value.coerceIn(0f, 1f)
                                            val x = (expandedX + (collapsedX - expandedX) * compact).roundToInt()
                                            placeable.placeRelative(x, 0)
                                        }
                                    }
                                    .glasmioNavigationScrollHint(navigationScrollState.scrollHintProgress)
                            }).graphicsLayer {
                                alpha = bottomBarVisibility
                                translationY = size.height * (1f - bottomBarVisibility)
                            },
                        )
                        val activeBottomAction = headerEntry(currentKey).bottomAction
                        var lastBottomAction by remember { mutableStateOf<ValoBottomAction?>(null) }
                        if (activeBottomAction != null) lastBottomAction = activeBottomAction
                        val actionProgress by animateFloatAsState(
                            targetValue = if (activeBottomAction != null) 1f else 0f,
                            // 与 GlasmioNavigationScrollState 一致的 iOS 0.3s 弹簧，收起与出现节奏同步
                            animationSpec = spring(dampingRatio = 0.8f, stiffness = 438.6f),
                            label = "bottomActionVisibility",
                        )
                        val liftDistancePx = with(LocalDensity.current) { (bottomBarSurfaceHeight + 10.dp).toPx() }
                        val bottomActionSideMargin = if (horizontalBottomBar) {
                            GlasmioAdaptiveNavigationDefaults.HorizontalLayoutSideMargin
                        } else {
                            16.dp
                        }
                        if (actionProgress > 0.01f) {
                            lastBottomAction?.let { action ->
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = bottomActionSideMargin, bottom = bottomBarMargin)
                                        .windowInsetsPadding(bottomBarInsets)
                                        .height(bottomBarSurfaceHeight)
                                        .graphicsLayer {
                                            // 底栏收起时停靠在右侧与左侧收起圆钮同高对齐；底栏展开时平滑上移避让；
                                            // 关闭 clip 避免入场缩放裁切胶囊圆弧与液态玻璃阴影
                                            val compact = navigationScrollState.compactProgress.value.coerceIn(0f, 1f)
                                            translationY = -liftDistancePx * (1f - compact) + size.height * (1f - bottomBarVisibility)
                                            alpha = actionProgress.coerceIn(0f, 1f) * bottomBarVisibility
                                            val s = 0.88f + 0.12f * actionProgress
                                            scaleX = s
                                            scaleY = s
                                            clip = false
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    GlasmioButton(
                                        onClick = action.onClick,
                                        backdrop = bottomBackdrop,
                                        emphasis = GlassEmphasis.Prominent,
                                        size = GlasmioButtonSize.Large,
                                        modifier = Modifier.height(CompactBottomControlSize),
                                    ) {
                                        SfIcon(action.iconName, null, size = 18.dp)
                                        Spacer(Modifier.width(6.dp))
                                        Text(action.label)
                                    }
                                }
                            }
                        }
                    }
                }
                GlasmioToastHost(state = toastHostState)
            }
        }
    }
}

@Composable
private fun ValoEntryContent(
    key: EntryKey,
    currentKeyState: State<EntryKey>,
    headerMotion: GlasmioNavHeaderMotion,
    navigationBackdrop: LayerBackdrop,
    modalBackdrop: Backdrop,
    navigationScrollState: GlasmioNavigationScrollState,
    expandOnScrollUp: NestedScrollConnection,
    headerEntry: (EntryKey) -> ValoHeaderEntry,
    bottomPadding: Dp,
    onNavigate: (Route) -> Unit,
) {
    val route = key.route
    val systemBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pageBottomPadding = if (key.level == 0) bottomPadding else systemBottomInset
    // 重型二级详情页推入时等待短位移动画落位（Idle）再挂载内容，避免动画中途触发布局尖峰掉帧；
    // 根页、赛事列表与轻量设置子页直接挂载（赛事列表 ViewModel 已常驻缓存，推入首帧即可出内容）
    val deferMount = key.level > 0 &&
        route != Route.Tournaments &&
        route != Route.ScheduleFilter &&
        route != Route.About
    var contentMounted by rememberSaveable(key.uid) { mutableStateOf(!deferMount) }
    LaunchedEffect(key.uid) {
        if (!contentMounted) {
            withFrameNanos { }
            withTimeoutOrNull(220L) {
                snapshotFlow {
                    val f = headerMotion.frame.value
                    f.phase == GlasmioNavigationPhase.Idle || f.toEntryKey != key
                }.first { it }
            }
            contentMounted = true
        }
    }
    val contentAlpha by animateFloatAsState(
        targetValue = if (contentMounted) 1f else 0f,
        animationSpec = tween(100),
        label = "detailContentAlpha",
    )
    // 仅当前活跃页面转发滚动事件，避免直接读取 currentKey 导致所有后台保活页签在切页首帧重组
    val gatedScrollConnection = remember(key, currentKeyState, navigationScrollState, expandOnScrollUp) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (currentKeyState.value != key) return Offset.Zero
                return navigationScrollState.nestedScrollConnection.onPreScroll(available, source)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (currentKeyState.value != key) return Offset.Zero
                navigationScrollState.nestedScrollConnection.onPostScroll(consumed, available, source)
                expandOnScrollUp.onPostScroll(consumed, available, source)
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (currentKeyState.value != key) return Velocity.Zero
                return navigationScrollState.nestedScrollConnection.onPreFling(available)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (currentKeyState.value != key) return Velocity.Zero
                navigationScrollState.nestedScrollConnection.onPostFling(consumed, available)
                expandOnScrollUp.onPostFling(consumed, available)
                return Velocity.Zero
            }
        }
    }
    CompositionLocalProvider(LocalValoHeaderEntry provides headerEntry(key)) {
        GlasmioBackdropHost(
            sampledColor = LocalGlassColors.current.groupedBackground,
            modifier = Modifier.fillMaxSize(),
        ) { _ ->
            // 弹层/菜单复用共享底栏的跨窗口采样纹理：模糊基于真实页面内容，且由 Glasmio 缓存而非逐帧重放
            CompositionLocalProvider(LocalBlurBackdrop provides modalBackdrop) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(gatedScrollConnection),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = if (!deferMount) 1f else contentAlpha },
                    ) {
                        if (contentMounted) when (route) {
                            Route.Home -> HomeScreen(
                                onOpenMatch = { onNavigate(Route.Match(it)) },
                                bottomPadding = pageBottomPadding,
                            )
                            Route.Schedule -> ScheduleScreen(
                                onOpenMatch = { onNavigate(Route.Match(it)) },
                                onOpenScheduleFilter = { onNavigate(Route.ScheduleFilter) },
                                onOpenTournaments = { onNavigate(Route.Tournaments) },
                                bottomPadding = pageBottomPadding,
                            )
                            Route.Tournaments -> TournamentListScreen(
                                onOpenTournament = { id, name -> onNavigate(Route.Tournament(id, name)) },
                                bottomPadding = pageBottomPadding,
                            )
                            Route.Settings -> SettingsScreen(
                                onOpenScheduleFilter = { onNavigate(Route.ScheduleFilter) },
                                onOpenAbout = { onNavigate(Route.About) },
                                bottomPadding = pageBottomPadding,
                            )
                            is Route.Tournament -> TournamentScreen(
                                tournamentId = route.tournamentId,
                                tournamentName = route.name,
                                onOpenMatch = { onNavigate(Route.Match(it)) },
                                bottomPadding = pageBottomPadding,
                            )
                            Route.ScheduleFilter -> ScheduleFilterScreen(bottomPadding = pageBottomPadding)
                            Route.About -> AboutScreen(bottomPadding = pageBottomPadding)
                            is Route.TeamInfo -> TeamDetailScreen(
                                route = route,
                                bottomPadding = pageBottomPadding,
                                onOpenSchedule = {
                                    onNavigate(
                                        Route.TeamSchedule(
                                            teamId = route.teamId,
                                            name = route.name,
                                            short = route.short,
                                            icon = route.icon,
                                        ),
                                    )
                                },
                                onOpenRewards = { onNavigate(Route.TeamRewards(route.teamId, route.name)) },
                                onOpenPlayer = { id, name, icon -> onNavigate(Route.Player(id, name, icon)) },
                                onOpenMatch = { onNavigate(Route.Match(it)) },
                            )
                            is Route.TeamSchedule -> TeamScheduleScreen(
                                route = route,
                                bottomPadding = pageBottomPadding,
                                onOpenMatch = { onNavigate(Route.Match(it)) },
                                onOpenTournament = { id, name -> onNavigate(Route.Tournament(id, name)) },
                            )
                            is Route.TeamRewards -> TeamRewardsScreen(route = route, bottomPadding = pageBottomPadding)
                            is Route.Player -> PlayerDetailScreen(
                                playerId = route.playerId,
                                fallbackName = route.name,
                                fallbackIcon = route.icon,
                                bottomPadding = pageBottomPadding,
                                onOpenTeam = { teamId, name, short, icon ->
                                    onNavigate(Route.TeamInfo(teamId, name, short, icon))
                                },
                                onOpenMatch = { onNavigate(Route.Match(it)) },
                            )
                            is Route.Match -> MatchDetailScreen(
                                matchId = route.matchId,
                                bottomPadding = pageBottomPadding,
                                onOpenTeamInfo = { participant: Participant? ->
                                    val id = participant?.id
                                    if (!id.isNullOrBlank()) {
                                        onNavigate(
                                            Route.TeamInfo(
                                                teamId = id,
                                                name = participant.nameMain.orEmpty()
                                                    .ifBlank { participant.displayName },
                                                short = participant.nameShort.orEmpty(),
                                                icon = participant.icon.orEmpty(),
                                            ),
                                        )
                                    }
                                },
                                onOpenPlayer = { id, name, icon -> onNavigate(Route.Player(id, name, icon)) },
                                onOpenTournament = { id, name -> onNavigate(Route.Tournament(id, name)) },
                            )
                        }
                    }
                    if (key.level > 0 && headerEntry(key).actions.isNullOrEmpty()) {
                        ValoCenteredDetailTitle(key.route.pageTitle())
                    } else {
                        GlasmioPageTitle(key)
                    }
                }
            }
        }
    }
}

/**
 * 仅有左侧返回按钮、无右侧操作的详情页顶栏标题：
 * GlasmioPageTitle 在标题较长且左右按钮不对称时会退回 padding(start=leading, end=0) 导致视觉右偏；
 * 这里对称留白（左右各 72dp）保证短/长标题始终相对屏幕严格居中，超长时省略截断。
 */
@Composable
private fun ValoCenteredDetailTitle(title: String, modifier: Modifier = Modifier) {
    val topBarBottom = LocalValoBodyPadding.current.calculateTopPadding()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val barHeight = (topBarBottom - statusTop).coerceAtLeast(44.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = statusTop)
            .height(barHeight)
            .padding(horizontal = 72.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            style = IosTypography.headline,
            fontWeight = FontWeight.SemiBold,
            color = GlasmioTheme.colors.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

private fun AnimatedContentTransitionScope<Scene<EntryKey>>.sceneUsesTabTransition(): Boolean {
    val from = initialState.entries.last().contentKey as EntryKey
    val to = targetState.entries.last().contentKey as EntryKey
    return usesTabTransition(from, to)
}

private val LightPushTransitionEffects = NavDisplayTransitionEffects(
    enableCornerClip = false,
    dimAmount = 0f,
    blockInputDuringTransition = true,
)

private fun AnimatedContentTransitionScope<Scene<EntryKey>>.rootTabTransition(): ContentTransform =
    fadeIn(tween(120)) togetherWith fadeOut(tween(90))

/** 轻量推页：右侧 16% 短位移 + 淡入，旧页不动仅轻淡出（去掉 30% 视差与全屏圆角裁切） */
private fun AnimatedContentTransitionScope<Scene<EntryKey>>.detailPushTransition(
    layoutDirection: LayoutDirection,
): ContentTransform {
    val sign = if (layoutDirection == LayoutDirection.Ltr) 1 else -1
    return (
        slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { (it * 0.16f).roundToInt() * sign } +
            fadeIn(tween(180))
        ) togetherWith fadeOut(tween(140))
}

/** 轻量返回：当前页向右 16% 短位移 + 淡出，底层页原地淡入 */
private fun AnimatedContentTransitionScope<Scene<EntryKey>>.detailPopTransition(
    layoutDirection: LayoutDirection,
): ContentTransform {
    val sign = if (layoutDirection == LayoutDirection.Ltr) 1 else -1
    return fadeIn(tween(160)) togetherWith (
        slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { (it * 0.16f).roundToInt() * sign } +
            fadeOut(tween(150))
        )
}
