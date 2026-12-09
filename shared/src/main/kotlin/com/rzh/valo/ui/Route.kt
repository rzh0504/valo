package com.rzh.valo.ui

import kotlinx.serialization.Serializable

/** 应用路由（Glasmio Navigation3 的页面键，[EntryKey] 负责实例唯一性） */
@Serializable
sealed interface Route : java.io.Serializable {

    /** 底部页签根页：今天 */
    @Serializable
    data object Home : Route

    /** 底部页签根页：赛程 */
    @Serializable
    data object Schedule : Route

    /** 底部页签根页：赛事 */
    @Serializable
    data object Tournaments : Route

    /** 底部页签根页：设置 */
    @Serializable
    data object Settings : Route

    @Serializable
    data class Match(val matchId: String) : Route

    @Serializable
    data class TeamInfo(
        val teamId: String,
        val name: String = "",
        val short: String = "",
        val icon: String = "",
    ) : Route

    @Serializable
    data class TeamSchedule(
        val teamId: String,
        val name: String = "",
        val short: String = "",
        val icon: String = "",
    ) : Route

    /** 选手详情；[playerId] 即 person_id */
    @Serializable
    data class Player(
        val playerId: String,
        val name: String = "",
        val icon: String = "",
    ) : Route

    /** 战队详情 → 全部赛事名次 */
    @Serializable
    data class TeamRewards(
        val teamId: String,
        val name: String = "",
    ) : Route

    @Serializable
    data class Tournament(val tournamentId: String, val name: String = "") : Route

    /** 设置 → 赛程过滤独立页 */
    @Serializable
    data object ScheduleFilter : Route

    /** 设置 → 关于页 */
    @Serializable
    data object About : Route
}

/** 底部页签顺序 */
val TopLevelRoutes: List<Route> = listOf(Route.Home, Route.Schedule, Route.Tournaments, Route.Settings)

/** 顶栏标题 */
fun Route.pageTitle(): String = when (this) {
    Route.Home -> "今天"
    Route.Schedule -> "赛程"
    Route.Tournaments -> "赛事"
    Route.Settings -> "设置"
    is Route.Match -> "比赛详情"
    is Route.TeamInfo -> name.ifBlank { "战队" }
    is Route.TeamSchedule -> "${name.ifBlank { "战队" }}赛程"
    is Route.Player -> name.ifBlank { "选手" }
    is Route.TeamRewards -> "赛事名次"
    is Route.Tournament -> name.ifBlank { "赛事详情" }
    Route.ScheduleFilter -> "赛程过滤"
    Route.About -> "关于"
}
