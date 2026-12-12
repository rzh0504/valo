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

    func testIsCustomized() {
        XCTAssertFalse(
            ScheduleFilterSettings(hiddenSeries: defaultHiddenSeries, zones: defaultScheduleZones).isCustomized
        )
        XCTAssertTrue(
            ScheduleFilterSettings(hiddenSeries: defaultHiddenSeries, zones: [TournamentZones.china]).isCustomized
        )
        XCTAssertTrue(
            ScheduleFilterSettings(
                hiddenSeries: defaultHiddenSeries,
                zones: defaultScheduleZones,
                levels: ["S"]
            ).isCustomized
        )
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

    // MARK: - RelativeStartLabel

    func testRelativeStartLabel() {
        let now: Int64 = 1_000_000_000_000
        XCTAssertNil(relativeStartLabel(startTime: now, now: now))
        XCTAssertNil(relativeStartLabel(startTime: now - 1, now: now))
        XCTAssertEqual(relativeStartLabel(startTime: now + 59_000, now: now), "即将开始")
        XCTAssertEqual(relativeStartLabel(startTime: now + 60_000, now: now), "1 分钟后")
        XCTAssertEqual(relativeStartLabel(startTime: now + 59 * 60_000, now: now), "59 分钟后")
        XCTAssertEqual(relativeStartLabel(startTime: now + 60 * 60_000, now: now), "1 小时后")
        XCTAssertEqual(relativeStartLabel(startTime: now + 119 * 60_000, now: now), "1 小时后")
    }

    // MARK: - GridCellCount

    func testGridCellCount() {
        func map(_ count: Int, isEnd: Bool) -> MapRoundData {
            MapRoundData(rounds: Array(repeating: RoundEntry(), count: count), isEnd: isEnd)
        }
        XCTAssertEqual(gridCellCount(map(21, isEnd: true)), 21)
        XCTAssertEqual(gridCellCount(map(13, isEnd: true)), 13)
        XCTAssertEqual(gridCellCount(map(5, isEnd: false)), 12)
        XCTAssertEqual(gridCellCount(map(12, isEnd: false)), 12)
        XCTAssertEqual(gridCellCount(map(13, isEnd: false)), 24)
        XCTAssertEqual(gridCellCount(map(0, isEnd: false)), 0)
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
}
