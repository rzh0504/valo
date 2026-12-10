import Foundation
import Observation
import SwiftUI

/// 深色模式选择
enum ThemeMode: Int, CaseIterable, Identifiable, Sendable {
    case system = 0
    case light = 1
    case dark = 2

    var id: Int { rawValue }

    var label: String {
        switch self {
        case .system: return "跟随系统"
        case .light: return "浅色"
        case .dark: return "深色"
        }
    }

    var preferredColorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}

/// 赛程过滤设置：系列为屏蔽集（目录外放行），赛区/级别为白名单（空集表示不限制）
struct ScheduleFilterSettings: Equatable, Sendable {
    var hiddenSeries: Set<String>
    var zones: Set<String>
    var levels: Set<String>

    init(
        hiddenSeries: Set<String> = [],
        zones: Set<String> = [],
        levels: Set<String> = []
    ) {
        self.hiddenSeries = hiddenSeries
        self.zones = zones
        self.levels = levels
    }

    var isActive: Bool {
        !hiddenSeries.isEmpty || !zones.isEmpty || !levels.isEmpty
    }

    /// 是否偏离默认设置（默认 = 仅内置热门系列可见、赛区/级别不限制）
    var isCustomized: Bool {
        !zones.isEmpty || !levels.isEmpty || hiddenSeries != defaultHiddenSeries
    }
}

/// 赛程过滤（维度交集）：每个启用维度都需命中，维度内多选取并集；
/// 无法归类（无系列归属 / 无赛区 / 无级别）的比赛一律放行。
func filterBySchedule(
    _ items: [MatchItem],
    meta: [String: TournamentFilterMeta],
    settings: ScheduleFilterSettings
) -> [MatchItem] {
    guard settings.isActive else { return items }
    return items.filter { match in
        let info = match.tournament?.id.flatMap { meta[$0] }
        let seriesOk = info?.seriesId == nil || !settings.hiddenSeries.contains(info!.seriesId!)
        let zoneOk = settings.zones.isEmpty || info?.zone == nil || settings.zones.contains(info!.zone!)
        let levelOk = settings.levels.isEmpty || match.level == nil || settings.levels.contains(match.level!)
        return seriesOk && zoneOk && levelOk
    }
}

/// 读取屏蔽集：存储的目录批次早于当前批次时，补入之后新收录的系列。
func effectiveHiddenSeries(stored: Set<String>?, revision: Int) -> Set<String> {
    var result = stored ?? defaultHiddenSeries
    for (rev, added) in seriesAddedByRevision where rev > revision {
        result.formUnion(added)
    }
    return result
}

/// 应用设置（UserDefaults 持久化 + @Observable 响应式更新）
@MainActor
@Observable
final class SettingsStore {
    private enum Keys {
        static let themeMode = "valo.theme_mode"
        static let hiddenSeries = "valo.schedule_hidden_series"
        static let hiddenSeriesRevision = "valo.schedule_hidden_series_revision"
        static let scheduleZones = "valo.schedule_zones"
        static let scheduleLevels = "valo.schedule_levels"
    }

    private let defaults: UserDefaults

    var themeMode: ThemeMode {
        didSet {
            defaults.set(themeMode.rawValue, forKey: Keys.themeMode)
        }
    }

    var scheduleFilter: ScheduleFilterSettings

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        let rawTheme = defaults.integer(forKey: Keys.themeMode)
        self.themeMode = ThemeMode(rawValue: rawTheme) ?? .system

        let storedSeries = defaults.stringArray(forKey: Keys.hiddenSeries).map(Set.init)
        let revision = defaults.integer(forKey: Keys.hiddenSeriesRevision)
        let zones = Set(defaults.stringArray(forKey: Keys.scheduleZones) ?? [])
        let levels = Set(defaults.stringArray(forKey: Keys.scheduleLevels) ?? [])

        self.scheduleFilter = ScheduleFilterSettings(
            hiddenSeries: effectiveHiddenSeries(stored: storedSeries, revision: revision),
            zones: zones,
            levels: levels
        )
    }

    func setSeriesShown(_ id: String, shown: Bool) {
        guard !id.trimmingCharacters(in: .whitespaces).isEmpty else { return }
        var next = scheduleFilter.hiddenSeries
        if shown {
            next.remove(id)
        } else {
            next.insert(id)
        }
        scheduleFilter.hiddenSeries = next
        defaults.set(Array(next), forKey: Keys.hiddenSeries)
        defaults.set(currentSeriesRevision, forKey: Keys.hiddenSeriesRevision)
    }

    func setZoneSelected(_ zone: String, selected: Bool) {
        var next = scheduleFilter.zones
        if selected {
            next.insert(zone)
        } else {
            next.remove(zone)
        }
        scheduleFilter.zones = next
        defaults.set(Array(next), forKey: Keys.scheduleZones)
    }

    func setLevelSelected(_ level: String, selected: Bool) {
        var next = scheduleFilter.levels
        if selected {
            next.insert(level)
        } else {
            next.remove(level)
        }
        scheduleFilter.levels = next
        defaults.set(Array(next), forKey: Keys.scheduleLevels)
    }
}
