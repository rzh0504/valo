import Foundation

/// 比赛状态（实测语义）：1 未开始 · 2 进行中 · 3 已结束
enum MatchStatus {
    static let scheduled = 1
    static let live = 2
    static let finished = 3
}

struct MatchListRequest: Encodable, Sendable {
    let gameId: String
    let page: Int
    let pageSize: Int
    let platform: String
    let matchStatus: [Int]
    let sortByStartTime: Int
    let startTime: Int64?
    let endTime: Int64?
    let tournamentId: String?

    enum CodingKeys: String, CodingKey {
        case gameId = "game_id"
        case page
        case pageSize = "page_size"
        case platform
        case matchStatus = "match_status"
        case sortByStartTime = "sort_by_start_time"
        case startTime = "start_time"
        case endTime = "end_time"
        case tournamentId = "tournament_id"
    }
}

struct TournamentListRequest: Encodable, Sendable {
    let gameId: String
    let page: Int
    let pageSize: Int
    let seriesId: String?
    let startTimeSort: String?

    enum CodingKeys: String, CodingKey {
        case gameId = "game_id"
        case page
        case pageSize = "page_size"
        case seriesId = "series_id"
        case startTimeSort = "start_time_sort"
    }
}

struct ApiEnvelope<T: Decodable>: Decodable {
    let code: Int
    let data: T?

    enum CodingKeys: String, CodingKey {
        case code
        case data
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        code = try c.decodeIfPresent(Int.self, forKey: .code) ?? 0
        data = try c.decodeIfPresent(T.self, forKey: .data)
    }
}

struct MatchListData: Codable, Sendable {
    let count: Int
    let list: [MatchItem]

    enum CodingKeys: String, CodingKey {
        case count
        case list
    }

    init(count: Int = 0, list: [MatchItem] = []) {
        self.count = count
        self.list = list
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        count = try c.decodeIfPresent(Int.self, forKey: .count) ?? 0
        list = try c.decodeIfPresent([MatchItem].self, forKey: .list) ?? []
    }
}

struct BattleDetailData: Decodable, Sendable {
    let match: MatchItem?
}

struct TeamRecentSummary: Codable, Sendable, Equatable {
    let total: Int
    let win: Int
    let winRate: Double
    let lose: Int

    enum CodingKeys: String, CodingKey {
        case total = "match_total_count"
        case win = "match_win_count"
        case winRate = "match_win_rate"
        case lose = "match_lose_count"
    }

    init(total: Int = 0, win: Int = 0, winRate: Double = 0.0, lose: Int = 0) {
        self.total = total
        self.win = win
        self.winRate = winRate
        self.lose = lose
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        total = try c.decodeIfPresent(Int.self, forKey: .total) ?? 0
        win = try c.decodeIfPresent(Int.self, forKey: .win) ?? 0
        winRate = try c.decodeIfPresent(Double.self, forKey: .winRate) ?? 0.0
        lose = try c.decodeIfPresent(Int.self, forKey: .lose) ?? 0
    }
}

struct FightHistoryData: Codable, Sendable, Equatable {
    let mainScoreCount: TeamRecentSummary?
    let guestScoreCount: TeamRecentSummary?
    let matchList: [MatchItem]

    enum CodingKeys: String, CodingKey {
        case mainScoreCount = "main_score_count"
        case guestScoreCount = "guest_score_count"
        case matchList = "match_list"
    }

    init(
        mainScoreCount: TeamRecentSummary? = nil,
        guestScoreCount: TeamRecentSummary? = nil,
        matchList: [MatchItem] = []
    ) {
        self.mainScoreCount = mainScoreCount
        self.guestScoreCount = guestScoreCount
        self.matchList = matchList
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        mainScoreCount = try c.decodeIfPresent(TeamRecentSummary.self, forKey: .mainScoreCount)
        guestScoreCount = try c.decodeIfPresent(TeamRecentSummary.self, forKey: .guestScoreCount)
        matchList = try c.decodeIfPresent([MatchItem].self, forKey: .matchList) ?? []
    }
}

struct MapRecord: Codable, Sendable, Identifiable, Equatable {
    let id: String
    let nameZh: String?
    let nameEn: String?
    let icon: String?
    let mainMatches: Int
    let mainWins: Int
    let guestMatches: Int
    let guestWins: Int

    var displayName: String {
        if let zh = nameZh, !zh.trimmingCharacters(in: .whitespaces).isEmpty {
            return zh
        }
        return nameEn ?? ""
    }

    var hasData: Bool {
        mainMatches > 0 || guestMatches > 0
    }

    enum CodingKeys: String, CodingKey {
        case id = "map_id"
        case nameZh = "name_zh"
        case nameEn = "name_en"
        case icon
        case mainMatches = "main_match_times"
        case mainWins = "main_win_times"
        case guestMatches = "guest_match_times"
        case guestWins = "guest_win_times"
    }

    init(
        id: String = "",
        nameZh: String? = nil,
        nameEn: String? = nil,
        icon: String? = nil,
        mainMatches: Int = 0,
        mainWins: Int = 0,
        guestMatches: Int = 0,
        guestWins: Int = 0
    ) {
        self.id = id
        self.nameZh = nameZh
        self.nameEn = nameEn
        self.icon = icon
        self.mainMatches = mainMatches
        self.mainWins = mainWins
        self.guestMatches = guestMatches
        self.guestWins = guestWins
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        nameZh = try c.decodeIfPresent(String.self, forKey: .nameZh)
        nameEn = try c.decodeIfPresent(String.self, forKey: .nameEn)
        icon = try c.decodeIfPresent(String.self, forKey: .icon)
        mainMatches = try c.decodeIfPresent(Int.self, forKey: .mainMatches) ?? 0
        mainWins = try c.decodeIfPresent(Int.self, forKey: .mainWins) ?? 0
        guestMatches = try c.decodeIfPresent(Int.self, forKey: .guestMatches) ?? 0
        guestWins = try c.decodeIfPresent(Int.self, forKey: .guestWins) ?? 0
    }
}

struct GameMap: Codable, Sendable, Identifiable {
    let id: String
    let nameZh: String?
    let nameEn: String?
    let icon: String?
    let status: Int

    enum CodingKeys: String, CodingKey {
        case id = "unique_id"
        case nameZh = "name_zh"
        case nameEn = "name_en"
        case icon
        case status = "map_status"
    }

    init(id: String = "", nameZh: String? = nil, nameEn: String? = nil, icon: String? = nil, status: Int = 0) {
        self.id = id
        self.nameZh = nameZh
        self.nameEn = nameEn
        self.icon = icon
        self.status = status
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        nameZh = try c.decodeIfPresent(String.self, forKey: .nameZh)
        nameEn = try c.decodeIfPresent(String.self, forKey: .nameEn)
        icon = try c.decodeIfPresent(String.self, forKey: .icon)
        status = try c.decodeIfPresent(Int.self, forKey: .status) ?? 0
    }
}

