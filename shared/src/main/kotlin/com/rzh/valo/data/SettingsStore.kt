package com.rzh.valo.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath

/** 深色模式选择 */
enum class ThemeMode(val id: Int, val label: String) {
    SYSTEM(0, "跟随系统"),
    LIGHT(1, "浅色"),
    DARK(2, "深色");

    companion object {
        fun from(id: Int): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

/** 初始默认选中的赛区（全球 + 中国） */
val DEFAULT_SCHEDULE_ZONES: Set<String> = setOf(TournamentZones.GLOBAL, TournamentZones.CHINA)

/** 赛程过滤设置：系列为屏蔽集（目录外放行），赛区/级别为白名单（空集表示不限制） */
data class ScheduleFilterSettings(
    val hiddenSeries: Set<String> = emptySet(),
    val zones: Set<String> = emptySet(),
    val levels: Set<String> = emptySet(),
) {
    val isActive: Boolean get() = hiddenSeries.isNotEmpty() || zones.isNotEmpty() || levels.isNotEmpty()

    /** 是否偏离默认设置（默认 = 全球+中国赛区、仅 VCT 系列可见、级别不限制），用于入口高亮与空态提示 */
    val isCustomized: Boolean
        get() = zones != DEFAULT_SCHEDULE_ZONES || levels.isNotEmpty() || hiddenSeries != DEFAULT_HIDDEN_SERIES
}

/**
 * 赛程过滤（维度交集）：每个启用维度都需命中，维度内多选取并集；
 * 无法归类（无系列归属 / 无赛区 / 无级别）的比赛一律放行。
 */
fun List<MatchItem>.filterBySchedule(
    meta: Map<String, TournamentFilterMeta>,
    settings: ScheduleFilterSettings,
): List<MatchItem> {
    if (!settings.isActive) return this
    return filter { match ->
        val info = match.tournament?.id?.let(meta::get)
        val seriesOk = info?.seriesId == null || info.seriesId !in settings.hiddenSeries
        val zoneOk = settings.zones.isEmpty() || info?.zone == null || info.zone in settings.zones
        val levelOk = settings.levels.isEmpty() || match.level == null || match.level in settings.levels
        seriesOk && zoneOk && levelOk
    }
}

/** 赛事页持久化的筛选状态（「保存筛选」开关开启时写入/恢复） */
data class TournamentSavedFilters(
    val zone: String = TournamentZones.ALL,
    val level: String? = null,
    val year: Int? = null,
    val status: Int = 0,
)

/**
 * 读取屏蔽集：存储的目录批次早于当前批次时，补入之后新收录的系列。
 * 用户手动改过一次屏蔽集后批次号随之更新，此后完全按存储值为准。
 * [stored] 为 null 表示从未改过过滤，直接用默认屏蔽集。
 */
internal fun effectiveHiddenSeries(stored: Set<String>?, revision: Int): Set<String> {
    val base = stored ?: DEFAULT_HIDDEN_SERIES
    val added = SERIES_ADDED_BY_REVISION.entries
        .filter { it.key > revision }
        .flatMap { it.value }
    return if (added.isEmpty()) base else base + added
}

/** 应用设置（DataStore 持久化，文件与应用内目录沿用以兼容旧版升级） */
class SettingsStore(private val dataStore: DataStore<Preferences>) {

    private val themeKey = intPreferencesKey("theme_mode")
    private val liquidGlassKey = booleanPreferencesKey("liquid_glass_enabled")
    private val reduceTransparencyKey = booleanPreferencesKey("reduce_transparency")
    private val headerBlurKey = booleanPreferencesKey("header_progressive_blur")
    private val hiddenSeriesKey = stringSetPreferencesKey("schedule_hidden_series")
    private val hiddenSeriesRevisionKey = intPreferencesKey("schedule_hidden_series_revision")
    private val scheduleZonesKey = stringSetPreferencesKey("schedule_zones")
    private val scheduleLevelsKey = stringSetPreferencesKey("schedule_levels")
    private val tournamentSaveFiltersKey = booleanPreferencesKey("tournament_save_filters")
    private val tournamentZoneKey = stringPreferencesKey("tournament_zone")
    private val tournamentLevelKey = stringPreferencesKey("tournament_level")
    private val tournamentYearKey = intPreferencesKey("tournament_year")
    private val tournamentStatusKey = intPreferencesKey("tournament_status")

    /** 容错数据流：读取异常时回退空配置，避免偏好文件损坏导致启动崩溃 */
    private val safeData: Flow<Preferences> = dataStore.data.catch { e ->
        if (e is CancellationException) throw e
        emit(emptyPreferences())
    }

    val themeMode: Flow<ThemeMode> = safeData.map {
        ThemeMode.from(it[themeKey] ?: ThemeMode.SYSTEM.id)
    }

    /** 液体玻璃折射/高光效果（关闭后退化为普通毛玻璃） */
    val liquidGlassEnabled: Flow<Boolean> = safeData.map { it[liquidGlassKey] ?: true }

    /** 降低透明度：纯色替代毛玻璃 */
    val reduceTransparency: Flow<Boolean> = safeData.map { it[reduceTransparencyKey] ?: false }

    /** 顶栏渐进模糊：滚动时顶栏下方内容模糊渐显 */
    val headerBlurEnabled: Flow<Boolean> = safeData.map { it[headerBlurKey] ?: true }

    /** 赛程过滤设置；读取异常时回退默认值而不是让界面一直等待 */
    val scheduleFilterSettings: Flow<ScheduleFilterSettings> = safeData.map {
        ScheduleFilterSettings(
            hiddenSeries = effectiveHiddenSeries(
                it[hiddenSeriesKey],
                it[hiddenSeriesRevisionKey] ?: 0,
            ),
            zones = it[scheduleZonesKey] ?: DEFAULT_SCHEDULE_ZONES,
            levels = it[scheduleLevelsKey].orEmpty(),
        )
    }

    /** 赛事页「保存筛选」开关（默认关闭，关闭时不读写筛选值） */
    val tournamentFiltersSaved: Flow<Boolean> = safeData.map {
        it[tournamentSaveFiltersKey] ?: false
    }

    /** 赛事页筛选值的持久化快照 */
    val tournamentFilters: Flow<TournamentSavedFilters> = safeData.map {
        TournamentSavedFilters(
            zone = it[tournamentZoneKey] ?: TournamentZones.ALL,
            level = it[tournamentLevelKey]?.takeIf { level -> level.isNotBlank() },
            year = it[tournamentYearKey]?.takeIf { year -> year != 0 },
            status = it[tournamentStatusKey] ?: 0,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[themeKey] = mode.id }
    }

    suspend fun setLiquidGlassEnabled(enabled: Boolean) {
        dataStore.edit { it[liquidGlassKey] = enabled }
    }

    suspend fun setReduceTransparency(enabled: Boolean) {
        dataStore.edit { it[reduceTransparencyKey] = enabled }
    }

    suspend fun setHeaderBlurEnabled(enabled: Boolean) {
        dataStore.edit { it[headerBlurKey] = enabled }
    }

    suspend fun setTournamentFiltersSaved(enabled: Boolean) {
        dataStore.edit { it[tournamentSaveFiltersKey] = enabled }
    }

    suspend fun setTournamentFilters(filters: TournamentSavedFilters) {
        dataStore.edit {
            it[tournamentZoneKey] = filters.zone
            it[tournamentLevelKey] = filters.level.orEmpty()
            it[tournamentYearKey] = filters.year ?: 0
            it[tournamentStatusKey] = filters.status
        }
    }

    /** 记录/取消屏蔽一个系列赛（[hidden] 为 true 表示屏蔽）；首次编辑以默认屏蔽集为基底 */
    suspend fun setSeriesHidden(id: String, hidden: Boolean) {
        if (id.isBlank()) return
        dataStore.edit {
            val revision = it[hiddenSeriesRevisionKey] ?: 0
            val series = effectiveHiddenSeries(it[hiddenSeriesKey], revision).toMutableSet()
            if (hidden) series += id else series -= id
            it[hiddenSeriesKey] = series
            it[hiddenSeriesRevisionKey] = CURRENT_SERIES_REVISION
        }
    }

    /** 原子增删赛区筛选值（空集表示不限制）；首次编辑以默认赛区为基底 */
    suspend fun updateScheduleZones(transform: (Set<String>) -> Set<String>) {
        dataStore.edit { it[scheduleZonesKey] = transform(it[scheduleZonesKey] ?: DEFAULT_SCHEDULE_ZONES) }
    }

    /** 原子增删赛事等级筛选值（空集表示不限制） */
    suspend fun updateScheduleLevels(transform: (Set<String>) -> Set<String>) {
        dataStore.edit { it[scheduleLevelsKey] = transform(it[scheduleLevelsKey].orEmpty()) }
    }

    companion object {
        /** [filesDir] 为各平台提供的应用私有目录，文件布局与旧版 Android 一致 */
        fun create(filesDir: String): SettingsStore {
            val dataStore = PreferenceDataStoreFactory.createWithPath(
                produceFile = { "$filesDir/datastore/settings.preferences_pb".toPath() },
            )
            return SettingsStore(dataStore)
        }
    }
}
