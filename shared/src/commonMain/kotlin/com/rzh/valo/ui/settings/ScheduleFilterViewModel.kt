package com.rzh.valo.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rzh.valo.data.AppContainer
import com.rzh.valo.data.DEFAULT_HIDDEN_SERIES
import com.rzh.valo.data.ScheduleFilterSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ScheduleFilterViewModel(
    private val container: AppContainer,
    /** 过滤变更后由平台回调刷新桌面小组件（Android 实现，其他平台为空） */
    private val onWidgetDataChanged: (suspend () -> Unit)? = null,
) : ViewModel() {

    /** 赛程过滤设置（系列屏蔽集 + 赛区/级别白名单） */
    val settings: StateFlow<ScheduleFilterSettings> =
        container.settingsStore.scheduleFilterSettings.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            ScheduleFilterSettings(hiddenSeries = DEFAULT_HIDDEN_SERIES),
        )

    /** [shown] 为 true 表示显示该系列，否则记录屏蔽 */
    fun setSeriesShown(id: String, shown: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setSeriesHidden(id, !shown)
            refreshWidget()
        }
    }

    fun setZoneSelected(zone: String, selected: Boolean) {
        viewModelScope.launch {
            container.settingsStore.updateScheduleZones { if (selected) it + zone else it - zone }
            refreshWidget()
        }
    }

    fun setLevelSelected(level: String, selected: Boolean) {
        viewModelScope.launch {
            container.settingsStore.updateScheduleLevels { if (selected) it + level else it - level }
            refreshWidget()
        }
    }

    private suspend fun refreshWidget() {
        onWidgetDataChanged?.invoke()
    }
}
