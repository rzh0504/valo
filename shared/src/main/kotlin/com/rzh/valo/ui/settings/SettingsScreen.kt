package com.rzh.valo.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalContentPadding
import io.github.neoruaa.glasmio.scaffold.glasmioHorizontalEdgeToEdge
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle
import io.github.neoruaa.glasmio.ui.GlasmioSheetTopToolbar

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
    val filterSettings by viewModel.filterSettings.collectAsStateWithLifecycle()
    val updateCheck by viewModel.updateCheck.collectAsStateWithLifecycle()
    var showThemeSheet by remember { mutableStateOf(false) }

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
                    GlasmioGroupedList {
                        GlasmioListRow(
                            title = "主题模式",
                            detail = themeMode.label,
                            showTopSeparator = false,
                            onClick = { showThemeSheet = true },
                        )
                    }
                }
            }

            item(key = "filter") {
                Column {
                    GlasmioSectionTitle("赛程过滤")
                    GlasmioGroupedList {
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
                    GlasmioGroupedList {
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

        if (showThemeSheet) {
            ThemeSheet(
                themeMode = themeMode,
                onSelect = { mode ->
                    viewModel.setThemeMode(mode)
                    showThemeSheet = false
                },
                onDismiss = { showThemeSheet = false },
            )
        }
    }
}

/** 主题模式选择弹层：单选 + 勾选标记 */
@Composable
private fun ThemeSheet(
    themeMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        title = "主题模式",
        topBar = { GlasmioSheetTopToolbar("主题模式") },
    ) {
        GlasmioGroupedList {
            ThemeMode.entries.forEachIndexed { index, mode ->
                GlasmioListRow(
                    title = mode.label,
                    showTopSeparator = index > 0,
                    onClick = { onSelect(mode) },
                    trailing = {
                        if (mode == themeMode) {
                            SfIcon(
                                "checkmark",
                                null,
                                size = 17.dp,
                                tint = GlasmioTheme.colors.accent,
                            )
                        }
                    },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
