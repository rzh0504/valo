package com.rzh.valo.data

import kotlinx.datetime.TimeZone
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 站点赛程时间以中国标准时间为准，展示统一使用 Asia/Shanghai，不跟随设备时区 */
val CN_ZONE: TimeZone = TimeZone.of("Asia/Shanghai")

/** 比赛状态（实测语义）：1 未开始 · 2 进行中 · 3 已结束 */
object MatchStatus {
    const val SCHEDULED = 1
    const val LIVE = 2
    const val FINISHED = 3
}

@Serializable
data class MatchListRequest(
    @SerialName("game_id") val gameId: String,
    val page: Int,
    @SerialName("page_size") val pageSize: Int,
    val platform: String,
    @SerialName("match_status") val matchStatus: List<Int>,
    @SerialName("sort_by_start_time") val sortByStartTime: Int,
    @SerialName("start_time") val startTime: Long? = null,
    @SerialName("end_time") val endTime: Long? = null,
    /** 可选，按赛事过滤（实测 2026-09-27：无时间窗时也可用，count 为该赛事全部场数） */
    @SerialName("tournament_id") val tournamentId: String? = null,
)

@Serializable
data class ApiEnvelope<T>(val code: Int = 0, val data: T? = null)

@Serializable
data class MatchListData(val count: Int = 0, val list: List<MatchItem> = emptyList())

@Serializable
data class BattleDetailData(val match: MatchItem? = null)

/** 战队队史类接口的 POST 请求体（get_team_record / get_valorant_stats） */
@Serializable
data class TeamStatsRequest(
    @SerialName("team_id") val teamId: String,
    @SerialName("game_id") val gameId: String,
)

/** team/reward 的分页包裹 */
@Serializable
data class TeamRewardData(val count: Int = 0, val list: List<TeamReward> = emptyList())

/** H2H / 近期战绩的胜负汇总（score_count 结构） */
@Serializable
data class TeamRecentSummary(
    @SerialName("match_total_count") val total: Int = 0,
    @SerialName("match_win_count") val win: Int = 0,
    @SerialName("match_win_rate") val winRate: Double = 0.0,
    @SerialName("match_lose_count") val lose: Int = 0,
)

/** 前瞻 · 历史交手记录（fight_big_match，两队 H2H 胜负统计与交手列表） */
@Serializable
data class FightHistoryData(
    @SerialName("main_score_count") val mainScoreCount: TeamRecentSummary? = null,
    @SerialName("guest_score_count") val guestScoreCount: TeamRecentSummary? = null,
    @SerialName("match_list") val matchList: List<MatchItem> = emptyList(),
)

/** 前瞻 · 单张地图上双方的历史战绩（valorant_map） */
@Serializable
data class MapRecord(
    @SerialName("map_id") val id: String = "",
    @SerialName("name_zh") val nameZh: String? = null,
    @SerialName("name_en") val nameEn: String? = null,
    val icon: String? = null,
    @SerialName("main_match_times") val mainMatches: Int = 0,
    @SerialName("main_win_times") val mainWins: Int = 0,
    @SerialName("guest_match_times") val guestMatches: Int = 0,
    @SerialName("guest_win_times") val guestWins: Int = 0,
) {
    val displayName: String get() = nameZh?.takeIf { it.isNotBlank() } ?: nameEn.orEmpty()
    val hasData: Boolean get() = mainMatches > 0 || guestMatches > 0
}

// ---------- 战队详情（team/base、team/roster、team/get_stats、team/reward 等） ----------

/** 战队基础信息（team/base）。participant_id 与 team_id 同一体系，可直接从比赛数据跳转 */
@Serializable
data class TeamBase(
    @SerialName("unique_id") val id: String = "",
    @SerialName("name_main") val nameMain: String? = null,
    @SerialName("name_sub") val nameSub: String? = null,
    @SerialName("name_short") val nameShort: String? = null,
    val icon: String? = null,
    @SerialName("zone_name") val zoneName: String? = null,
    @SerialName("zone_icon") val zoneIcon: String? = null,
    val describe: String? = null,
    val city: String? = null,
    @SerialName("establish_date_str") val establishDate: String? = null,
    val links: List<LinkInfo> = emptyList(),
    @SerialName("previous_team_info") val previousTeam: List<TeamRef> = emptyList(),
) {
    val displayName: String get() = nameMain.orEmpty()
}

