import Foundation

/// 内存缓存：TTL + 按 key 单飞（同一 key 同时只有一个在途请求），超上限时淘汰最早条目。
actor TtlCache<Key: Hashable & Sendable, Value: Sendable> {
    static var maxEntries: Int { 32 }

    private struct Entry {
        let value: Value
        let fetchedAt: Int64
        let ttl: Int64

        func isValid(now: Int64) -> Bool {
            now - fetchedAt < ttl
        }
    }

    private let defaultTtlMillis: Int64
    private let clock: @Sendable () -> Int64
    private var entries: [Key: Entry] = [:]
    private var inflight: [Key: Task<Value, Error>] = [:]

    init(ttlMillis: Int64, now: @escaping @Sendable () -> Int64 = nowMillis) {
        self.defaultTtlMillis = ttlMillis
        self.clock = now
    }

    func get(
        key: Key,
        force: Bool,
        ttl: (@Sendable (Value) -> Int64)? = nil,
        fetch: @escaping @Sendable () async throws -> Value
    ) async throws -> Value {
        if !force, let cached = entries[key], cached.isValid(now: clock()) {
            return cached.value
        }
        if !force, let existing = inflight[key] {
            return try await existing.value
        }
        let task = Task<Value, Error> {
            try await fetch()
        }
        inflight[key] = task
        do {
            let value = try await task.value
            inflight[key] = nil
            let resolvedTtl = ttl?(value) ?? defaultTtlMillis
            put(key: key, value: value, ttl: resolvedTtl)
            return value
        } catch {
            inflight[key] = nil
            throw error
        }
    }

    func peek(key: Key) -> Value? {
        guard let cached = entries[key], cached.isValid(now: clock()) else {
            return nil
        }
        return cached.value
    }

    func put(key: Key, value: Value, ttl: Int64? = nil) {
        entries[key] = Entry(value: value, fetchedAt: clock(), ttl: ttl ?? defaultTtlMillis)
        if entries.count > Self.maxEntries {
            let overflow = entries.count - Self.maxEntries
            let victims = entries.sorted { $0.value.fetchedAt < $1.value.fetchedAt }.prefix(overflow)
            for (victimKey, _) in victims {
                entries.removeValue(forKey: victimKey)
            }
        }
    }
}

/// 赛事列表 → 过滤元数据（系列赛归主系列优先、缺省用子系列；赛区转大区桶）
func buildTournamentFilterMeta(_ items: [TournamentItem]) -> [String: TournamentFilterMeta] {
    var map: [String: TournamentFilterMeta] = [:]
    for item in items {
        let rawSeriesId = (item.series ?? item.secondSeries)?.id.trimmingCharacters(in: .whitespaces)
        let seriesId = (rawSeriesId?.isEmpty == false) ? rawSeriesId : nil
        let zone = tournamentZoneBucket(item.zoneName)
        if seriesId == nil && zone == nil { continue }
        map[item.id] = TournamentFilterMeta(seriesId: seriesId, zone: zone)
    }
    return map
}

/// 数据仓库：内存 TTL 缓存 + 单飞 + 磁盘快照兜底
final class MatchRepository: Sendable {
    static let hourMillis: Int64 = 3_600_000
    static let dayMillis: Int64 = 24 * hourMillis
    static let windowTtl: Int64 = 5 * 60_000
    static let detailTtl: Int64 = 15 * 60_000
    static let finishedTtl: Int64 = 7 * dayMillis
    static let tournamentTtl: Int64 = 6 * hourMillis
    static let longTtl: Int64 = 12 * hourMillis
    static let statsTtl: Int64 = 3 * hourMillis
    static let snapshotTtl: Int64 = 24 * hourMillis

    private static let pageSize = 100
    private static let maxPages = 3
    private static let tournamentPageSize = 500
    private static let rewardPageSize = 50
    private static let maxRewardPages = 10
    private static let sortAsc = 1
    private static let sortDesc = 2

    private struct WindowKey: Hashable, Sendable {
        let start: Int64
        let end: Int64
    }

    private struct IntegralKey: Hashable, Sendable {
        let tournamentId: String
        let stageId: String
    }

    struct HomeWarmData: Sendable {
        let date: String
        let items: [MatchItem]
        let alreadyFiltered: Bool
    }

    private let api: HaojiaoApi
    private let store: SnapshotStore
    private let teamLogos: TeamLogoStore?

