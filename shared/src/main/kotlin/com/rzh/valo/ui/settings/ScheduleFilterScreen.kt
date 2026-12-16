package com.rzh.valo.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rzh.valo.data.SERIES_CATALOG
import com.rzh.valo.data.TOURNAMENT_LEVELS
import com.rzh.valo.data.TOURNAMENT_ZONE_OPTIONS
import com.rzh.valo.ui.LocalAppContainer
import com.rzh.valo.ui.LocalWidgetRefresher
import com.rzh.valo.ui.ValoDetailPage
import com.rzh.valo.ui.components.TeamLogo
import com.rzh.valo.ui.components.ValoGroupedCard
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioFlingBehavior
import io.github.neoruaa.glasmio.ui.GlasmioGroupedTableFooter
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl

/**
 * 赛程过滤独立设置页：分段切换系列赛（勾选=显示）、赛区与赛事级别（多选白名单）。
 * 维度之间取交集，空选择表示不限制，无法归类的比赛始终显示。
 */
@Composable
fun ScheduleFilterScreen(bottomPadding: Dp) {
    val container = LocalAppContainer.current
    val widgetRefresher = LocalWidgetRefresher.current
    val viewModel: ScheduleFilterViewModel = viewModel(key = "schedule_filter") {
        ScheduleFilterViewModel(container, widgetRefresher)
    }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val scrollState = rememberScrollState()

    // 不同维度的列表长度差异大，切 tab 时回到顶部
    LaunchedEffect(selectedTab) { scrollState.scrollTo(0) }

    ValoDetailPage(bottomPadding = bottomPadding, scrollState = scrollState) { padding, _ ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState, flingBehavior = rememberGlasmioFlingBehavior())
                .padding(padding),
        ) {
            GlasmioSegmentedControl(
                items = listOf(0 to "赛区", 1 to "级别", 2 to "系列赛"),
                selected = selectedTab,
                onSelected = { selectedTab = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            )

            when (selectedTab) {
                0 -> Column {
                    GlasmioSectionTitle("赛区")
                    ValoGroupedCard {
                        TOURNAMENT_ZONE_OPTIONS.forEachIndexed { index, option ->
                            val selected = option.zone in settings.zones
                            GlasmioListRow(
                                title = option.label,
                                leading = { TeamLogo(option.icon, size = 28) },
                                showTopSeparator = index > 0,
                                onClick = { viewModel.setZoneSelected(option.zone, !selected) },
                                trailing = { ChoiceMark(selected) },
                            )
                        }
                    }
                    GlasmioGroupedTableFooter(
                        "勾选要显示的赛区，可多选；都不勾选表示全部赛区，无法归类的比赛始终显示",
                    )
                }

                1 -> Column {
                    GlasmioSectionTitle("级别")
                    ValoGroupedCard {
                        TOURNAMENT_LEVELS.forEachIndexed { index, level ->
                            val selected = level in settings.levels
                            GlasmioListRow(
                                title = "${level}级",
                                showTopSeparator = index > 0,
                                onClick = { viewModel.setLevelSelected(level, !selected) },
                                trailing = { ChoiceMark(selected) },
                            )
                        }
                    }
                    GlasmioGroupedTableFooter(
                        "勾选要显示的级别，可多选；都不勾选表示不限级别，无级别的比赛始终显示",
                    )
                }

                else -> Column {
                    GlasmioSectionTitle("系列赛")
                    ValoGroupedCard {
                        SERIES_CATALOG.forEachIndexed { index, series ->
                            val selected = series.id !in settings.hiddenSeries
                            GlasmioListRow(
                                title = series.label,
                                leading = { TeamLogo(series.icon, size = 28) },
                                showTopSeparator = index > 0,
                                onClick = { viewModel.setSeriesShown(series.id, !selected) },
                                trailing = { ChoiceMark(selected) },
                            )
                        }
                    }
                    GlasmioGroupedTableFooter(
                        "热门系列默认显示，取消勾选可屏蔽整个系列（如改变者赛）；未收录系列的比赛始终显示",
                    )
                }
            }
        }
    }
}

/** 多选勾选标记：圆形对勾 / 空圆 */
@Composable
private fun ChoiceMark(selected: Boolean) {
    SfIcon(
        if (selected) "checkmark.circle.fill" else "circle",
        null,
        size = 22.dp,
        tint = if (selected) GlasmioTheme.colors.accent else GlasmioTheme.colors.tertiaryContent,
    )
}