/** 战队引用（前身战队、last_match 里的队伍等，team_id + 名称 + 队标） */
@Serializable
data class TeamRef(
    @SerialName("team_id") val id: String = "",
    @SerialName("team_name") val name: String? = null,
    @SerialName("team_name_short") val short: String? = null,
    @SerialName("team_icon") val icon: String? = null,
)

/** 名单成员（team/roster，选手或教练组通用的条目结构） */
@Serializable
data class RosterMember(
    @SerialName("join_date_str") val joinDate: String? = null,
    @SerialName("leave_date_str") val leaveDate: String? = null,
    @SerialName("nationality_icon") val nationalityIcon: String? = null,
    @SerialName("is_sub") val isSub: Boolean = false,
    @SerialName("is_inactive") val isInactive: Boolean = false,
    @SerialName("player_info") val person: RosterPerson? = null,
    @SerialName("career_info") val career: RosterCareer? = null,
)

@Serializable
data class RosterPerson(
    @SerialName("person_id") val id: String = "",
    @SerialName("person_name") val name: String? = null,
    @SerialName("person_icon") val icon: String? = null,
)

@Serializable
data class RosterCareer(
    @SerialName("career_id") val id: String = "",
    /** 1 选手 · 2 经理/教练组 */
    @SerialName("career_type") val type: Int = 0,
    val position: String? = null,
    val role: String? = null,
    @SerialName("career_id_name") val idName: String? = null,
) {
    /** 展示用职责：role（经理/主教练…）优先，其次位置（决斗/哨卫…） */
    val roleLabel: String get() = role?.takeIf { it.isNotBlank() } ?: position.orEmpty()
}

@Serializable
data class TeamRoster(
    @SerialName("active_rosters") val active: List<RosterMember> = emptyList(),
    @SerialName("former_rosters") val former: List<RosterMember> = emptyList(),
    @SerialName("organization_rosters") val organization: List<RosterMember> = emptyList(),
)

/** 选手基础资料（player/base，web 前端在用；唯一 id 同时用于其他选手接口） */
@Serializable
data class PlayerBase(
    @SerialName("unique_id") val id: String = "",
    @SerialName("real_name") val realName: String? = null,
    @SerialName("real_name_en") val realNameEn: String? = null,
    val icon: String? = null,
    val banner: String? = null,
    val tag: String? = null,
    val describe: String? = null,
    val introduction: String? = null,
    val nationality: String? = null,
    @SerialName("nationality_icon") val nationalityIcon: String? = null,
    val birth: String? = null,
    @SerialName("career_id_name") val idName: String? = null,
    val position: String? = null,
    val role: String? = null,
    @SerialName("is_sub") val isSub: Boolean = false,
    @SerialName("is_inactive") val isInactive: Boolean = false,
    @SerialName("is_retire") val isRetire: Boolean = false,
    @SerialName("career_status") val careerStatus: Int = 0,
    @SerialName("team_info") val team: TeamRef? = null,
) {
    val displayName: String get() = idName?.takeIf { it.isNotBlank() } ?: realName.orEmpty()
    /** 简介：优先完整介绍，缺失时退回简述 */
    val bio: String get() = introduction?.takeIf { it.isNotBlank() } ?: describe.orEmpty()
}

/** 选手曾效力战队（player/career_info） */
@Serializable
data class PlayerCareer(
    @SerialName("unique_id") val id: String = "",
    val position: String? = null,
    val role: String? = null,
    @SerialName("career_type") val careerType: Int = 0,
    @SerialName("is_retire") val isRetire: Boolean = false,
    @SerialName("career_status") val careerStatus: Int = 0,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("end_date") val endDate: String? = null,
    @SerialName("team_info") val team: TeamRef? = null,
) {
    val roleLabel: String get() = listOfNotNull(position, role).filter { it.isNotBlank() }.joinToString(" / ")
}

/** 选手赛事成绩（player/achievement）；生涯数据只取其中的赛事与级别 */
@Serializable
data class PlayerAchievementData(
    val count: Int = 0,
    val list: List<PlayerAchievement> = emptyList(),
)