struct TournamentListData: Codable, Sendable {
    let count: Int
    let list: [TournamentItem]

    enum CodingKeys: String, CodingKey {
        case count
        case list
    }

    init(count: Int = 0, list: [TournamentItem] = []) {
        self.count = count
        self.list = list
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        count = try c.decodeIfPresent(Int.self, forKey: .count) ?? 0
        list = try c.decodeIfPresent([TournamentItem].self, forKey: .list) ?? []
    }
}

struct TournamentSeriesInfo: Codable, Sendable, Equatable {
    let id: String
    let name: String?
    let nameEnSub: String?
    let icon: String?

    enum CodingKeys: String, CodingKey {
        case id = "series_id"
        case name = "series_name"
        case nameEnSub = "series_name_en_sub"
        case icon = "series_icon"
    }

    init(id: String = "", name: String? = nil, nameEnSub: String? = nil, icon: String? = nil) {
        self.id = id
        self.name = name
        self.nameEnSub = nameEnSub
        self.icon = icon
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        name = try c.decodeIfPresent(String.self, forKey: .name)
        nameEnSub = try c.decodeIfPresent(String.self, forKey: .nameEnSub)
        icon = try c.decodeIfPresent(String.self, forKey: .icon)
    }
}

struct TournamentItem: Codable, Sendable, Identifiable {
    let id: String
    let name: String?
    let icon: String?
    let startDate: Int64
    let endDate: Int64
    let series: TournamentSeriesInfo?
    let secondSeries: TournamentSeriesInfo?
    let group: GroupInfo?
    let status: Int
    let level: String?
    let totalBonus: String?
    let zoneName: String?
    let suppleText: String?

    enum CodingKeys: String, CodingKey {
        case id = "tournament_id"
        case name
        case icon
        case startDate = "start_date"
        case endDate = "end_date"
        case series = "series_info"
        case secondSeries = "second_series_info"
        case group = "tournament_group_info"
        case status = "tournament_status"
        case level
        case totalBonus = "total_bonus"
        case zoneName = "zone_name"
        case suppleText = "supple_text"
    }

    init(
        id: String = "",
        name: String? = nil,
        icon: String? = nil,
        startDate: Int64 = 0,
        endDate: Int64 = 0,
        series: TournamentSeriesInfo? = nil,
        secondSeries: TournamentSeriesInfo? = nil,
        group: GroupInfo? = nil,
        status: Int = 0,
        level: String? = nil,
        totalBonus: String? = nil,
        zoneName: String? = nil,
        suppleText: String? = nil
    ) {
        self.id = id
        self.name = name
        self.icon = icon
        self.startDate = startDate
        self.endDate = endDate
        self.series = series
        self.secondSeries = secondSeries
        self.group = group
        self.status = status
        self.level = level
        self.totalBonus = totalBonus
        self.zoneName = zoneName
        self.suppleText = suppleText
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        name = try c.decodeIfPresent(String.self, forKey: .name)
        icon = try c.decodeIfPresent(String.self, forKey: .icon)
        startDate = try c.decodeIfPresent(Int64.self, forKey: .startDate) ?? 0
        endDate = try c.decodeIfPresent(Int64.self, forKey: .endDate) ?? 0
        series = try c.decodeIfPresent(TournamentSeriesInfo.self, forKey: .series)
        secondSeries = try c.decodeIfPresent(TournamentSeriesInfo.self, forKey: .secondSeries)
        group = try c.decodeIfPresent(GroupInfo.self, forKey: .group)
        status = try c.decodeIfPresent(Int.self, forKey: .status) ?? 0
        level = try c.decodeIfPresent(String.self, forKey: .level)
        totalBonus = try c.decodeIfPresent(String.self, forKey: .totalBonus)
        zoneName = try c.decodeIfPresent(String.self, forKey: .zoneName)
        suppleText = try c.decodeIfPresent(String.self, forKey: .suppleText)
    }
}

struct TournamentFilterMeta: Codable, Sendable, Equatable {
    let seriesId: String?
    let zone: String?

    enum CodingKeys: String, CodingKey {
        case seriesId = "series_id"
        case zone
    }

    init(seriesId: String? = nil, zone: String? = nil) {
        self.seriesId = seriesId
        self.zone = zone
    }
}

enum TournamentZones {
    static let all = "all"
    static let global = "global"
    static let china = "china"
    static let pacific = "pacific"
    static let emea = "emea"
    static let americas = "americas"
}

struct ZoneOption: Identifiable, Sendable {
    var id: String { zone }
    let zone: String
    let label: String
    let icon: String?
}

let tournamentZoneOptions: [ZoneOption] = [
    ZoneOption(zone: TournamentZones.global, label: "全球", icon: "/cms/20240912/1726130881087.png"),
    ZoneOption(zone: TournamentZones.china, label: "中国", icon: "/cms/20250812/1754980059186.png"),
    ZoneOption(zone: TournamentZones.pacific, label: "太平洋", icon: "/cms/20250812/1754980185964.png"),
    ZoneOption(zone: TournamentZones.emea, label: "EMEA", icon: "/cms/20250812/1754980254408.png"),
    ZoneOption(zone: TournamentZones.americas, label: "美洲", icon: "/cms/20250812/1754980221789.png"),
]

let tournamentLevels: [String] = ["S", "A", "B", "C"]

/// zone_name → 大区桶
func tournamentZoneBucket(_ zoneName: String?) -> String? {
    guard let zoneName else { return nil }
    if zoneName.contains("全球") || zoneName.contains("Global") {
        return TournamentZones.global
    }
    if zoneName.contains("港台") {
        return TournamentZones.pacific
    }
    if zoneName.contains("中国") || zoneName.hasPrefix("CN") {
        return TournamentZones.china
    }
    if ["美洲", "拉美", "北美", "南美", "巴西"].contains(where: { zoneName.contains($0) }) {
        return TournamentZones.americas
    }
    if ["EMEA", "欧", "中东", "北非", "非洲", "土耳其", "独联体", "海湾", "德语", "西班牙", "法国", "葡萄牙", "意大利"]
        .contains(where: { zoneName.contains($0) }) {
        return TournamentZones.emea
    }
    if ["太平洋", "日本", "韩国", "东南亚", "印尼", "马来", "新加坡", "泰国", "越南", "菲律宾", "南亚", "大洋洲", "亚太"]
        .contains(where: { zoneName.contains($0) }) {
        return TournamentZones.pacific
    }
    return nil
}

