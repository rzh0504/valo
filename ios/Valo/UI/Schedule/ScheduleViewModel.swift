import Foundation
import Observation

struct DayGroup: Identifiable, Sendable {
    var id: String { date.isoString }
    let date: CNDate
    let isToday: Bool
    let matches: [MatchItem]
}

@MainActor
@Observable
final class ScheduleViewModel {
    static let defaultPastDays = 1
    static let futureHorizonDays = 365

    var loading: Bool = true
    var error: String? = nil
    var days: [DayGroup] = []
    var totalCount: Int = 0
    var customStart: CNDate? = nil
    var customEnd: CNDate? = nil
    var filterActive: Bool = false

    var isCustomWindow: Bool { customStart != nil }

    private let repository: MatchRepository
    private let settingsStore: SettingsStore

    private var items: [MatchItem] = []
    private var filterMeta: [String: TournamentFilterMeta] = [:]
    private var lastRequestedAt: Int64 = 0
    private var lastAppliedFilter: ScheduleFilterSettings? = nil
    private var filterReady = false
    private var started = false
    private var loadTask: Task<Void, Never>? = nil

    init(repository: MatchRepository, settingsStore: SettingsStore) {
        self.repository = repository
        self.settingsStore = settingsStore
    }

    func onAppear() {
        if !started {
            started = true
            Task { await prepareFilter() }
        } else {
            onResume()
        }
    }

    func onResume() {
        guard filterReady else { return }
        if lastAppliedFilter != settingsStore.scheduleFilter {
            onFilterSettingsChanged()
        }
        if nowMillis() - lastRequestedAt > MatchRepository.windowTtl {
            load(force: false)
        }
    }

    func onFilterSettingsChanged() {
        guard filterReady else { return }
        recompute()
    }

    func refresh() async {
        loadTask?.cancel()
        await performLoad(force: true)
    }

    func retry() {
        load(force: true)
    }

    func backToDefault() {
        guard isCustomWindow else { return }
        items = []
        customStart = nil
        customEnd = nil
        days = []
        totalCount = 0
        Task { await loadCached() }
    }

    func setCustomRange(start: CNDate, end: CNDate) {
        items = []
        customStart = start
        customEnd = end
        days = []
        totalCount = 0
        load(force: false)
    }

    private func prepareFilter() async {
        if let cachedMeta = await repository.cachedFilterMeta() {
            filterMeta = cachedMeta
            fetchFilterMetaInBackground()
        } else {
            filterMeta = (try? await repository.tournamentFilterMeta()) ?? [:]
        }
        filterReady = true
        await loadCached()
    }

    private func loadCached() async {
        lastRequestedAt = nowMillis()
        let (start, end) = currentWindow(customStart: customStart, customEnd: customEnd)
        let cached = await repository.cachedSchedule(startTime: start, endTime: end)
        if !cached.isEmpty {
            items = cached
            recompute(loading: false, error: nil)
        }
        load(force: false)
    }

    private func load(force: Bool) {
        loadTask?.cancel()
        loadTask = Task {
            await performLoad(force: force)
        }
    }

    private func performLoad(force: Bool) async {
        lastRequestedAt = nowMillis()
        fetchFilterMetaInBackground()
        let reqStart = customStart
        let reqEnd = customEnd
        let isCustom = reqStart != nil

        if days.isEmpty {
            loading = true
        }
        error = nil
        do {
            let (start, end) = currentWindow(customStart: reqStart, customEnd: reqEnd)
            let fetched = try await repository.schedule(startTime: start, endTime: end, force: force)
            try Task.checkCancellation()
            guard customStart == reqStart && customEnd == reqEnd else { return }
            items = fetched
            if !isCustom {
                await repository.saveScheduleSnapshot(items: fetched, coveredStart: start, coveredEnd: end)
            }
            recompute(loading: false, error: nil)
        } catch is CancellationError {
            return
        } catch {
            loading = false
            self.error = "网络请求失败，请下拉重试"
        }
    }

    private func fetchFilterMetaInBackground() {
        Task {
            if let latest = try? await repository.tournamentFilterMeta(), latest != filterMeta {
                filterMeta = latest
                recompute()
            }
        }
    }

    private func recompute(loading: Bool? = nil, error: String? = nil) {
        let today = todayCn()
        let currentFilter = settingsStore.scheduleFilter
        lastAppliedFilter = currentFilter
        let filtered = filterBySchedule(items, meta: filterMeta, settings: currentFilter)
        var grouped: [CNDate: [MatchItem]] = [:]
        for match in filtered {
            let d = epochToCNDate(match.startTime)
            grouped[d, default: []].append(match)
        }
        let sortedDays = grouped.keys.sorted().map { date in
            DayGroup(date: date, isToday: date == today, matches: grouped[date] ?? [])
        }

        if let loading { self.loading = loading }
        self.error = error
        self.days = sortedDays
        self.totalCount = filtered.count
        self.filterActive = settingsStore.scheduleFilter.isCustomized
        if !sortedDays.isEmpty {
            let startIdx = sortedDays.firstIndex { $0.isToday } ?? 0
            let upcoming = sortedDays.dropFirst(startIdx).flatMap(\.matches)
            ValoImageLoader.shared.prefetchMatchLogos(upcoming.isEmpty ? sortedDays.flatMap(\.matches) : upcoming)
        }
    }

    private func currentWindow(customStart: CNDate?, customEnd: CNDate?) -> (Int64, Int64) {
        if let customStart {
            let end = (customEnd ?? customStart).plusDays(1)
            return (customStart.startOfDayMillis(), end.startOfDayMillis())
        }
        let today = todayCn()
        let start = today.plusDays(-Self.defaultPastDays).startOfDayMillis()
        let end = today.plusDays(Self.futureHorizonDays + 1).startOfDayMillis()
        return (start, end)
    }
}