@Serializable
data class PlayerAchievement(
    val date: String? = null,
    val ranking: String? = null,
    @SerialName("tournament_info") val tournament: PlayerAchievementTournament? = null,
    @SerialName("tournament_group_info") val group: GroupInfo? = null,
    @SerialName("last_match") val lastMatch: PlayerAchievementMatch? = null,
    @SerialName("match_count") val matchCount: Int = 0,
    @SerialName("match_win_count") val matchWinCount: Int = 0,
)

@Serializable
data class PlayerAchievementTournament(
    @SerialName("tournament_id") val id: String = "",
    val level: String? = null,
)

/** 成绩条目关联的最近一场比赛（仅取跳转所需 id） */
@Serializable
data class PlayerAchievementMatch(
    @SerialName("match_id") val matchId: String = "",
)

/** S 级赛事总战绩（player/get_top_tournament_stats） */
@Serializable
data class PlayerTopStats(
    @SerialName("match_count") val matchCount: Int = 0,
    @SerialName("match_win_count") val matchWinCount: Int = 0,
    @SerialName("round_count") val roundCount: Int = 0,
    @SerialName("round_win_count") val roundWinCount: Int = 0,
)

/** 指定赛事汇总的个人指标（player/get_stats） */
@Serializable
data class PlayerStats(
    val acs: Double? = null,
    val adr: Double? = null,
    val kd: Double? = null,
    val kda: Double? = null,
    val kast: Double? = null,
    val kills: Int = 0,
    val deaths: Int = 0,
    val assists: Int = 0,
    @SerialName("max_kills") val maxKills: Int = 0,
)

@Serializable
data class PlayerStatsRequest(
    val platform: String = "h5",
    @SerialName("player_id") val playerId: String,
    @SerialName("tournament_id") val tournamentIds: List<String>,
)

/** 生涯数据：总战绩 + 个人指标合并后的展示模型 */
@Serializable
data class PlayerCareerStats(
    val matchCount: Int = 0,
    val matchWinCount: Int = 0,
    val roundCount: Int = 0,
    val roundWinCount: Int = 0,
    val kills: Int = 0,
    val deaths: Int = 0,
    val assists: Int = 0,
    val maxKills: Int = 0,
    val acs: Double? = null,
    val adr: Double? = null,
    val kd: Double? = null,
    val kda: Double? = null,
    val kast: Double? = null,
)

/** 特工数据（player/get_valorant_hero_data，近三个月） */
@Serializable
data class PlayerHeroData(
    @SerialName("hero_list") val heroes: List<PlayerHeroStat> = emptyList(),
)

@Serializable
data class PlayerHeroStat(
    val hero: HeroInfo? = null,
    @SerialName("round_num") val rounds: Int = 0,
    val acs: Double? = null,
    val kills: Int = 0,
    val deaths: Int = 0,
    val assists: Int = 0,
    val adr: Double? = null,
)

/** player/career_info 请求体 */
@Serializable
data class PlayerCareerRequest(
    @SerialName("game_id") val gameId: String,
    val platform: String = "web",
    @SerialName("player_id") val playerId: String,
    val page: Int = 1,
    @SerialName("page_size") val pageSize: Int = 100,
)

/** 战队近期数据（team/get_stats，full=false 约 2026 年内） */
@Serializable
data class TeamStats(
    @SerialName("match_count") val matchCount: Int = 0,
    @SerialName("match_win_count") val matchWinCount: Int = 0,
    @SerialName("game_count") val gameCount: Int = 0,
    @SerialName("game_win_count") val gameWinCount: Int = 0,
    @SerialName("map_stats") val mapStats: List<TeamMapStats> = emptyList(),
)

/** 单张地图的战队数据（squad/round_results 未使用，忽略） */
@Serializable
data class TeamMapStats(
    @SerialName("map_id") val id: String = "",
    @SerialName("map_zh_name") val nameZh: String? = null,
    @SerialName("map_en_name") val nameEn: String? = null,
    @SerialName("map_icon") val icon: String? = null,
    @SerialName("game_count") val games: Int = 0,
    @SerialName("game_win_count") val wins: Int = 0,
) {
    val displayName: String get() = nameZh?.takeIf { it.isNotBlank() } ?: nameEn.orEmpty()
}

/** 全队史总战绩（tournament/get_team_record） */
@Serializable
data class TeamRecord(
    @SerialName("match_count") val matchCount: Int = 0,
    @SerialName("match_win_count") val matchWinCount: Int = 0,
    @SerialName("round_count") val roundCount: Int = 0,
    @SerialName("round_win_count") val roundWinCount: Int = 0,
)