struct MatchItem: Codable, Sendable, Identifiable, Equatable {
    let id: String
    let tournament: TournamentInfo?
    let group: GroupInfo?
    let stage: StageInfo?
    let scheduleName: String?
    let boNum: Int
    let startTime: Int64
    let status: Int
    let versus: VersusInfo?
    let links: [LinkInfo]
    let level: String?

    var isLive: Bool { status == MatchStatus.live }
    var isFinished: Bool { status == MatchStatus.finished }

    enum CodingKeys: String, CodingKey {
        case id = "unique_id"
        case tournament = "tournament_info"
        case group = "tournament_group_info"
        case stage = "stage_info"
        case scheduleName = "schedule_name"
        case boNum = "match_num_type"
        case startTime = "match_start_time"
        case status = "match_status"
        case versus = "versus_info"
        case links
        case level
    }

    init(
        id: String = "",
        tournament: TournamentInfo? = nil,
        group: GroupInfo? = nil,
        stage: StageInfo? = nil,
        scheduleName: String? = nil,
        boNum: Int = 0,
        startTime: Int64 = 0,
        status: Int = 0,
        versus: VersusInfo? = nil,
        links: [LinkInfo] = [],
        level: String? = nil
    ) {
        self.id = id
        self.tournament = tournament
        self.group = group
        self.stage = stage
        self.scheduleName = scheduleName
        self.boNum = boNum
        self.startTime = startTime
        self.status = status
        self.versus = versus
        self.links = links
        self.level = level
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        tournament = try c.decodeIfPresent(TournamentInfo.self, forKey: .tournament)
        group = try c.decodeIfPresent(GroupInfo.self, forKey: .group)
        stage = try c.decodeIfPresent(StageInfo.self, forKey: .stage)
        scheduleName = try c.decodeIfPresent(String.self, forKey: .scheduleName)
        boNum = try c.decodeIfPresent(Int.self, forKey: .boNum) ?? 0
        startTime = try c.decodeIfPresent(Int64.self, forKey: .startTime) ?? 0
        status = try c.decodeIfPresent(Int.self, forKey: .status) ?? 0
        versus = try c.decodeIfPresent(VersusInfo.self, forKey: .versus)
        links = try c.decodeIfPresent([LinkInfo].self, forKey: .links) ?? []
        level = try c.decodeIfPresent(String.self, forKey: .level)
    }
}

struct TournamentInfo: Codable, Sendable, Equatable {
    let id: String?
    let nameMain: String?
    let nameSub: String?
    let suppleText: String?
    let icon: String?

    enum CodingKeys: String, CodingKey {
        case id = "tournament_id"
        case nameMain = "name_main"
        case nameSub = "name_sub"
        case suppleText = "supple_text"
        case icon
    }

    init(id: String? = nil, nameMain: String? = nil, nameSub: String? = nil, suppleText: String? = nil, icon: String? = nil) {
        self.id = id
        self.nameMain = nameMain
        self.nameSub = nameSub
        self.suppleText = suppleText
        self.icon = icon
    }
}

struct GroupInfo: Codable, Sendable, Equatable {
    let id: String?
    let nameMain: String?
    let nameSub: String?
    let icon: String?

    enum CodingKeys: String, CodingKey {
        case id = "tournament_group_id"
        case nameMain = "name_main"
        case nameSub = "name_sub"
        case icon
    }
}

struct StageInfo: Codable, Sendable, Equatable {
    let id: String?
    let name: String?

    enum CodingKeys: String, CodingKey {
        case id = "stage_id"
        case name = "stage_name"
    }
}

struct VersusInfo: Codable, Sendable, Equatable {
    let mainCamp: [Participant]?
    let mainScore: String?
    let guestCamp: [Participant]?
    let guestScore: String?
    /// 1 主队胜 · 2 客队胜 · 3 未决出
    let isMainWin: Int

    enum CodingKeys: String, CodingKey {
        case mainCamp = "main_camp"
        case mainScore = "main_score"
        case guestCamp = "guest_camp"
        case guestScore = "guest_score"
        case isMainWin = "is_main_win"
    }

    init(
        mainCamp: [Participant]? = nil,
        mainScore: String? = nil,
        guestCamp: [Participant]? = nil,
        guestScore: String? = nil,
        isMainWin: Int = 0
    ) {
        self.mainCamp = mainCamp
        self.mainScore = mainScore
        self.guestCamp = guestCamp
        self.guestScore = guestScore
        self.isMainWin = isMainWin
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        mainCamp = try c.decodeIfPresent([Participant].self, forKey: .mainCamp)
        mainScore = try c.decodeIfPresent(String.self, forKey: .mainScore)
        guestCamp = try c.decodeIfPresent([Participant].self, forKey: .guestCamp)
        guestScore = try c.decodeIfPresent(String.self, forKey: .guestScore)
        isMainWin = try c.decodeIfPresent(Int.self, forKey: .isMainWin) ?? 0
    }
}

struct Participant: Codable, Sendable, Equatable {
    let id: String?
    let nameMain: String?
    let nameShort: String?
    let icon: String?
    let tag: String?
    let tagIcon: String?
    let color: String?
    let desc: String?

    var displayName: String {
        if let short = nameShort, !short.trimmingCharacters(in: .whitespaces).isEmpty {
            return short
        }
        return nameMain ?? ""
    }

    enum CodingKeys: String, CodingKey {
        case id = "participant_id"
        case nameMain = "name_main"
        case nameShort = "name_short"
        case icon
        case tag
        case tagIcon = "tag_icon"
        case color
        case desc
    }

    init(
        id: String? = nil,
        nameMain: String? = nil,
        nameShort: String? = nil,
        icon: String? = nil,
        tag: String? = nil,
        tagIcon: String? = nil,
        color: String? = nil,
        desc: String? = nil
    ) {
        self.id = id
        self.nameMain = nameMain
        self.nameShort = nameShort
        self.icon = icon
        self.tag = tag
        self.tagIcon = tagIcon
        self.color = color
        self.desc = desc
    }
}

struct LinkInfo: Codable, Sendable, Equatable {
    let type: Int
    let platform: Int
    let url: String?
    let desc: String?

    enum CodingKeys: String, CodingKey {
        case type = "link_type"
        case platform
        case url
        case desc
    }

    init(type: Int = 0, platform: Int = 0, url: String? = nil, desc: String? = nil) {
        self.type = type
        self.platform = platform
        self.url = url
        self.desc = desc
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        type = try c.decodeIfPresent(Int.self, forKey: .type) ?? 0
        platform = try c.decodeIfPresent(Int.self, forKey: .platform) ?? 0
        url = try c.decodeIfPresent(String.self, forKey: .url)
        desc = try c.decodeIfPresent(String.self, forKey: .desc)
    }
}

// ---------- 比赛明细（地图 / 小局 / 选手，get_valorant_round） ----------

