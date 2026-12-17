import Foundation
import XCTest
@testable import Valo

final class ValoDataTests: XCTestCase {
    // MARK: - Crypto

    func testSha1HexMatchesStandardVector() {
        XCTAssertEqual(sha1Hex("abc"), "a9993e364706816aba3e25717850c26c9cd0d89d")
        XCTAssertEqual(sha1Hex(""), "da39a3ee5e6b4b0d3255bfef95601890afd80709")
    }

    // MARK: - FilterBySchedule

    private func makeMatch(_ id: String, tournamentId: String? = nil, level: String? = nil) -> MatchItem {
        MatchItem(
            id: id,
            tournament: tournamentId.map { TournamentInfo(id: $0) },
            level: level
        )
    }

    private let sampleMeta: [String: TournamentFilterMeta] = [
        "t-gc": TournamentFilterMeta(seriesId: "s-gc", zone: TournamentZones.china),
        "t-vct": TournamentFilterMeta(seriesId: "s-vct", zone: TournamentZones.global),
        "t-emea": TournamentFilterMeta(seriesId: nil, zone: TournamentZones.emea),
    ]

    func testHiddenSeriesFiltersMatches() {
        let items = [makeMatch("m1", tournamentId: "t-gc"), makeMatch("m2", tournamentId: "t-vct")]
        let settings = ScheduleFilterSettings(hiddenSeries: ["s-gc"])
        XCTAssertEqual(filterBySchedule(items, meta: sampleMeta, settings: settings).map(\.id), ["m2"])
    }

    func testUnclassifiedMatchesAlwaysPass() {
        let items = [
            makeMatch("m1"),
            makeMatch("m2", tournamentId: "t-unknown"),
            makeMatch("m3", tournamentId: "t-gc"),
        ]
        let settings = ScheduleFilterSettings(
            hiddenSeries: ["s-gc"],
            zones: [TournamentZones.pacific],
            levels: ["S"]
        )
        XCTAssertEqual(filterBySchedule(items, meta: sampleMeta, settings: settings).map(\.id), ["m1", "m2"])
    }

    func testEmptySettingsDoesNotFilter() {
        let items = [makeMatch("m1", tournamentId: "t-gc"), makeMatch("m2")]
        XCTAssertEqual(filterBySchedule(items, meta: sampleMeta, settings: ScheduleFilterSettings()), items)
    }

    func testZonesUnion() {
        let items = [
            makeMatch("m1", tournamentId: "t-gc"),
            makeMatch("m2", tournamentId: "t-vct"),
            makeMatch("m3", tournamentId: "t-emea"),
            makeMatch("m4", tournamentId: "t-unknown"),
        ]
        let settings = ScheduleFilterSettings(zones: [TournamentZones.china, TournamentZones.emea])
        XCTAssertEqual(filterBySchedule(items, meta: sampleMeta, settings: settings).map(\.id), ["m1", "m3", "m4"])
    }

    func testLevelsUnionAndNilPasses() {
        let items = [
            makeMatch("m1", tournamentId: "t-gc", level: "S"),
            makeMatch("m2", tournamentId: "t-gc", level: "B"),
            makeMatch("m3", tournamentId: "t-gc", level: nil),
        ]
        let settings = ScheduleFilterSettings(levels: ["S", "A"])
        XCTAssertEqual(filterBySchedule(items, meta: sampleMeta, settings: settings).map(\.id), ["m1", "m3"])
    }

    func testDimensionsIntersection() {
        let items = [
            makeMatch("m1", tournamentId: "t-gc", level: "S"),
            makeMatch("m2", tournamentId: "t-gc", level: "B"),
            makeMatch("m3", tournamentId: "t-vct", level: "S"),
            makeMatch("m4", tournamentId: "t-unknown", level: "B"),
        ]
        let settings = ScheduleFilterSettings(
            hiddenSeries: ["s-gc"],
            zones: [TournamentZones.global],
            levels: ["S"]
        )
        XCTAssertEqual(filterBySchedule(items, meta: sampleMeta, settings: settings).map(\.id), ["m3"])
    }

    // MARK: - FormatFixed