/** 赛事名次与奖金（team/reward，一条 = 一次赛事征程） */
@Serializable
data class TeamReward(
    @SerialName("unique_id") val id: String = "",
    val rank: String? = null,
    @SerialName("reward_date") val rewardTime: Long = 0L,
    @SerialName("reward_date_str") val date: String? = null,
    @SerialName("tournament_group_info") val group: GroupInfo? = null,
    @SerialName("match_count") val matchCount: Int = 0,
    @SerialName("match_win_count") val matchWinCount: Int = 0,
    @SerialName("game_count") val gameCount: Int = 0,
    @SerialName("game_win_count") val gameWinCount: Int = 0,
    val bonus: String? = null,
)

/** 全地图列表（game/valorant_map），map_status：1 = 当前竞技图池内，2 = 已移出 */
@Serializable
data class GameMap(
    @SerialName("unique_id") val id: String = "",
    @SerialName("name_zh") val nameZh: String? = null,
    @SerialName("name_en") val nameEn: String? = null,
    val icon: String? = null,
    @SerialName("map_status") val status: Int = 0,
)

// ---------- 赛事列表（tournament/list） ----------

/** 赛事列表请求（服务端单页上限 500，仓库层按页补齐） */
@Serializable
data class TournamentListRequest(
    @SerialName("game_id") val gameId: String,
    val page: Int,
    @SerialName("page_size") val pageSize: Int,
    /** 可选，按系列赛过滤（页面全量拉取后客户端过滤，不传） */
    @SerialName("series_id") val seriesId: String? = null,
    @SerialName("start_time_sort") val startTimeSort: String? = null,
)

@Serializable
data class TournamentListData(val count: Int = 0, val list: List<TournamentItem> = emptyList())

/** 赛事卡片（tournament/list 元素）。展示名按网页 name_full 规则拼接，见 [displayName] */
@Serializable
data class TournamentItem(
    @SerialName("tournament_id") val id: String = "",
    val name: String? = null,
    val icon: String? = null,
    @SerialName("start_date") val startDate: Long = 0L,
    @SerialName("end_date") val endDate: Long = 0L,
    @SerialName("series_info") val series: TournamentSeriesInfo? = null,
    @SerialName("second_series_info") val secondSeries: TournamentSeriesInfo? = null,
    @SerialName("tournament_group_info") val group: GroupInfo? = null,
    /** 1 未开始 · 2 进行中 · 3 已结束（实测与比赛状态同语义） */
    @SerialName("tournament_status") val status: Int = 0,
    @SerialName("champion_info") val champion: TournamentChampion? = null,
    val level: String? = null,
    @SerialName("total_bonus") val totalBonus: String? = null,
    @SerialName("zone_name") val zoneName: String? = null,
    /** 补充文本（如主办城市「上海」/子站「挑战者1」，常带尾随空格） */
    @SerialName("supple_text") val suppleText: String? = null,
) {
    val isLive: Boolean get() = status == MatchStatus.LIVE
    val isFinished: Boolean get() = status == MatchStatus.FINISHED

    /**
     * 完整展示名，对齐号角网页 app.js 的 name_full：
     * "{主系列英文缩写} {年份}: {supple_text}{分组名}"（主系列 = series_info 优先、second_series_info 兜底；
     * supple 直接前置拼接，其数据常自带尾随空格）。整串为空时退回子系列/系列/年份名。
     */
    val displayName: String
        get() {
            val primarySeries = series ?: secondSeries
            val prefix = primarySeries?.nameEnSub?.takeIf { it.isNotBlank() }.orEmpty()
            val year = name?.takeIf { it.isNotBlank() }.orEmpty()
            val supple = suppleText.orEmpty()
            val group = group?.nameMain?.takeIf { it.isNotBlank() }.orEmpty()
            return "$prefix $year: $supple$group".trim().ifBlank {
                secondSeries?.name?.takeIf { it.isNotBlank() }
                    ?: series?.name?.takeIf { it.isNotBlank() }
                    ?: name.orEmpty()
            }
        }
}

/** 赛事过滤元数据：系列赛归属与赛区大区桶，供赛程多维过滤（两者均可能无法归类） */
@Serializable
data class TournamentFilterMeta(
    @SerialName("series_id") val seriesId: String? = null,
    val zone: String? = null,
)