struct RoundData: Codable, Sendable, Equatable {
    let all: [PlayerMatchStats]
    let list: [MapRoundData]

    enum CodingKeys: String, CodingKey {
        case all
        case list
    }

    init(all: [PlayerMatchStats] = [], list: [MapRoundData] = []) {
        self.all = all
        self.list = list
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        all = try c.decodeIfPresent([PlayerMatchStats].self, forKey: .all) ?? []
        list = try c.decodeIfPresent([MapRoundData].self, forKey: .list) ?? []
    }
}

struct MapRoundData: Codable, Sendable, Equatable {
    let map: MapInfo?
    let mainScore: ScoreHalf?
    let guestScore: ScoreHalf?
    let mainTeam: RoundTeam?
    let guestTeam: RoundTeam?
    let rounds: [RoundEntry]
    let isOvertime: Bool
    let isEnd: Bool
    let players: [PlayerMapStats]

    enum CodingKeys: String, CodingKey {
        case map
        case mainScore = "main_score"
        case guestScore = "guest_score"
        case mainTeam = "main_team"
        case guestTeam = "guest_team"
        case rounds = "round_detail"
        case isOvertime = "is_overtime"
        case isEnd = "is_end"
        case players = "player_info"
    }

    init(
        map: MapInfo? = nil,
        mainScore: ScoreHalf? = nil,
        guestScore: ScoreHalf? = nil,
        mainTeam: RoundTeam? = nil,
        guestTeam: RoundTeam? = nil,
        rounds: [RoundEntry] = [],
        isOvertime: Bool = false,
        isEnd: Bool = false,
        players: [PlayerMapStats] = []
    ) {
        self.map = map
        self.mainScore = mainScore
        self.guestScore = guestScore
        self.mainTeam = mainTeam
        self.guestTeam = guestTeam
        self.rounds = rounds
        self.isOvertime = isOvertime
        self.isEnd = isEnd
        self.players = players
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        map = try c.decodeIfPresent(MapInfo.self, forKey: .map)
        mainScore = try c.decodeIfPresent(ScoreHalf.self, forKey: .mainScore)
        guestScore = try c.decodeIfPresent(ScoreHalf.self, forKey: .guestScore)
        mainTeam = try c.decodeIfPresent(RoundTeam.self, forKey: .mainTeam)
        guestTeam = try c.decodeIfPresent(RoundTeam.self, forKey: .guestTeam)
        rounds = try c.decodeIfPresent([RoundEntry].self, forKey: .rounds) ?? []
        isOvertime = try c.decodeIfPresent(Bool.self, forKey: .isOvertime) ?? false
        isEnd = try c.decodeIfPresent(Bool.self, forKey: .isEnd) ?? false
        players = try c.decodeIfPresent([PlayerMapStats].self, forKey: .players) ?? []
    }
}

struct MapInfo: Codable, Sendable, Equatable {
    let id: String?
    let nameZh: String?
    let nameEn: String?
    let icon: String?

    var displayName: String {
        if let zh = nameZh, !zh.trimmingCharacters(in: .whitespaces).isEmpty {
            return zh
        }
        return nameEn ?? ""
    }

    enum CodingKeys: String, CodingKey {
        case id = "map_id"
        case nameZh = "name_zh"
        case nameEn = "name_en"
        case icon
    }
}

struct ScoreHalf: Codable, Sendable, Equatable {
    let total: Int
    let atk: Int
    let def: Int
    let otAtk: Int
    let otDef: Int

    enum CodingKeys: String, CodingKey {
        case total
        case atk
        case def
        case otAtk = "over_time_atk"
        case otDef = "over_time_def"
    }

    init(total: Int = 0, atk: Int = 0, def: Int = 0, otAtk: Int = 0, otDef: Int = 0) {
        self.total = total
        self.atk = atk
        self.def = def
        self.otAtk = otAtk
        self.otDef = otDef
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        total = try c.decodeIfPresent(Int.self, forKey: .total) ?? 0
        atk = try c.decodeIfPresent(Int.self, forKey: .atk) ?? 0
        def = try c.decodeIfPresent(Int.self, forKey: .def) ?? 0
        otAtk = try c.decodeIfPresent(Int.self, forKey: .otAtk) ?? 0
        otDef = try c.decodeIfPresent(Int.self, forKey: .otDef) ?? 0
    }
}

struct RoundTeam: Codable, Sendable, Equatable {
    let id: String?
    let name: String?
    let short: String?
    let icon: String?

    enum CodingKeys: String, CodingKey {
        case id = "team_id"
        case name = "team_name"
        case short = "team_name_short"
        case icon = "team_icon"
    }
}

/// win_team: 1=主队 2=客队; win_camp: 1=防守 2=进攻; mode: 1=时间耗尽 2=引爆 3=歼灭 4=拆除
struct RoundEntry: Codable, Sendable, Equatable {
    let winTeam: Int
    let winCamp: Int
    let mode: Int

    enum CodingKeys: String, CodingKey {
        case winTeam = "win_team"
        case winCamp = "win_camp"
        case mode
    }

    init(winTeam: Int = 0, winCamp: Int = 0, mode: Int = 0) {
        self.winTeam = winTeam
        self.winCamp = winCamp
        self.mode = mode
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        winTeam = try c.decodeIfPresent(Int.self, forKey: .winTeam) ?? 0
        winCamp = try c.decodeIfPresent(Int.self, forKey: .winCamp) ?? 0
        mode = try c.decodeIfPresent(Int.self, forKey: .mode) ?? 0
    }
}

struct PlayerProfile: Codable, Sendable, Equatable {
    let id: String?
    let realName: String?
    let realNameEn: String?
    let icon: String?
    let nationalityIcon: String?

    enum CodingKeys: String, CodingKey {
        case id = "person_id"
        case realName = "real_name"
        case realNameEn = "real_name_en"
        case icon
        case nationalityIcon = "nationality_icon"
    }
}

struct CareerInfo: Codable, Sendable, Equatable {
    let idName: String?
    let position: String?

    enum CodingKeys: String, CodingKey {
        case idName = "id_name"
        case position
    }
}

struct HeroInfo: Codable, Sendable, Equatable {
    let nameZh: String?
    let nameEn: String?
    let icon: String?

    var displayName: String {
        if let nameZh, !nameZh.trimmingCharacters(in: .whitespaces).isEmpty { return nameZh }
        return nameEn ?? ""
    }

    enum CodingKeys: String, CodingKey {
        case nameZh = "hero_zh"
        case nameEn = "hero_en"
        case icon
    }
}

struct PlayerMapStats: Codable, Sendable, Equatable {
    let isMain: Bool
    let player: PlayerProfile?
    let career: CareerInfo?
    let hero: HeroInfo?
    let acs: Double?
    let rating: Double?
    let kast: Double?
    let adr: Double?
    let hs: Double?
    let kills: Int
    let deaths: Int
    let assists: Int
    let fk: Int
    let fd: Int
    let sort: Int

