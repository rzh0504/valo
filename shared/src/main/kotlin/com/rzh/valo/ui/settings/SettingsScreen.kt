package com.rzh.valo.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rzh.valo.data.SERIES_CATALOG
import com.rzh.valo.data.ScheduleFilterSettings
import com.rzh.valo.data.TOURNAMENT_LEVELS
import com.rzh.valo.data.TOURNAMENT_ZONE_OPTIONS
import com.rzh.valo.data.ThemeMode
import com.rzh.valo.data.clearImageCache
import com.rzh.valo.data.imageCacheSizeBytes
import java.util.Locale
import kotlinx.coroutines.launch
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.LocalValoToastHostState
import com.rzh.valo.ui.LocalVersionName
import com.rzh.valo.ui.LocalWidgetRefresher
import com.rzh.valo.ui.ValoLargeTitle
import com.rzh.valo.ui.ValoTabPage
import com.rzh.valo.ui.components.ValoGroupedCard
import io.github.neoruaa.glasmio.core.IosCardGroupSpacing
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalContentPadding
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalEdgeToEdge
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioFlingBehavior
import io.github.neoruaa.glasmio.ui.GlasmioCardTitle
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioPopUpButton
import io.github.neoruaa.glasmio.ui.GlasmioSwitch

/** 设置页入口的摘要：已勾选（显示）的系列数 + 生效中的赛区/级别 */
private fun filterSummary(settings: ScheduleFilterSettings): String {
    val selectedSeries = SERIES_CATALOG.count { it.id !in settings.hiddenSeries }
    val zones = TOURNAMENT_ZONE_OPTIONS
        .filter { it.zone in settings.zones }
        .joinToString("/") { it.label }
    val levels = TOURNAMENT_LEVELS.filter { it in settings.levels }.joinToString("/")
    return buildString {
        append("已选择 $selectedSeries 个系列")
        if (zones.isNotEmpty()) append(" · $zones")
        if (levels.isNotEmpty()) append(" · ${levels}级")
    }
}

/** 检查更新条目的摘要文案 */
private fun updateSummary(state: UpdateCheck): String? = when (state) {
    UpdateCheck.Idle -> null
    UpdateCheck.Checking -> "正在检查…"
    UpdateCheck.UpToDate -> "已是最新版本"
    is UpdateCheck.Available -> "发现新版本 v${state.version}，点击前往下载"
    UpdateCheck.Failed -> "检查失败，点击重试"
}

