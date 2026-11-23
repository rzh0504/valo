package com.rzh.valo.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rzh.valo.data.SERIES_CATALOG
import com.rzh.valo.data.TOURNAMENT_LEVELS
import com.rzh.valo.data.TOURNAMENT_ZONE_OPTIONS
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.LocalWidgetRefresher
import com.rzh.valo.ui.components.TeamLogo
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val FILTER_TABS = listOf("赛区", "级别", "系列赛")

/**
 * 赛程过滤独立设置页：tab 切换系列赛（勾选=显示）、赛区与赛事级别（多选白名单）。
 * 维度之间取交集，空选择表示不限制，无法归类的比赛始终显示。
 */
@Composable
fun ScheduleFilterScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val widgetRefresher = LocalWidgetRefresher.current
    val viewModel: ScheduleFilterViewModel = viewModel(key = "schedule_filter") {
        ScheduleFilterViewModel(container, widgetRefresher)
    }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    // 不同维度的列表长度差异大，切 tab 时回到顶部
    LaunchedEffect(selectedTab) { listState.scrollToItem(0) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SmallTopAppBar(
                title = "赛程过滤",
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
        ) {
            TabRowWithContour(
                tabs = FILTER_TABS,
                selectedTabIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
            ) {
                when (selectedTab) {
                    0 -> item(key = "zones") {
                        Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                            TOURNAMENT_ZONE_OPTIONS.forEach { (zone, label) ->
                                CheckboxPreference(
                                    title = label,
                                    checked = zone in settings.zones,
                                    onCheckedChange = { viewModel.setZoneSelected(zone, it) },
                                    checkboxLocation = CheckboxLocation.End,
                                )
                            }
                        }
                        Text(
                            "可多选，不勾选表示全部赛区；无法归类的比赛始终显示",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }

                    1 -> item(key = "levels") {
                        Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                            TOURNAMENT_LEVELS.forEach { level ->
                                CheckboxPreference(
                                    title = "${level}级",
                                    checked = level in settings.levels,
                                    onCheckedChange = { viewModel.setLevelSelected(level, it) },
                                    checkboxLocation = CheckboxLocation.End,
                                )
                            }
                        }
                        Text(
                            "可多选，不勾选表示不限级别；无法归类的比赛始终显示",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }

                    else -> item(key = "series") {
                        Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                            SERIES_CATALOG.forEach { series ->
                                CheckboxPreference(
                                    title = series.label,
                                    startAction = { TeamLogo(series.icon, size = 36) },
                                    checked = series.id !in settings.hiddenSeries,
                                    onCheckedChange = { viewModel.setSeriesShown(series.id, it) },
                                    checkboxLocation = CheckboxLocation.End,
                                )
                            }
                        }
                        Text(
                            "热门系列默认显示，取消勾选可屏蔽整个系列（如改变者赛）；未收录系列的比赛始终显示",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
