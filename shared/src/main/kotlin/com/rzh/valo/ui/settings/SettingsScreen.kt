package com.rzh.valo.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.LocalVersionName
import com.rzh.valo.ui.LocalWidgetRefresher
import com.rzh.valo.ui.ValoLargeTitle
import com.rzh.valo.ui.ValoTabPage
import com.rzh.valo.ui.components.ValoGroupedCard
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalContentPadding
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalEdgeToEdge
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioPopUpButton
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle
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
    val viewModel: SettingsViewModel = viewModel(key = "settings") {
        SettingsViewModel(container, widgetRefresher, currentVersion = versionName)
    }
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val liquidGlassEnabled by viewModel.liquidGlassEnabled.collectAsStateWithLifecycle()
    val reduceTransparency by viewModel.reduceTransparency.collectAsStateWithLifecycle()
    val headerBlurEnabled by viewModel.headerBlurEnabled.collectAsStateWithLifecycle()
    val filterSettings by viewModel.filterSettings.collectAsStateWithLifecycle()
    val updateCheck by viewModel.updateCheck.collectAsStateWithLifecycle()

    ValoTabPage(title = "设置", bottomPadding = bottomPadding) { layout ->
        LazyColumn(
            state = layout.listState,
            modifier = Modifier
                .fillMaxSize()
                .glasmioHorizontalEdgeToEdge()
                .consumeWindowInsets(layout.padding),
            contentPadding = glasmioHorizontalContentPadding(layout.padding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") { ValoLargeTitle(layout.title, layout.collapseProgress) }

            item(key = "appearance") {
                Column {
                    GlasmioSectionTitle("外观")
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
                        SettingsDivider()
                        SwitchRow(
                            title = "液体玻璃",
                            subtitle = "玻璃折射与高光效果",
                            checked = liquidGlassEnabled,
                            onCheckedChange = { viewModel.setLiquidGlassEnabled(it) },
                        )
                        SettingsDivider()
                        SwitchRow(
                            title = "降低透明度",
                            subtitle = "纯色替代毛玻璃",
                            checked = reduceTransparency,
                            onCheckedChange = { viewModel.setReduceTransparency(it) },
                        )
                        SettingsDivider()
                        SwitchRow(
                            title = "顶栏渐进模糊",
                            subtitle = "滚动时顶栏下方内容模糊渐显",
                            checked = headerBlurEnabled,
                            onCheckedChange = { viewModel.setHeaderBlurEnabled(it) },
                        )
                    }
                }
            }

            item(key = "filter") {
                Column {
                    GlasmioSectionTitle("赛程过滤")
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
                    GlasmioSectionTitle("应用")
                    ValoGroupedCard {
                        GlasmioListRow(
                            title = "关于",
                            detail = versionName.ifBlank { "1.0.14" },
                            showTopSeparator = false,
                            onClick = onOpenAbout,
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

/** 开关行：标题 + 说明 + 右侧 GlasmioSwitch */
@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = GlasmioTheme.textStyles.body)
            Text(
                subtitle,
                style = GlasmioTheme.textStyles.footnote,
                color = GlasmioTheme.colors.secondaryContent,
            )
        }
        Spacer(Modifier.width(12.dp))
        GlasmioSwitch(checked, onCheckedChange)
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .background(GlasmioTheme.colors.separator)
            .height(1.dp),
    )
}