private fun formatCacheSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
fun SettingsScreen(
    onOpenScheduleFilter: () -> Unit,
    onOpenAbout: () -> Unit,
    bottomPadding: Dp,
) {
    val container = LocalAppContainer.current
    val versionName = LocalVersionName.current
    val widgetRefresher = LocalWidgetRefresher.current
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel: SettingsViewModel = viewModel(key = "settings") {
        SettingsViewModel(container, widgetRefresher, currentVersion = versionName)
    }
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val liquidGlassEnabled by viewModel.liquidGlassEnabled.collectAsStateWithLifecycle()
    val reduceTransparency by viewModel.reduceTransparency.collectAsStateWithLifecycle()
    val filterSettings by viewModel.filterSettings.collectAsStateWithLifecycle()
    val updateCheck by viewModel.updateCheck.collectAsStateWithLifecycle()
    var cacheBytes by remember { mutableStateOf<Long?>(null) }
    var clearingCache by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cacheBytes = imageCacheSizeBytes(context)
    }

    val toastHost = LocalValoToastHostState.current
    LaunchedEffect(viewModel, toastHost) {
        viewModel.updateResultEvents.collect { result ->
            when (result) {
                UpdateCheck.UpToDate -> toastHost?.show(title = "已是最新版本")
                UpdateCheck.Failed -> toastHost?.show(title = "检查失败", body = "请检查网络后重试")
                is UpdateCheck.Available -> toastHost?.show(
                    title = "发现新版本 v${result.version}",
                    body = "点击「检查更新」条目前往下载",
                )
                UpdateCheck.Idle, UpdateCheck.Checking -> Unit
            }
        }
    }

    ValoTabPage(title = "设置", bottomPadding = bottomPadding) { layout ->
        LazyColumn(
            state = layout.listState,
            flingBehavior = rememberGlasmioFlingBehavior(),
            modifier = Modifier
                .fillMaxSize()
                .glasmioHorizontalEdgeToEdge()
                .consumeWindowInsets(layout.padding),
            contentPadding = glasmioHorizontalContentPadding(layout.padding),
            verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing),
        ) {
            item(key = "title") { ValoLargeTitle(layout.title, layout.collapseProgress) }

            item(key = "appearance") {
                Column {
                    GlasmioCardTitle("外观")
                    ValoGroupedCard {
                        GlasmioListRow(
                            title = "主题模式",
                            showTopSeparator = false,
                            // 设置页专用的行内弹出菜单选择
                            trailing = {
                                GlasmioPopUpButton(
                                    selected = themeMode,
                                    items = ThemeMode.entries,
                                    onSelected = { viewModel.setThemeMode(it) },
                                    label = { it.label },
                                )
                            },
                        )
                        GlasmioListRow(
                            title = "液体玻璃",
                            subtitle = "玻璃折射与高光效果",
                            showTopSeparator = true,
                            showDisclosure = false,
                            onClick = { viewModel.setLiquidGlassEnabled(!liquidGlassEnabled) },
                            trailing = {
                                GlasmioSwitch(
                                    checked = liquidGlassEnabled,
                                    onCheckedChange = { viewModel.setLiquidGlassEnabled(it) },
                                )
                            },
                        )
                        GlasmioListRow(
                            title = "降低透明度",
                            subtitle = "纯色替代毛玻璃",
                            showTopSeparator = true,
                            showDisclosure = false,
                            onClick = { viewModel.setReduceTransparency(!reduceTransparency) },
                            trailing = {
                                GlasmioSwitch(
                                    checked = reduceTransparency,
                                    onCheckedChange = { viewModel.setReduceTransparency(it) },
                                )
                            },
                        )
                    }
                }
            }

            item(key = "filter") {
                Column {
                    GlasmioCardTitle("赛程过滤")
                    ValoGroupedCard {
                        GlasmioListRow(
                            title = "管理过滤项",
                            subtitle = filterSummary(filterSettings),
                            showTopSeparator = false,
                            onClick = onOpenScheduleFilter,
                        )
                    }
                }
            }

            item(key = "app") {
                Column {
                    GlasmioCardTitle("应用")
                    ValoGroupedCard {
                        GlasmioListRow(
                            title = "关于",
                            detail = versionName.ifBlank { "2.1.0" },
                            showTopSeparator = false,
                            onClick = onOpenAbout,
                        )
                        GlasmioListRow(
                            title = "清理图片缓存",
                            detail = when {
                                clearingCache -> "清理中…"
                                cacheBytes != null -> formatCacheSize(cacheBytes!!)
                                else -> ""
                            },
                            enabled = !clearingCache,
                            showTopSeparator = true,
                            showDisclosure = false,
                            onClick = {
                                scope.launch {
                                    clearingCache = true
                                    clearImageCache(context)
                                    cacheBytes = imageCacheSizeBytes(context)
                                    clearingCache = false
                                }
                            },
                        )
                        GlasmioListRow(
                            title = "检查更新",
                            subtitle = updateSummary(updateCheck),
                            enabled = updateCheck != UpdateCheck.Checking,
                            showTopSeparator = true,
                            showDisclosure = false,
                            onClick = {
                                when (val u = updateCheck) {
                                    is UpdateCheck.Available -> runCatching { uriHandler.openUri(u.url) }
                                    else -> viewModel.checkUpdate()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