    enum CodingKeys: String, CodingKey {
        case isMain = "is_main"
        case player = "player_info"
        case career = "career_info"
        case hero
        case acs
        case rating
        case kast
        case adr
        case hs
        case kills
        case deaths
        case assists
        case fk
        case fd
        case sort
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        isMain = try c.decodeIfPresent(Bool.self, forKey: .isMain) ?? false
        player = try c.decodeIfPresent(PlayerProfile.self, forKey: .player)
        career = try c.decodeIfPresent(CareerInfo.self, forKey: .career)
        hero = try c.decodeIfPresent(HeroInfo.self, forKey: .hero)
        acs = try c.decodeIfPresent(Double.self, forKey: .acs)
        rating = try c.decodeIfPresent(Double.self, forKey: .rating)
        kast = try c.decodeIfPresent(Double.self, forKey: .kast)
        adr = try c.decodeIfPresent(Double.self, forKey: .adr)
        hs = try c.decodeIfPresent(Double.self, forKey: .hs)
        kills = try c.decodeIfPresent(Int.self, forKey: .kills) ?? 0
        deaths = try c.decodeIfPresent(Int.self, forKey: .deaths) ?? 0
        assists = try c.decodeIfPresent(Int.self, forKey: .assists) ?? 0
        fk = try c.decodeIfPresent(Int.self, forKey: .fk) ?? 0
        fd = try c.decodeIfPresent(Int.self, forKey: .fd) ?? 0
        sort = try c.decodeIfPresent(Int.self, forKey: .sort) ?? 0
    }
}

struct PlayerMatchStats: Codable, Sendable, Equatable {
    let isMain: Bool
    let player: PlayerProfile?
    let career: CareerInfo?
    let hero: [HeroInfo]
    let rounds: Int
    let acs: Double?
    let rating: Double?
    let kast: Double?
    let adr: Double?
    let hs: Double?
    let kills: Int
    let deaths: Int
    let assists: Int
    let fk: Int
    let fd: Int

    enum CodingKeys: String, CodingKey {
        case isMain = "is_main"
        case player = "player_info"
        case career = "career_info"
        case hero
        case rounds = "round_times"
        case acs
        case rating
        case kast
        case adr
        case hs
        case kills
        case deaths
        case assists
        case fk
        case fd
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        isMain = try c.decodeIfPresent(Bool.self, forKey: .isMain) ?? false
        player = try c.decodeIfPresent(PlayerProfile.self, forKey: .player)
        career = try c.decodeIfPresent(CareerInfo.self, forKey: .career)
        hero = try c.decodeIfPresent([HeroInfo].self, forKey: .hero) ?? []
        rounds = try c.decodeIfPresent(Int.self, forKey: .rounds) ?? 0
        acs = try c.decodeIfPresent(Double.self, forKey: .acs)
        rating = try c.decodeIfPresent(Double.self, forKey: .rating)
        kast = try c.decodeIfPresent(Double.self, forKey: .kast)
        adr = try c.decodeIfPresent(Double.self, forKey: .adr)
        hs = try c.decodeIfPresent(Double.self, forKey: .hs)
        kills = try c.decodeIfPresent(Int.self, forKey: .kills) ?? 0
        deaths = try c.decodeIfPresent(Int.self, forKey: .deaths) ?? 0
        assists = try c.decodeIfPresent(Int.self, forKey: .assists) ?? 0
        fk = try c.decodeIfPresent(Int.self, forKey: .fk) ?? 0
        fd = try c.decodeIfPresent(Int.self, forKey: .fd) ?? 0
    }
}

// MARK: - 赛事阶段与积分榜（tournament/stage_with_group、tournament/integral/table/v2）

struct TournamentStage: Codable, Sendable, Identifiable, Equatable {
    let id: String
    let name: String?
    let startDate: Int64
    let endDate: Int64
    let groupList: [StageGroup]

    enum CodingKeys: String, CodingKey {
        case id = "unique_id"
        case name = "stage_name"
        case startDate = "start_date"
        case endDate = "end_date"
        case groupList = "group_list"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        name = try c.decodeIfPresent(String.self, forKey: .name)
        startDate = try c.decodeIfPresent(Int64.self, forKey: .startDate) ?? 0
        endDate = try c.decodeIfPresent(Int64.self, forKey: .endDate) ?? 0
        groupList = try c.decodeIfPresent([StageGroup].self, forKey: .groupList) ?? []
    }
}

struct StageGroup: Codable, Sendable, Identifiable, Equatable {
    let id: String
    let name: String?

    enum CodingKeys: String, CodingKey {
        case id = "unique_id"
        case name = "group_name"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        name = try c.decodeIfPresent(String.self, forKey: .name)
    }
}

struct IntegralGroup: Codable, Sendable, Equatable {
    let groupId: String?
    let rows: [IntegralRow]

    enum CodingKeys: String, CodingKey {
        case groupId = "group_id"
        case rows = "integral_list"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        groupId = try c.decodeIfPresent(String.self, forKey: .groupId)
        rows = try c.decodeIfPresent([IntegralRow].self, forKey: .rows) ?? []
    }
}

struct IntegralRow: Codable, Sendable, Equatable {
    let team: Participant?
    let win: Int
    let lose: Int
    let draw: Int
    let roundWin: Int
    let roundLose: Int

    var roundDiff: Int { roundWin - roundLose }

    enum CodingKeys: String, CodingKey {
        case team = "participant_info"
        case win
        case lose
        case draw
        case roundWin = "round_win"
        case roundLose = "round_lose"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        team = try c.decodeIfPresent(Participant.self, forKey: .team)
        win = try c.decodeIfPresent(Int.self, forKey: .win) ?? 0
        lose = try c.decodeIfPresent(Int.self, forKey: .lose) ?? 0
        draw = try c.decodeIfPresent(Int.self, forKey: .draw) ?? 0
        roundWin = try c.decodeIfPresent(Int.self, forKey: .roundWin) ?? 0
        roundLose = try c.decodeIfPresent(Int.self, forKey: .roundLose) ?? 0
    }
}

// MARK: - 战队详情（team/base、team/roster、team/get_stats、team/reward、get_team_record）

struct TeamStatsRequest: Encodable, Sendable {
    let teamId: String
    let gameId: String

    enum CodingKeys: String, CodingKey {
        case teamId = "team_id"
        case gameId = "game_id"
    }
}

struct TeamRef: Codable, Sendable, Equatable {
    let id: String
    let name: String?
    let short: String?
    let icon: String?