    private let windowCache = TtlCache<WindowKey, [MatchItem]>(ttlMillis: windowTtl)
    private let pageCache = TtlCache<Int, MatchListData>(ttlMillis: windowTtl)
    private let tournamentMatchesCache = TtlCache<String, [MatchItem]>(ttlMillis: windowTtl)
    private let tournamentStagesCache = TtlCache<String, [TournamentStage]>(ttlMillis: tournamentTtl)
    private let tournamentIntegralCache = TtlCache<IntegralKey, [IntegralGroup]>(ttlMillis: tournamentTtl)
    private let detailCache = TtlCache<String, MatchItem>(ttlMillis: detailTtl)
    private let roundCache = TtlCache<String, RoundData>(ttlMillis: detailTtl)
    private let fightCache = TtlCache<String, FightHistoryData>(ttlMillis: detailTtl)
    private let mapForesightCache = TtlCache<String, [MapRecord]>(ttlMillis: detailTtl)
    private let teamBaseCache = TtlCache<String, TeamBase>(ttlMillis: longTtl)
    private let teamRosterCache = TtlCache<String, TeamRoster>(ttlMillis: longTtl)
    private let teamStatsCache = TtlCache<String, TeamStats>(ttlMillis: statsTtl)
    private let teamRecordCache = TtlCache<String, TeamRecord>(ttlMillis: longTtl)
    private let teamRewardsCache = TtlCache<String, [TeamReward]>(ttlMillis: longTtl)
    private let playerBaseCache = TtlCache<String, PlayerBase>(ttlMillis: longTtl)
    private let playerAchievementsCache = TtlCache<String, [PlayerAchievement]>(ttlMillis: longTtl)
    private let playerCareerCache = TtlCache<String, [PlayerCareer]>(ttlMillis: longTtl)
    private let playerCareerStatsCache = TtlCache<String, PlayerCareerStats>(ttlMillis: statsTtl)
    private let playerHeroCache = TtlCache<String, PlayerHeroData>(ttlMillis: statsTtl)
    private let gameMapCache = TtlCache<String, Set<String>>(ttlMillis: dayMillis)
    private let tournamentListCache = TtlCache<String, [TournamentItem]>(ttlMillis: tournamentTtl)
    private let filterMetaCache = TtlCache<String, [String: TournamentFilterMeta]>(ttlMillis: dayMillis)

    private actor WarmMemory {
        var homeWarm: HomeWarmData?
        var filterMeta: [String: TournamentFilterMeta]?

        func setHomeWarm(_ data: HomeWarmData) { homeWarm = data }
        func getHomeWarm(day: String) -> HomeWarmData? {
            homeWarm?.date == day ? homeWarm : nil
        }
        func setFilterMeta(_ meta: [String: TournamentFilterMeta]) { filterMeta = meta }
        func getFilterMeta() -> [String: TournamentFilterMeta]? { filterMeta }
    }

    private let warmMemory = WarmMemory()

    init(api: HaojiaoApi, store: SnapshotStore, teamLogos: TeamLogoStore? = nil) {
        self.api = api
        self.store = store
        self.teamLogos = teamLogos
    }

    /// 拉取 [startTime, endTime) 时间窗内的比赛（升序）
    func schedule(startTime: Int64, endTime: Int64, force: Bool = false) async throws -> [MatchItem] {
        // 后台异步刷新虎扑队徽映射（节流且不阻塞主赛程请求）
        if let teamLogos = self.teamLogos {
            Task.detached(priority: .utility) {
                await teamLogos.refresh()
            }
        }
        return try await windowCache.get(key: WindowKey(start: startTime, end: endTime), force: force) { [self] in
            try await self.fetchPages(startTime: startTime, endTime: endTime)
        }
    }

    /// 比赛详情：已结束的比赛缓存一周并落盘
    func matchDetail(matchId: String, force: Bool = false) async throws -> MatchItem {
        if !force {
            if let mem = await detailCache.peek(key: matchId) {
                return mem
            }
            if let disk = await store.loadCachedJson(key: "match_detail/\(matchId)", maxAgeMillis: Self.finishedTtl) {
                let remaining = disk.savedAt + Self.finishedTtl - nowMillis()
                if remaining > 0, let decoded = try? JSONDecoder().decode(MatchItem.self, from: disk.data) {
                    await detailCache.put(key: matchId, value: decoded, ttl: remaining)
                    return decoded
                }
            }
        }
        return try await detailCache.get(
            key: matchId,
            force: force,
            ttl: { $0.status == MatchStatus.finished ? Self.finishedTtl : Self.detailTtl }
        ) { [self] in
            let item = try await self.api.battleDetail(matchId: matchId)
            if item.status == MatchStatus.finished, let data = try? JSONEncoder().encode(item) {
                await self.store.saveCachedJson(key: "match_detail/\(matchId)", data: data)
            }
            return item
        }
    }