    func testFormatFixed() {
        XCTAssertEqual(formatFixed(0.0, decimals: 2), "0.00")
        XCTAssertEqual(formatFixed(0.29, decimals: 2), "0.29")
        XCTAssertEqual(formatFixed(1.5, decimals: 2), "1.50")
        XCTAssertEqual(formatFixed(-0.006, decimals: 2), "-0.01")
        XCTAssertEqual(formatFixed(-0.001, decimals: 2), "0.00")
        XCTAssertEqual(formatFixed(12.4, decimals: 0), "12")
        XCTAssertEqual(formatFixed(0.0001, decimals: 4), "0.0001")
        XCTAssertEqual(formatFixed(Double.nan, decimals: 2), "NaN")
        XCTAssertEqual(formatFixed(Double.infinity, decimals: 2), "Infinity")
        XCTAssertEqual(formatFixed(-Double.infinity, decimals: 2), "-Infinity")
    }

    // MARK: - Version comparison

    func testIsNewerVersion() {
        XCTAssertTrue(isNewerVersion(current: "1.0.4", candidate: "1.0.5"))
        XCTAssertTrue(isNewerVersion(current: "1.0.4", candidate: "v1.1.0"))
        XCTAssertFalse(isNewerVersion(current: "1.0.4", candidate: "1.0.4"))
        XCTAssertFalse(isNewerVersion(current: "1.0.4", candidate: "1.0.3"))
    }

    // MARK: - TeamSide

    func testTeamSide() {
        let t1 = Participant(id: "t1", nameMain: "Edward Gaming", nameShort: "EDG", icon: "/a.png")
        let t2 = Participant(id: "t2", nameMain: "Trace Esports", nameShort: "TE", icon: "/b.png")
        let v = VersusInfo(mainCamp: [t1], guestCamp: [t2])

        XCTAssertEqual(teamSide(versus: v, team: Participant(id: "t1")), 1)
        XCTAssertEqual(teamSide(versus: v, team: Participant(id: "t2")), 2)
        XCTAssertEqual(teamSide(versus: v, team: Participant(icon: "/b.png")), 2)
        XCTAssertEqual(teamSide(versus: v, team: Participant(nameMain: "edg")), 1)
        XCTAssertEqual(teamSide(versus: v, team: Participant(nameShort: "TRACE ESPORTS")), 2)
        XCTAssertEqual(teamSide(versus: v, team: Participant(id: "t3", nameMain: "Other")), 0)
        XCTAssertEqual(teamSide(versus: nil, team: t1), 0)
    }

    // MARK: - TournamentZoneBucket

    func testTournamentZoneBucket() {
        XCTAssertEqual(tournamentZoneBucket("全球"), TournamentZones.global)
        XCTAssertEqual(tournamentZoneBucket("中国港台"), TournamentZones.pacific)
        XCTAssertEqual(tournamentZoneBucket("CN赛区"), TournamentZones.china)
        XCTAssertEqual(tournamentZoneBucket("EMEA赛区"), TournamentZones.emea)
        XCTAssertEqual(tournamentZoneBucket("巴西"), TournamentZones.americas)
        XCTAssertNil(tournamentZoneBucket("未知赛区"))
    }

    // MARK: - TeamLogoStore

    func testNormalizeTeamName() {
        XCTAssertEqual(TeamLogoStore.normalizeTeamName("100 Thieves"), "100thieves")
        XCTAssertEqual(TeamLogoStore.normalizeTeamName("Gen.G Esports"), "gengesports")
        XCTAssertEqual(TeamLogoStore.normalizeTeamName(" 广州花都BLG "), "广州花都blg")
        XCTAssertEqual(TeamLogoStore.normalizeTeamName("Leviatán"), "leviatan")
        XCTAssertEqual(TeamLogoStore.normalizeTeamName("Leviata\u{0301}n"), "leviatan")
        XCTAssertNil(TeamLogoStore.normalizeTeamName("   "))
        XCTAssertNil(TeamLogoStore.normalizeTeamName(nil))
    }