/** 赛事所属系列（冠军巡回赛 / 挑战者联赛等；second_series 为子系列） */
@Serializable
data class TournamentSeriesInfo(
    @SerialName("series_id") val id: String = "",
    @SerialName("series_name") val name: String? = null,
    @SerialName("series_name_en_sub") val nameEnSub: String? = null,
    @SerialName("series_icon") val icon: String? = null,
)

/** 赛事冠军（champion_info，participant 同构但字段名不同） */
@Serializable
data class TournamentChampion(
    val id: String = "",
    val name: String? = null,
    @SerialName("name_short") val nameShort: String? = null,
    val icon: String? = null,
) {
    val displayName: String get() = nameShort?.takeIf { it.isNotBlank() } ?: name.orEmpty()
}

/** 赛事页赛区筛选的大区桶（对齐号角网页 tour 页的 5 个赛区选项） */
object TournamentZones {
    const val ALL = "all"
    const val GLOBAL = "global"
    const val CHINA = "china"
    const val PACIFIC = "pacific"
    const val EMEA = "emea"
    const val AMERICAS = "americas"
}

/** 赛区筛选选项（顺序即展示顺序；icon 为号角 CDN 徽标路径，取自战队库各赛区 Rank 面板，全球用 VCT 巡回赛标） */
data class ZoneOption(val zone: String, val label: String, val icon: String?)

val TOURNAMENT_ZONE_OPTIONS: List<ZoneOption> = listOf(
    ZoneOption(TournamentZones.GLOBAL, "全球", "/cms/20240912/1726130881087.png"),
    ZoneOption(TournamentZones.CHINA, "中国", "/cms/20250812/1754980059186.png"),
    ZoneOption(TournamentZones.PACIFIC, "太平洋", "/cms/20250812/1754980185964.png"),
    ZoneOption(TournamentZones.EMEA, "EMEA", "/cms/20250812/1754980254408.png"),
    ZoneOption(TournamentZones.AMERICAS, "美洲", "/cms/20250812/1754980221789.png"),
)

/** 赛事等级选项（与接口 level 字段一致，S 最高） */
val TOURNAMENT_LEVELS: List<String> = listOf("S", "A", "B", "C")

/**
 * zone_name → 大区桶。2026-10-11 实测校准：zone/list 官方树里「中国港台」属 Pacific、
 * 美洲桶只有 北美/南美/巴西/拉丁美洲，且树外的别名（EMEA赛区、CN赛区、拉美北/南等）
 * 需按关键词归类；新出现的未知赛区返回 null（仅「全部」可见）。
 */
fun tournamentZoneBucket(zoneName: String?): String? {
    if (zoneName == null) return null
    return when {
        "全球" in zoneName || "Global" in zoneName -> TournamentZones.GLOBAL
        "港台" in zoneName -> TournamentZones.PACIFIC
        "中国" in zoneName || zoneName.startsWith("CN") -> TournamentZones.CHINA
        "美洲" in zoneName || "拉美" in zoneName || "北美" in zoneName ||
            "南美" in zoneName || "巴西" in zoneName -> TournamentZones.AMERICAS
        "EMEA" in zoneName || "欧" in zoneName || "中东" in zoneName || "北非" in zoneName ||
            "非洲" in zoneName || "土耳其" in zoneName || "独联体" in zoneName ||
            "海湾" in zoneName || "德语" in zoneName || "西班牙" in zoneName ||
            "法国" in zoneName || "葡萄牙" in zoneName || "意大利" in zoneName -> TournamentZones.EMEA
        "太平洋" in zoneName || "日本" in zoneName || "韩国" in zoneName || "东南亚" in zoneName ||
            "印尼" in zoneName || "马来" in zoneName || "新加坡" in zoneName || "泰国" in zoneName ||
            "越南" in zoneName || "菲律宾" in zoneName || "南亚" in zoneName ||
            "大洋洲" in zoneName || "亚太" in zoneName -> TournamentZones.PACIFIC
        else -> null
    }
}

// ---------- 赛事（stage_with_group / integral_table） ----------

