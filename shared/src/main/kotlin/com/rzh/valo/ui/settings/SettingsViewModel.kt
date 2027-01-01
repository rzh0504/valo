package com.rzh.valo.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rzh.valo.data.AppContainer
import com.rzh.valo.data.DEFAULT_HIDDEN_SERIES
import com.rzh.valo.data.DEFAULT_SCHEDULE_ZONES
import com.rzh.valo.data.ScheduleFilterSettings
import com.rzh.valo.data.ThemeMode
import com.rzh.valo.data.UpdateChecker
import com.rzh.valo.data.isNewerVersion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 检查更新的结果状态 */
sealed interface UpdateCheck {
    data object Idle : UpdateCheck
    data object Checking : UpdateCheck
    data object UpToDate : UpdateCheck
    /** 发现新版本：version 不含 v 前缀，url 为 Release 页面 */
    data class Available(val version: String, val url: String) : UpdateCheck
    data object Failed : UpdateCheck
}

class SettingsViewModel(
    private val container: AppContainer,
    /** 设置变更后由平台回调刷新桌面小组件（Android 实现，其他平台为空） */
    private val onWidgetDataChanged: (suspend () -> Unit)? = null,
    /** 当前版本号（LocalVersionName），用于比较 Release 标签 */
    private val currentVersion: String = "",
) : ViewModel() {

    private val updateChecker = UpdateChecker()

    val themeMode: StateFlow<ThemeMode> =
        container.settingsStore.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val liquidGlassEnabled: StateFlow<Boolean> =
        container.settingsStore.liquidGlassEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val reduceTransparency: StateFlow<Boolean> =
        container.settingsStore.reduceTransparency.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** 赛程过滤设置（仅用于设置页摘要展示） */
    val filterSettings: StateFlow<ScheduleFilterSettings> =
        container.settingsStore.scheduleFilterSettings.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            ScheduleFilterSettings(
                hiddenSeries = DEFAULT_HIDDEN_SERIES,
                zones = DEFAULT_SCHEDULE_ZONES,
            ),
        )

    private val _updateCheck = MutableStateFlow<UpdateCheck>(UpdateCheck.Idle)
    val updateCheck: StateFlow<UpdateCheck> = _updateCheck.asStateFlow()

    private val _updateResultEvents = Channel<UpdateCheck>(Channel.BUFFERED)
    val updateResultEvents: Flow<UpdateCheck> = _updateResultEvents.receiveAsFlow()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            container.settingsStore.setThemeMode(mode)
            onWidgetDataChanged?.invoke()
        }
    }

    fun setLiquidGlassEnabled(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setLiquidGlassEnabled(enabled) }
    }

    fun setReduceTransparency(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setReduceTransparency(enabled) }
    }

    /** 手动触发检查；已是最新/失败后可再次触发 */
    fun checkUpdate() {
        if (_updateCheck.value == UpdateCheck.Checking) return
        viewModelScope.launch {
            _updateCheck.value = UpdateCheck.Checking
            val result = try {
                val release = updateChecker.latestRelease()
                if (isNewerVersion(currentVersion, release.version)) {
                    UpdateCheck.Available(release.version, release.url)
                } else {
                    UpdateCheck.UpToDate
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                UpdateCheck.Failed
            }
            _updateCheck.value = result
            _updateResultEvents.trySend(result)
        }
    }

    override fun onCleared() {
        _updateResultEvents.close()
        updateChecker.close()
    }
}