    func testSeedCatalogMatchesAliases() {
        let dir = FileManager.default.temporaryDirectory
            .appendingPathComponent("valo-team-logos-\(UUID().uuidString)", isDirectory: true)
        defer { try? FileManager.default.removeItem(at: dir) }
        let store = TeamLogoStore(baseDirectory: dir)

        let edg = store.logo(names: ["EDG"])
        XCTAssertNotNil(edg)
        XCTAssertTrue(edg?.hasPrefix("https://") == true)
        XCTAssertEqual(edg, store.logo(names: ["EDWard Gaming"]))
        XCTAssertEqual(edg, store.logo(names: [nil, "未知队伍", "EDWard Gaming"]))
        XCTAssertEqual(store.logo(names: ["NV"]), store.logo(names: ["ENVY"]))
        XCTAssertEqual(store.logo(names: ["100T"]), store.logo(names: ["100 Thieves"]))
        XCTAssertEqual(store.logo(names: ["LEV"]), store.logo(names: ["Leviatán"]))
        XCTAssertEqual(store.logo(names: ["LEV"]), store.logo(names: ["Leviatan"]))
        XCTAssertNil(store.logo(names: ["不存在的队伍"]))
    }

    func testParseHupuLogosAndSkipsPlaceholders() {
        let json = """
        {"result":{"dayGameData":[{"matchData":[{"againstInfo":{"memberInfos":[
          {"memberName":"EDG","memberLogo":"https://i1.hoopchina.com.cn/edg.png"},
          {"memberName":"待定","memberLogo":"https://i1.hoopchina.com.cn/tbd.png"},
          {"memberName":"TBD","memberLogo":"https://i1.hoopchina.com.cn/tbd2.png"},
          {"memberName":"NOVA","memberLogo":null},
          {"memberName":null,"memberLogo":"https://i1.hoopchina.com.cn/none.png"},
          {"memberName":"KBG","memberLogo":"/relative.png"}
        ]}}]}]}}
        """
        XCTAssertEqual(
            TeamLogoStore.parseLogos(from: Data(json.utf8)),
            ["edg": "https://i1.hoopchina.com.cn/edg.png"]
        )
    }

    func testPersistedEntriesLoadLazilyAndMergeWithSeed() async throws {
        let dir = FileManager.default.temporaryDirectory
            .appendingPathComponent("valo-team-logos-\(UUID().uuidString)", isDirectory: true)
        defer { try? FileManager.default.removeItem(at: dir) }
        try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)

        let stored = """
        {"logos":{"newteam":"https://i1.hoopchina.com.cn/new.png","edg":"https://i1.hoopchina.com.cn/edg2.png"},"lastFetchAt":900}
        """
        try Data(stored.utf8).write(to: dir.appendingPathComponent("team_logos.json"))

        let store = TeamLogoStore(baseDirectory: dir)
        // 构造阶段不阻塞主线程读盘，loadIfNeeded 后才载入磁盘增量映射
        XCTAssertNil(store.logo(names: ["NewTeam"]))
        await store.loadIfNeeded()
        XCTAssertEqual(store.logo(names: ["NewTeam"]), "https://i1.hoopchina.com.cn/new.png")
        XCTAssertEqual(store.logo(names: ["EDG"]), "https://i1.hoopchina.com.cn/edg2.png")
        XCTAssertNotNil(store.logo(names: ["100T"]))
    }

    func testPersistWritesDynamicEntriesOnlyWithoutSeedPollution() async throws {
        let dir = FileManager.default.temporaryDirectory
            .appendingPathComponent("valo-team-logos-\(UUID().uuidString)", isDirectory: true)
        defer { try? FileManager.default.removeItem(at: dir) }

        let seedEdg = try XCTUnwrap(TeamLogoCatalog.aliases["edg"])
        let store = TeamLogoStore(baseDirectory: dir)
        let dynamic = store.applyFetched(
            [
                "newteam": "https://i1.hoopchina.com.cn/new.png",
                "edg": seedEdg,
            ],
            at: 2_000
        )
        store.persist(dynamic, lastFetchAt: 2_000)

        let data = try Data(contentsOf: dir.appendingPathComponent("team_logos.json"))
        let obj = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        let persistedLogos = try XCTUnwrap(obj["logos"] as? [String: String])
        XCTAssertEqual(persistedLogos, ["newteam": "https://i1.hoopchina.com.cn/new.png"])
        XCTAssertEqual(obj["schemaVersion"] as? Int, 1)

        let reloaded = TeamLogoStore(baseDirectory: dir)
        await reloaded.loadIfNeeded()
        XCTAssertEqual(reloaded.logo(names: ["EDG"]), seedEdg)
        XCTAssertEqual(reloaded.logo(names: ["NewTeam"]), "https://i1.hoopchina.com.cn/new.png")
    }
}