    /// 逐回合地图明细
    func matchRound(matchId: String, force: Bool = false) async throws -> RoundData {
        try await roundCache.get(key: matchId, force: force) { [self] in
            try await self.api.roundData(matchId: matchId)
        }
    }

    func cacheFinishedRound(matchId: String, round: RoundData) async {
        if !round.list.isEmpty {
            await roundCache.put(key: matchId, value: round, ttl: Self.finishedTtl)
        }
    }

    /// 前瞻 · 历史交手记录
    func fightHistory(matchId: String, force: Bool = false) async throws -> FightHistoryData {
        try await fightCache.get(key: matchId, force: force) { [self] in
            try await self.api.fightHistory(matchId: matchId)
        }
    }

    /// 前瞻 · 地图胜率（过滤为当前竞技图池）
    func mapForesight(matchId: String, force: Bool = false) async throws -> [MapRecord] {
        try await mapForesightCache.get(key: matchId, force: force) { [self] in
            let records = try await self.api.mapForesight(matchId: matchId)
            let rotation = try? await self.rotationMapIds(force: force)
            if let rotation {
                return records.filter { rotation.contains($0.id) }
            }
            return records.filter(\.hasData)
        }
    }

    private func rotationMapIds(force: Bool) async throws -> Set<String> {
        try await gameMapCache.get(key: "game_maps", force: force) { [self] in
            let maps = try await self.api.valorantMaps()
            return Set(maps.filter { $0.status == 1 }.map(\.id))
        }
    }

    /// 全部赛事（按页补齐）
    func tournamentList(force: Bool = false) async throws -> [TournamentItem] {
        if !force {
            if let mem = await tournamentListCache.peek(key: "all") {
                return mem
            }
            if let disk = await store.loadCachedJson(key: "tournament_list/all", maxAgeMillis: Self.tournamentTtl) {
                let remaining = disk.savedAt + Self.tournamentTtl - nowMillis()
                if remaining > 0, let decoded = try? JSONDecoder().decode([TournamentItem].self, from: disk.data) {
                    await tournamentListCache.put(key: "all", value: decoded, ttl: remaining)
                    return decoded
                }
            }
        }
        return try await tournamentListCache.get(key: "all", force: force) { [self] in
            let items = try await self.fetchTournaments()
            if let data = try? JSONEncoder().encode(items) {
                await self.store.saveCachedJson(key: "tournament_list/all", data: data)
            }
            return items
        }
    }

    /// 赛事过滤元数据（系列赛 + 赛区桶）
    func tournamentFilterMeta(force: Bool = false) async throws -> [String: TournamentFilterMeta] {
        do {
            let meta = try await filterMetaCache.get(key: "meta", force: force) { [self] in
                let list = try await self.tournamentList(force: force)
                let built = buildTournamentFilterMeta(list)
                await self.store.saveFilterMeta(built)
                return built
            }
            await warmMemory.setFilterMeta(meta)
            return meta
        } catch is CancellationError {
            throw CancellationError()
        } catch {
            if let fallback = await store.loadFilterMeta() {
                await warmMemory.setFilterMeta(fallback)
                return fallback
            }
            throw error
        }
    }

    func cachedFilterMeta() async -> [String: TournamentFilterMeta]? {
        if let mem = await warmMemory.getFilterMeta() {
            return mem
        }
        if let disk = await store.loadFilterMeta() {
            await warmMemory.setFilterMeta(disk)
            return disk
        }
        return nil
    }

    // MARK: - 快照

    func saveScheduleSnapshot(items: [MatchItem], coveredStart: Int64, coveredEnd: Int64) async {
        await store.saveSchedule(items: items, coveredStart: coveredStart, coveredEnd: coveredEnd)
    }

    func cachedSchedule(startTime: Int64, endTime: Int64) async -> [MatchItem] {
        guard let snap = await store.loadSchedule() else { return [] }
        guard nowMillis() - snap.fetchedAt <= Self.snapshotTtl else { return [] }
        guard startTime >= snap.coveredStart && endTime <= snap.coveredEnd else { return [] }
        return snap.items
            .filter { $0.startTime >= startTime && $0.startTime < endTime }
            .sorted { $0.startTime < $1.startTime }
    }

    func loadHomeWarm(day: String, startTime: Int64, endTime: Int64) async -> HomeWarmData? {
        if let mem = await warmMemory.getHomeWarm(day: day) {
            return mem
        }
        if let snap = await store.loadHome(), snap.date == day {
            let warm = HomeWarmData(date: day, items: snap.items, alreadyFiltered: true)
            await warmMemory.setHomeWarm(warm)
            return warm
        }
        let fallback = await cachedSchedule(startTime: startTime, endTime: endTime)
        if !fallback.isEmpty {
            let warm = HomeWarmData(date: day, items: fallback, alreadyFiltered: false)
            await warmMemory.setHomeWarm(warm)
            return warm
        }
        return nil
    }