    enum CodingKeys: String, CodingKey {
        case id = "team_id"
        case name = "team_name"
        case short = "team_name_short"
        case icon = "team_icon"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        name = try c.decodeIfPresent(String.self, forKey: .name)
        short = try c.decodeIfPresent(String.self, forKey: .short)
        icon = try c.decodeIfPresent(String.self, forKey: .icon)
    }
}

struct TeamBase: Codable, Sendable, Equatable {
    let id: String
    let nameMain: String?
    let nameSub: String?
    let nameShort: String?
    let icon: String?
    let zoneName: String?
    let zoneIcon: String?
    let describe: String?
    let city: String?
    let establishDate: String?
    let links: [LinkInfo]
    let previousTeam: [TeamRef]

    var displayName: String { nameMain ?? "" }

    enum CodingKeys: String, CodingKey {
        case id = "unique_id"
        case nameMain = "name_main"
        case nameSub = "name_sub"
        case nameShort = "name_short"
        case icon
        case zoneName = "zone_name"
        case zoneIcon = "zone_icon"
        case describe
        case city
        case establishDate = "establish_date_str"
        case links
        case previousTeam = "previous_team_info"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        nameMain = try c.decodeIfPresent(String.self, forKey: .nameMain)
        nameSub = try c.decodeIfPresent(String.self, forKey: .nameSub)
        nameShort = try c.decodeIfPresent(String.self, forKey: .nameShort)
        icon = try c.decodeIfPresent(String.self, forKey: .icon)
        zoneName = try c.decodeIfPresent(String.self, forKey: .zoneName)
        zoneIcon = try c.decodeIfPresent(String.self, forKey: .zoneIcon)
        describe = try c.decodeIfPresent(String.self, forKey: .describe)
        city = try c.decodeIfPresent(String.self, forKey: .city)
        establishDate = try c.decodeIfPresent(String.self, forKey: .establishDate)
        links = try c.decodeIfPresent([LinkInfo].self, forKey: .links) ?? []
        previousTeam = try c.decodeIfPresent([TeamRef].self, forKey: .previousTeam) ?? []
    }
}

struct RosterPerson: Codable, Sendable, Equatable {
    let id: String
    let name: String?
    let icon: String?

    enum CodingKeys: String, CodingKey {
        case id = "person_id"
        case name = "person_name"
        case icon = "person_icon"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        name = try c.decodeIfPresent(String.self, forKey: .name)
        icon = try c.decodeIfPresent(String.self, forKey: .icon)
    }
}

struct RosterCareer: Codable, Sendable, Equatable {
    let id: String
    let type: Int
    let position: String?
    let role: String?
    let idName: String?

    var roleLabel: String {
        if let role, !role.trimmingCharacters(in: .whitespaces).isEmpty { return role }
        return position ?? ""
    }

    enum CodingKeys: String, CodingKey {
        case id = "career_id"
        case type = "career_type"
        case position
        case role
        case idName = "career_id_name"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        type = try c.decodeIfPresent(Int.self, forKey: .type) ?? 0
        position = try c.decodeIfPresent(String.self, forKey: .position)
        role = try c.decodeIfPresent(String.self, forKey: .role)
        idName = try c.decodeIfPresent(String.self, forKey: .idName)
    }
}

struct RosterMember: Codable, Sendable, Equatable {
    let joinDate: String?
    let leaveDate: String?
    let nationalityIcon: String?
    let isSub: Bool
    let isInactive: Bool
    let person: RosterPerson?
    let career: RosterCareer?

    enum CodingKeys: String, CodingKey {
        case joinDate = "join_date_str"
        case leaveDate = "leave_date_str"
        case nationalityIcon = "nationality_icon"
        case isSub = "is_sub"
        case isInactive = "is_inactive"
        case person = "player_info"
        case career = "career_info"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        joinDate = try c.decodeIfPresent(String.self, forKey: .joinDate)
        leaveDate = try c.decodeIfPresent(String.self, forKey: .leaveDate)
        nationalityIcon = try c.decodeIfPresent(String.self, forKey: .nationalityIcon)
        isSub = try c.decodeIfPresent(Bool.self, forKey: .isSub) ?? false
        isInactive = try c.decodeIfPresent(Bool.self, forKey: .isInactive) ?? false
        person = try c.decodeIfPresent(RosterPerson.self, forKey: .person)
        career = try c.decodeIfPresent(RosterCareer.self, forKey: .career)
    }
}

struct TeamRoster: Codable, Sendable, Equatable {
    let active: [RosterMember]
    let former: [RosterMember]
    let organization: [RosterMember]

    enum CodingKeys: String, CodingKey {
        case active = "active_rosters"
        case former = "former_rosters"
        case organization = "organization_rosters"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        active = try c.decodeIfPresent([RosterMember].self, forKey: .active) ?? []
        former = try c.decodeIfPresent([RosterMember].self, forKey: .former) ?? []
        organization = try c.decodeIfPresent([RosterMember].self, forKey: .organization) ?? []
    }
}

struct TeamMapStats: Codable, Sendable, Identifiable, Equatable {
    let id: String
    let nameZh: String?
    let nameEn: String?
    let icon: String?
    let games: Int
    let wins: Int

    var displayName: String {
        if let nameZh, !nameZh.trimmingCharacters(in: .whitespaces).isEmpty { return nameZh }
        return nameEn ?? ""
    }

    enum CodingKeys: String, CodingKey {
        case id = "map_id"
        case nameZh = "map_zh_name"
        case nameEn = "map_en_name"
        case icon = "map_icon"
        case games = "game_count"
        case wins = "game_win_count"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        nameZh = try c.decodeIfPresent(String.self, forKey: .nameZh)
        nameEn = try c.decodeIfPresent(String.self, forKey: .nameEn)
        icon = try c.decodeIfPresent(String.self, forKey: .icon)
        games = try c.decodeIfPresent(Int.self, forKey: .games) ?? 0
        wins = try c.decodeIfPresent(Int.self, forKey: .wins) ?? 0
    }
}

struct TeamStats: Codable, Sendable, Equatable {
    let matchCount: Int
    let matchWinCount: Int
    let gameCount: Int
    let gameWinCount: Int
    let mapStats: [TeamMapStats]

    enum CodingKeys: String, CodingKey {
        case matchCount = "match_count"
        case matchWinCount = "match_win_count"
        case gameCount = "game_count"
        case gameWinCount = "game_win_count"
        case mapStats = "map_stats"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        matchCount = try c.decodeIfPresent(Int.self, forKey: .matchCount) ?? 0
        matchWinCount = try c.decodeIfPresent(Int.self, forKey: .matchWinCount) ?? 0
        gameCount = try c.decodeIfPresent(Int.self, forKey: .gameCount) ?? 0
        gameWinCount = try c.decodeIfPresent(Int.self, forKey: .gameWinCount) ?? 0
        mapStats = try c.decodeIfPresent([TeamMapStats].self, forKey: .mapStats) ?? []
    }
}