/** 赛事阶段（stage_id 供积分表、对阵图使用） */
@Serializable
data class TournamentStage(
    @SerialName("unique_id") val id: String = "",
    @SerialName("stage_name") val name: String? = null,
    @SerialName("start_date") val startDate: Long = 0L,
    @SerialName("end_date") val endDate: Long = 0L,
    @SerialName("group_list") val groupList: List<StageGroup> = emptyList(),
)

@Serializable
data class StageGroup(
    @SerialName("unique_id") val id: String = "",
    @SerialName("group_name") val name: String? = null,
)

/** 阶段积分榜的一个分组（Alpha/Omega 等） */
@Serializable
data class IntegralGroup(
    @SerialName("group_id") val groupId: String? = null,
    @SerialName("integral_list") val rows: List<IntegralRow> = emptyList(),
)

@Serializable
data class IntegralRow(
    @SerialName("participant_info") val team: Participant? = null,
    val win: Int = 0,
    val lose: Int = 0,
    val draw: Int = 0,
    @SerialName("round_win") val roundWin: Int = 0,
    @SerialName("round_lose") val roundLose: Int = 0,
) {
    val roundDiff: Int get() = roundWin - roundLose
}

/** 比赛（列表项与详情共用，unknown 字段一律忽略） */
@Serializable
data class MatchItem(
    @SerialName("unique_id") val id: String = "",
    @SerialName("tournament_info") val tournament: TournamentInfo? = null,
    @SerialName("tournament_group_info") val group: GroupInfo? = null,
    @SerialName("stage_info") val stage: StageInfo? = null,
    @SerialName("schedule_name") val scheduleName: String? = null,
    /** BO 局数：3 → BO3 */
    @SerialName("match_num_type") val boNum: Int = 0,
    @SerialName("match_start_time") val startTime: Long = 0L,
    @SerialName("match_status") val status: Int = 0,
    @SerialName("versus_info") val versus: VersusInfo? = null,
    val links: List<LinkInfo> = emptyList(),
    val level: String? = null,
) {
    val isLive: Boolean get() = status == MatchStatus.LIVE
    val isFinished: Boolean get() = status == MatchStatus.FINISHED
}

@Serializable
data class TournamentInfo(
    @SerialName("tournament_id") val id: String? = null,
    @SerialName("name_main") val nameMain: String? = null,
    @SerialName("name_sub") val nameSub: String? = null,
    @SerialName("supple_text") val suppleText: String? = null,
    val icon: String? = null,
)

@Serializable
data class GroupInfo(
    @SerialName("tournament_group_id") val id: String? = null,
    @SerialName("name_main") val nameMain: String? = null,
    @SerialName("name_sub") val nameSub: String? = null,
    val icon: String? = null,
)

@Serializable
data class StageInfo(
    @SerialName("stage_id") val id: String? = null,
    @SerialName("stage_name") val name: String? = null,
)

/** 对阵信息；未开赛时两侧 camp 可能为 null（队伍待定） */
@Serializable
data class VersusInfo(
    @SerialName("main_camp") val mainCamp: List<Participant>? = null,
    @SerialName("main_score") val mainScore: String? = null,
    @SerialName("guest_camp") val guestCamp: List<Participant>? = null,
    @SerialName("guest_score") val guestScore: String? = null,
    /** 1 主队胜 · 2 客队胜 · 3 未决出 */
    @SerialName("is_main_win") val isMainWin: Int = 0,
)

@Serializable
data class Participant(
    @SerialName("participant_id") val id: String? = null,
    @SerialName("name_main") val nameMain: String? = null,
    @SerialName("name_short") val nameShort: String? = null,
    val icon: String? = null,
    val tag: String? = null,
    @SerialName("tag_icon") val tagIcon: String? = null,
    val color: String? = null,
    val desc: String? = null,
) {
    val displayName: String get() = nameShort?.takeIf { it.isNotBlank() } ?: nameMain.orEmpty()
}

/** link_type：1 直播/转播 · 3 官网/社交等 */
@Serializable
data class LinkInfo(
    @SerialName("link_type") val type: Int = 0,
    val platform: Int = 0,
    val url: String? = null,
    val desc: String? = null,
)

// ---------- 比赛明细（地图 / 小局 / 选手，get_valorant_round） ----------

@Serializable
data class RoundData(
    /** 全场选手汇总 */
    val all: List<PlayerMatchStats> = emptyList(),
    /** 每张地图一个小局 */
    val list: List<MapRoundData> = emptyList(),
)