    func saveHomeSnapshot(items: [MatchItem], day: String) async {
        await store.saveHome(items: items, date: day)
    }

    func saveHomeMemory(items: [MatchItem], day: String) async {
        await warmMemory.setHomeWarm(HomeWarmData(date: day, items: items, alreadyFiltered: false))
    }

    // MARK: - 分页拉取

    private func fetchPages(startTime: Int64, endTime: Int64) async throws -> [MatchItem] {
        var all: [MatchItem] = []
        var page = 1
        var count = Int.max
        while page <= Self.maxPages && all.count < count {
            let data = try await api.matchList(
                MatchListRequest(
                    gameId: HaojiaoApi.gameId,
                    page: page,
                    pageSize: Self.pageSize,
                    platform: "web",
                    matchStatus: [MatchStatus.scheduled, MatchStatus.live, MatchStatus.finished],
                    sortByStartTime: Self.sortAsc,
                    startTime: startTime,
                    endTime: endTime,
                    tournamentId: nil
                )
            )
            count = data.count
            all.append(contentsOf: data.list)
            if data.list.isEmpty { break }
            page += 1
        }
        var seen = Set<String>()
        return all
            .filter { seen.insert($0.id).inserted }
            .sorted { $0.startTime < $1.startTime }
    }

    private func fetchTournaments() async throws -> [TournamentItem] {
        var all: [TournamentItem] = []
        var page = 1
        var count = Int.max
        while page <= Self.maxPages && all.count < count {
            let data = try await api.tournamentList(
                TournamentListRequest(
                    gameId: HaojiaoApi.gameId,
                    page: page,
                    pageSize: Self.tournamentPageSize,
                    seriesId: nil,
                    startTimeSort: "asc"
                )
            )
            count = data.count
            all.append(contentsOf: data.list)
            if data.list.isEmpty { break }
            page += 1
        }
        var seen = Set<String>()
        return all.filter { seen.insert($0.id).inserted }
    }

    // MARK: - 赛事详情 / 战队 / 选手

    /// 整站比赛分页（按开始时间倒序，供战队赛程页回溯）
    func recentMatchesPage(_ page: Int, force: Bool = false) async throws -> MatchListData {
        try await pageCache.get(key: page, force: force) {
            try await self.api.matchList(
                MatchListRequest(
                    gameId: HaojiaoApi.gameId,
                    page: page,
                    pageSize: Self.pageSize,
                    platform: "web",
                    matchStatus: [MatchStatus.scheduled, MatchStatus.live, MatchStatus.finished],
                    sortByStartTime: Self.sortDesc,
                    startTime: nil,
                    endTime: nil,
                    tournamentId: nil
                )
            )
        }
    }

    /// 某赛事的全部比赛（升序）
    func tournamentMatches(tournamentId: String, force: Bool = false) async throws -> [MatchItem] {
        try await tournamentMatchesCache.get(key: tournamentId, force: force) {
            try await self.fetchTournamentPages(tournamentId: tournamentId)
        }
    }

    /// 赛事阶段与分组
    func tournamentStages(tournamentId: String, force: Bool = false) async throws -> [TournamentStage] {
        try await tournamentStagesCache.get(key: tournamentId, force: force) {
            try await self.api.tournamentStages(tournamentId: tournamentId)
        }
    }

    /// 阶段积分榜
    func tournamentIntegral(tournamentId: String, stageId: String, force: Bool = false) async throws -> [IntegralGroup] {
        try await tournamentIntegralCache.get(
            key: IntegralKey(tournamentId: tournamentId, stageId: stageId),
            force: force
        ) {
            try await self.api.tournamentIntegral(tournamentId: tournamentId, stageId: stageId)
        }
    }

    func teamBase(teamId: String, force: Bool = false) async throws -> TeamBase {
        try await teamBaseCache.get(key: teamId, force: force) {
            try await self.api.teamBase(teamId: teamId)
        }
    }

    func teamRoster(teamId: String, force: Bool = false) async throws -> TeamRoster {
        try await teamRosterCache.get(key: teamId, force: force) {
            try await self.api.teamRoster(teamId: teamId)
        }
    }

    func teamStats(teamId: String, force: Bool = false) async throws -> TeamStats {
        try await teamStatsCache.get(key: teamId, force: force) {
            try await self.api.teamStats(teamId: teamId)
        }
    }