struct TeamRecord: Codable, Sendable, Equatable {
    let matchCount: Int
    let matchWinCount: Int
    let roundCount: Int
    let roundWinCount: Int

    enum CodingKeys: String, CodingKey {
        case matchCount = "match_count"
        case matchWinCount = "match_win_count"
        case roundCount = "round_count"
        case roundWinCount = "round_win_count"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        matchCount = try c.decodeIfPresent(Int.self, forKey: .matchCount) ?? 0
        matchWinCount = try c.decodeIfPresent(Int.self, forKey: .matchWinCount) ?? 0
        roundCount = try c.decodeIfPresent(Int.self, forKey: .roundCount) ?? 0
        roundWinCount = try c.decodeIfPresent(Int.self, forKey: .roundWinCount) ?? 0
    }
}

struct TeamRewardData: Codable, Sendable {
    let count: Int
    let list: [TeamReward]

    enum CodingKeys: String, CodingKey {
        case count
        case list
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        count = try c.decodeIfPresent(Int.self, forKey: .count) ?? 0
        list = try c.decodeIfPresent([TeamReward].self, forKey: .list) ?? []
    }
}

struct TeamReward: Codable, Sendable, Identifiable, Equatable {
    let id: String
    let rank: String?
    let rewardTime: Int64
    let date: String?
    let group: GroupInfo?
    let matchCount: Int
    let matchWinCount: Int
    let gameCount: Int
    let gameWinCount: Int
    let bonus: String?

    enum CodingKeys: String, CodingKey {
        case id = "unique_id"
        case rank
        case rewardTime = "reward_date"
        case date = "reward_date_str"
        case group = "tournament_group_info"
        case matchCount = "match_count"
        case matchWinCount = "match_win_count"
        case gameCount = "game_count"
        case gameWinCount = "game_win_count"
        case bonus
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        rank = try c.decodeIfPresent(String.self, forKey: .rank)
        rewardTime = try c.decodeIfPresent(Int64.self, forKey: .rewardTime) ?? 0
        date = try c.decodeIfPresent(String.self, forKey: .date)
        group = try c.decodeIfPresent(GroupInfo.self, forKey: .group)
        matchCount = try c.decodeIfPresent(Int.self, forKey: .matchCount) ?? 0
        matchWinCount = try c.decodeIfPresent(Int.self, forKey: .matchWinCount) ?? 0
        gameCount = try c.decodeIfPresent(Int.self, forKey: .gameCount) ?? 0
        gameWinCount = try c.decodeIfPresent(Int.self, forKey: .gameWinCount) ?? 0
        bonus = try c.decodeIfPresent(String.self, forKey: .bonus)
    }
}

// MARK: - 选手详情（player/base、career_info、achievement、get_top_tournament_stats、get_stats、get_valorant_hero_data）

struct PlayerBase: Codable, Sendable, Equatable {
    let id: String
    let realName: String?
    let realNameEn: String?
    let icon: String?
    let banner: String?
    let tag: String?
    let describe: String?
    let introduction: String?
    let nationality: String?
    let nationalityIcon: String?
    let birth: String?
    let idName: String?
    let position: String?
    let role: String?
    let isSub: Bool
    let isInactive: Bool
    let isRetire: Bool
    let careerStatus: Int
    let team: TeamRef?

    var displayName: String {
        if let idName, !idName.trimmingCharacters(in: .whitespaces).isEmpty { return idName }
        return realName ?? ""
    }

    var bio: String {
        if let introduction, !introduction.trimmingCharacters(in: .whitespaces).isEmpty { return introduction }
        return describe ?? ""
    }

    enum CodingKeys: String, CodingKey {
        case id = "unique_id"
        case realName = "real_name"
        case realNameEn = "real_name_en"
        case icon
        case banner
        case tag
        case describe
        case introduction
        case nationality
        case nationalityIcon = "nationality_icon"
        case birth
        case idName = "career_id_name"
        case position
        case role
        case isSub = "is_sub"
        case isInactive = "is_inactive"
        case isRetire = "is_retire"
        case careerStatus = "career_status"
        case team = "team_info"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        realName = try c.decodeIfPresent(String.self, forKey: .realName)
        realNameEn = try c.decodeIfPresent(String.self, forKey: .realNameEn)
        icon = try c.decodeIfPresent(String.self, forKey: .icon)
        banner = try c.decodeIfPresent(String.self, forKey: .banner)
        tag = try c.decodeIfPresent(String.self, forKey: .tag)
        describe = try c.decodeIfPresent(String.self, forKey: .describe)
        introduction = try c.decodeIfPresent(String.self, forKey: .introduction)
        nationality = try c.decodeIfPresent(String.self, forKey: .nationality)
        nationalityIcon = try c.decodeIfPresent(String.self, forKey: .nationalityIcon)
        birth = try c.decodeIfPresent(String.self, forKey: .birth)
        idName = try c.decodeIfPresent(String.self, forKey: .idName)
        position = try c.decodeIfPresent(String.self, forKey: .position)
        role = try c.decodeIfPresent(String.self, forKey: .role)
        isSub = try c.decodeIfPresent(Bool.self, forKey: .isSub) ?? false
        isInactive = try c.decodeIfPresent(Bool.self, forKey: .isInactive) ?? false
        isRetire = try c.decodeIfPresent(Bool.self, forKey: .isRetire) ?? false
        careerStatus = try c.decodeIfPresent(Int.self, forKey: .careerStatus) ?? 0
        team = try c.decodeIfPresent(TeamRef.self, forKey: .team)
    }
}

struct PlayerCareer: Codable, Sendable, Identifiable, Equatable {
    let id: String
    let position: String?
    let role: String?
    let careerType: Int
    let isRetire: Bool
    let careerStatus: Int
    let startDate: String?
    let endDate: String?
    let team: TeamRef?

    var roleLabel: String {
        [position, role]
            .compactMap { $0?.trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty }
            .joined(separator: " / ")
    }

    enum CodingKeys: String, CodingKey {
        case id = "unique_id"
        case position
        case role
        case careerType = "career_type"
        case isRetire = "is_retire"
        case careerStatus = "career_status"
        case startDate = "start_date"
        case endDate = "end_date"
        case team = "team_info"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        position = try c.decodeIfPresent(String.self, forKey: .position)
        role = try c.decodeIfPresent(String.self, forKey: .role)
        careerType = try c.decodeIfPresent(Int.self, forKey: .careerType) ?? 0
        isRetire = try c.decodeIfPresent(Bool.self, forKey: .isRetire) ?? false
        careerStatus = try c.decodeIfPresent(Int.self, forKey: .careerStatus) ?? 0
        startDate = try c.decodeIfPresent(String.self, forKey: .startDate)
        endDate = try c.decodeIfPresent(String.self, forKey: .endDate)
        team = try c.decodeIfPresent(TeamRef.self, forKey: .team)
    }
}