@Serializable
data class MapRoundData(
    val map: MapInfo? = null,
    @SerialName("main_score") val mainScore: ScoreHalf? = null,
    @SerialName("guest_score") val guestScore: ScoreHalf? = null,
    @SerialName("main_team") val mainTeam: RoundTeam? = null,
    @SerialName("guest_team") val guestTeam: RoundTeam? = null,
    @SerialName("round_detail") val rounds: List<RoundEntry> = emptyList(),
    @SerialName("is_overtime") val isOvertime: Boolean = false,
    @SerialName("is_end") val isEnd: Boolean = false,
    @SerialName("player_info") val players: List<PlayerMapStats> = emptyList(),
)

@Serializable
data class MapInfo(
    @SerialName("map_id") val id: String? = null,
    @SerialName("name_zh") val nameZh: String? = null,
    @SerialName("name_en") val nameEn: String? = null,
    val icon: String? = null,
) {
    val displayName: String get() = nameZh?.takeIf { it.isNotBlank() } ?: nameEn.orEmpty()
}

/** 一局的比分：总比分 + 进攻/防守半场 + 加时 */
@Serializable
data class ScoreHalf(
    val total: Int = 0,
    val atk: Int = 0,
    val def: Int = 0,
    @SerialName("over_time_atk") val otAtk: Int = 0,
    @SerialName("over_time_def") val otDef: Int = 0,
)

@Serializable
data class RoundTeam(
    @SerialName("team_id") val id: String? = null,
    @SerialName("team_name") val name: String? = null,
    @SerialName("team_name_short") val short: String? = null,
    @SerialName("team_icon") val icon: String? = null,
)

/**
 * 单回合结果（实测语义）：win_team 1=主队 2=客队；
 * win_camp 获胜方阵营 1=防守 2=进攻；
 * mode 获胜方式 1=时间耗尽 2=引爆 3=歼灭 4=拆除
 */
@Serializable
data class RoundEntry(
    @SerialName("win_team") val winTeam: Int = 0,
    @SerialName("win_camp") val winCamp: Int = 0,
    val mode: Int = 0,
)

@Serializable
data class PlayerProfile(
    @SerialName("person_id") val id: String? = null,
    @SerialName("real_name") val realName: String? = null,
    @SerialName("real_name_en") val realNameEn: String? = null,
    val icon: String? = null,
    @SerialName("nationality_icon") val nationalityIcon: String? = null,
)

@Serializable
data class CareerInfo(
    @SerialName("id_name") val idName: String? = null,
    val position: String? = null,
)

@Serializable
data class HeroInfo(
    @SerialName("hero_zh") val nameZh: String? = null,
    @SerialName("hero_en") val nameEn: String? = null,
    val icon: String? = null,
)

/** 单图选手数据 */
@Serializable
data class PlayerMapStats(
    @SerialName("is_main") val isMain: Boolean = false,
    @SerialName("player_info") val player: PlayerProfile? = null,
    @SerialName("career_info") val career: CareerInfo? = null,
    val hero: HeroInfo? = null,
    val acs: Double? = null,
    val rating: Double? = null,
    val kast: Double? = null,
    val adr: Double? = null,
    val hs: Double? = null,
    val kills: Int = 0,
    val deaths: Int = 0,
    val assists: Int = 0,
    /** 首杀 / 首死（接口未统计时为 0） */
    val fk: Int = 0,
    val fd: Int = 0,
    val sort: Int = 0,
)

/** 全场选手汇总（all[]，hero 为使用过的英雄列表） */
@Serializable
data class PlayerMatchStats(
    @SerialName("is_main") val isMain: Boolean = false,
    @SerialName("player_info") val player: PlayerProfile? = null,
    @SerialName("career_info") val career: CareerInfo? = null,
    val hero: List<HeroInfo> = emptyList(),
    @SerialName("round_times") val rounds: Int = 0,
    val acs: Double? = null,
    val rating: Double? = null,
    val kast: Double? = null,
    val adr: Double? = null,
    val hs: Double? = null,
    val kills: Int = 0,
    val deaths: Int = 0,
    val assists: Int = 0,
    /** 首杀 / 首死（接口未统计时为 0） */
    val fk: Int = 0,
    val fd: Int = 0,
)