    func teamRecord(teamId: String, force: Bool = false) async throws -> TeamRecord {
        try await teamRecordCache.get(key: teamId, force: force) {
            try await self.api.teamRecord(teamId: teamId)
        }
    }

    func teamRewards(teamId: String, force: Bool = false) async throws -> [TeamReward] {
        try await teamRewardsCache.get(key: teamId, force: force) {
            try await self.fetchRewards(teamId: teamId)
        }
    }

    func playerBase(playerId: String, force: Bool = false) async throws -> PlayerBase {
        try await playerBaseCache.get(key: playerId, force: force) {
            try await self.api.playerBase(playerId: playerId)
        }
    }

    func playerAchievements(playerId: String, force: Bool = false) async throws -> [PlayerAchievement] {
        try await playerAchievementsCache.get(key: playerId, force: force) {
            let data = try await self.api.playerAchievements(playerId: playerId)
            return data.list.sorted { ($0.date ?? "") > ($1.date ?? "") }
        }
    }

    func playerCareerStats(playerId: String, force: Bool = false) async throws -> PlayerCareerStats {
        try await playerCareerStatsCache.get(key: playerId, force: force) {
            let achievements = try await self.playerAchievements(playerId: playerId, force: force)
            var seenIds = Set<String>()
            let sTournamentIds = achievements
                .compactMap(\.tournament)
                .filter { $0.level == "S" && !$0.id.isEmpty }
                .map(\.id)
                .filter { seenIds.insert($0).inserted }
            let totals = try await self.api.playerTopStats(playerId: playerId)
            let stats: PlayerStats?
            if sTournamentIds.isEmpty {
                stats = nil
            } else {
                stats = try? await self.api.playerStats(playerId: playerId, tournamentIds: sTournamentIds)
            }
            return PlayerCareerStats(
                matchCount: totals.matchCount,
                matchWinCount: totals.matchWinCount,
                roundCount: totals.roundCount,
                roundWinCount: totals.roundWinCount,
                kills: stats?.kills ?? 0,
                deaths: stats?.deaths ?? 0,
                assists: stats?.assists ?? 0,
                maxKills: stats?.maxKills ?? 0,
                acs: stats?.acs,
                adr: stats?.adr,
                kd: stats?.kd,
                kda: stats?.kda,
                kast: stats?.kast
            )
        }
    }

    func playerHeroStats(playerId: String, force: Bool = false) async throws -> PlayerHeroData {
        try await playerHeroCache.get(key: playerId, force: force) {
            let data = try await self.api.playerHeroData(playerId: playerId)
            return PlayerHeroData(heroes: data.heroes.sorted { $0.rounds > $1.rounds })
        }
    }

    func playerCareer(playerId: String, force: Bool = false) async throws -> [PlayerCareer] {
        try await playerCareerCache.get(key: playerId, force: force) {
            let list = try await self.api.playerCareer(playerId: playerId)
            return list
                .filter { $0.careerType == 1 }
                .sorted { ($0.startDate ?? "") > ($1.startDate ?? "") }
        }
    }

    private func fetchTournamentPages(tournamentId: String) async throws -> [MatchItem] {
        var all: [MatchItem] = []
        var page = 1
        var count = Int.max
        while page <= Self.maxPages && all.count < count {
            let data = try await api.matchList(
                MatchListRequest(
                    gameId: HaojiaoApi.gameId,
                    page: page,
                    pageSize: Self.pageSize,
                    platform: "web",
                    matchStatus: [MatchStatus.scheduled, MatchStatus.live, MatchStatus.finished],
                    sortByStartTime: Self.sortAsc,
                    startTime: nil,
                    endTime: nil,
                    tournamentId: tournamentId
                )
            )
            count = data.count
            all.append(contentsOf: data.list)
            if data.list.isEmpty { break }
            page += 1
        }
        var seen = Set<String>()
        return all
            .filter { seen.insert($0.id).inserted }
            .sorted { $0.startTime < $1.startTime }
    }

    private func fetchRewards(teamId: String) async throws -> [TeamReward] {
        var all: [TeamReward] = []
        var page = 1
        var count = Int.max
        while page <= Self.maxRewardPages && all.count < count {
            let data = try await api.teamRewards(teamId: teamId, page: page, pageSize: Self.rewardPageSize)
            count = data.count
            all.append(contentsOf: data.list)
            if data.list.isEmpty { break }
            page += 1
        }
        var seen = Set<String>()
        return all
            .filter { !$0.id.isEmpty && seen.insert($0.id).inserted }
            .sorted { $0.rewardTime > $1.rewardTime }
    }
}