struct PlayerAchievementData: Codable, Sendable {
    let count: Int
    let list: [PlayerAchievement]

    enum CodingKeys: String, CodingKey {
        case count
        case list
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        count = try c.decodeIfPresent(Int.self, forKey: .count) ?? 0
        list = try c.decodeIfPresent([PlayerAchievement].self, forKey: .list) ?? []
    }
}

struct PlayerAchievementTournament: Codable, Sendable, Equatable {
    let id: String
    let level: String?

    enum CodingKeys: String, CodingKey {
        case id = "tournament_id"
        case level
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
        level = try c.decodeIfPresent(String.self, forKey: .level)
    }
}

struct PlayerAchievementMatch: Codable, Sendable, Equatable {
    let matchId: String

    enum CodingKeys: String, CodingKey {
        case matchId = "match_id"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        matchId = try c.decodeIfPresent(String.self, forKey: .matchId) ?? ""
    }
}

struct PlayerAchievement: Codable, Sendable, Equatable {
    let date: String?
    let ranking: String?
    let tournament: PlayerAchievementTournament?
    let group: GroupInfo?
    let lastMatch: PlayerAchievementMatch?
    let matchCount: Int
    let matchWinCount: Int

    enum CodingKeys: String, CodingKey {
        case date
        case ranking
        case tournament = "tournament_info"
        case group = "tournament_group_info"
        case lastMatch = "last_match"
        case matchCount = "match_count"
        case matchWinCount = "match_win_count"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        date = try c.decodeIfPresent(String.self, forKey: .date)
        ranking = try c.decodeIfPresent(String.self, forKey: .ranking)
        tournament = try c.decodeIfPresent(PlayerAchievementTournament.self, forKey: .tournament)
        group = try c.decodeIfPresent(GroupInfo.self, forKey: .group)
        lastMatch = try c.decodeIfPresent(PlayerAchievementMatch.self, forKey: .lastMatch)
        matchCount = try c.decodeIfPresent(Int.self, forKey: .matchCount) ?? 0
        matchWinCount = try c.decodeIfPresent(Int.self, forKey: .matchWinCount) ?? 0
    }
}

struct PlayerTopStats: Codable, Sendable {
    let matchCount: Int
    let matchWinCount: Int
    let roundCount: Int
    let roundWinCount: Int

    enum CodingKeys: String, CodingKey {
        case matchCount = "match_count"
        case matchWinCount = "match_win_count"
        case roundCount = "round_count"
        case roundWinCount = "round_win_count"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        matchCount = try c.decodeIfPresent(Int.self, forKey: .matchCount) ?? 0
        matchWinCount = try c.decodeIfPresent(Int.self, forKey: .matchWinCount) ?? 0
        roundCount = try c.decodeIfPresent(Int.self, forKey: .roundCount) ?? 0
        roundWinCount = try c.decodeIfPresent(Int.self, forKey: .roundWinCount) ?? 0
    }
}

struct PlayerStats: Codable, Sendable {
    let acs: Double?
    let adr: Double?
    let kd: Double?
    let kda: Double?
    let kast: Double?
    let kills: Int
    let deaths: Int
    let assists: Int
    let maxKills: Int

    enum CodingKeys: String, CodingKey {
        case acs
        case adr
        case kd
        case kda
        case kast
        case kills
        case deaths
        case assists
        case maxKills = "max_kills"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        acs = try c.decodeIfPresent(Double.self, forKey: .acs)
        adr = try c.decodeIfPresent(Double.self, forKey: .adr)
        kd = try c.decodeIfPresent(Double.self, forKey: .kd)
        kda = try c.decodeIfPresent(Double.self, forKey: .kda)
        kast = try c.decodeIfPresent(Double.self, forKey: .kast)
        kills = try c.decodeIfPresent(Int.self, forKey: .kills) ?? 0
        deaths = try c.decodeIfPresent(Int.self, forKey: .deaths) ?? 0
        assists = try c.decodeIfPresent(Int.self, forKey: .assists) ?? 0
        maxKills = try c.decodeIfPresent(Int.self, forKey: .maxKills) ?? 0
    }
}

struct PlayerStatsRequest: Encodable, Sendable {
    let platform: String
    let playerId: String
    let tournamentIds: [String]

    enum CodingKeys: String, CodingKey {
        case platform
        case playerId = "player_id"
        case tournamentIds = "tournament_id"
    }
}

struct PlayerCareerStats: Codable, Sendable, Equatable {
    let matchCount: Int
    let matchWinCount: Int
    let roundCount: Int
    let roundWinCount: Int
    let kills: Int
    let deaths: Int
    let assists: Int
    let maxKills: Int
    let acs: Double?
    let adr: Double?
    let kd: Double?
    let kda: Double?
    let kast: Double?
}

struct PlayerHeroStat: Codable, Sendable, Equatable {
    let hero: HeroInfo?
    let rounds: Int
    let acs: Double?
    let kills: Int
    let deaths: Int
    let assists: Int
    let adr: Double?

    enum CodingKeys: String, CodingKey {
        case hero
        case rounds = "round_num"
        case acs
        case kills
        case deaths
        case assists
        case adr
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        hero = try c.decodeIfPresent(HeroInfo.self, forKey: .hero)
        rounds = try c.decodeIfPresent(Int.self, forKey: .rounds) ?? 0
        acs = try c.decodeIfPresent(Double.self, forKey: .acs)
        kills = try c.decodeIfPresent(Int.self, forKey: .kills) ?? 0
        deaths = try c.decodeIfPresent(Int.self, forKey: .deaths) ?? 0
        assists = try c.decodeIfPresent(Int.self, forKey: .assists) ?? 0
        adr = try c.decodeIfPresent(Double.self, forKey: .adr)
    }
}

struct PlayerHeroData: Codable, Sendable, Equatable {
    let heroes: [PlayerHeroStat]

    enum CodingKeys: String, CodingKey {
        case heroes = "hero_list"
    }

    init(heroes: [PlayerHeroStat] = []) {
        self.heroes = heroes
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        heroes = try c.decodeIfPresent([PlayerHeroStat].self, forKey: .heroes) ?? []
    }
}

struct PlayerCareerRequest: Encodable, Sendable {
    let gameId: String
    let platform: String
    let playerId: String
    let page: Int
    let pageSize: Int

    enum CodingKeys: String, CodingKey {
        case gameId = "game_id"
        case platform
        case playerId = "player_id"
        case page
        case pageSize = "page_size"
    }
}
