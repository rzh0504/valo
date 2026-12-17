import Foundation
import Observation

@MainActor
@Observable
final class HomeViewModel {
    var loading: Bool = true
    var error: String? = nil
    var date: CNDate = todayCn()
    var live: [MatchItem] = []
    var scheduled: [MatchItem] = []
    var finished: [MatchItem] = []
    /// 当前筛选的比赛状态；nil 表示全部
    var filter: Int? = nil

    var total: Int { live.count + scheduled.count + finished.count }
    var hasMatches: Bool { total > 0 }

    private let repository: MatchRepository
    private let settingsStore: SettingsStore

    private var filterMeta: [String: TournamentFilterMeta] = [:]
    private var snapshotDisplayItems: [MatchItem]? = nil
    private var rawItems: [MatchItem]? = nil
    private var hasFreshNetworkData = false
    private var firstDataReady = false
    private var lastRequestedAt: Int64 = 0
    private var lastAppliedFilter: ScheduleFilterSettings? = nil
    private var loadTask: Task<Void, Never>? = nil
    private var started = false

    init(repository: MatchRepository, settingsStore: SettingsStore) {
        self.repository = repository
        self.settingsStore = settingsStore
    }

    func onAppear() {
        if !started {
            started = true
            startInitialLoad()
        } else {
            onResume()
        }
    }

    func onResume() {
        if filterMeta.isEmpty {
            Task { await refreshFilterMeta(force: false) }
        }
        if lastAppliedFilter != settingsStore.scheduleFilter {
            onFilterSettingsChanged()
        }
        if nowMillis() - lastRequestedAt > MatchRepository.windowTtl {
            load(force: false)
        }
    }

    func onFilterSettingsChanged() {
        if rawItems != nil {
            recompute()
            persistSnapshot()
        } else if started {
            load(force: false)
        }
    }

    func toggleFilter(_ status: Int) {
        filter = (filter == status) ? nil : status
    }

    func refresh() async {
        loadTask?.cancel()
        await performLoad(force: true)
    }

    func retry() {
        load(force: true)
    }

    private func startInitialLoad() {
        let today = todayCn()
        date = today

        // 1. 优先读快照秒开
        Task {
            let warm = await repository.loadHomeWarm(
                day: today.isoString,
                startTime: today.startOfDayMillis(),
                endTime: today.plusDays(1).startOfDayMillis()
            )
            if let warm, !hasFreshNetworkData {
                if warm.alreadyFiltered {
                    snapshotDisplayItems = warm.items
                } else {
                    rawItems = warm.items
                }
                firstDataReady = true
                recompute(date: today, loading: false, error: nil)
            }
        }

        // 2. 并发拉取过滤元数据
        Task {
            await refreshFilterMeta(force: false)
        }

        // 3. 立即发起今日赛程联网请求
        load(force: false)
    }

    private func refreshFilterMeta(force: Bool) async {
        if filterMeta.isEmpty, let cached = await repository.cachedFilterMeta(), !cached.isEmpty {
            filterMeta = cached
            if rawItems != nil {
                recompute()
                persistSnapshot()
            }
        }
        if let latest = try? await repository.tournamentFilterMeta(force: force), !latest.isEmpty, latest != filterMeta {
            filterMeta = latest
            if rawItems != nil {
                recompute()
                persistSnapshot()
            }
        }
    }

    private func load(force: Bool) {
        loadTask?.cancel()
        loadTask = Task {
            await performLoad(force: force)
        }
    }

    private func performLoad(force: Bool) async {
        lastRequestedAt = nowMillis()
        if !firstDataReady {
            loading = true
        }
        error = nil
        do {
            let today = todayCn()
            if filterMeta.isEmpty {
                await refreshFilterMeta(force: false)
            }
            let fetched = try await repository.schedule(
                startTime: today.startOfDayMillis(),
                endTime: today.plusDays(1).startOfDayMillis(),
                force: force
            )
            try Task.checkCancellation()
            rawItems = fetched
            snapshotDisplayItems = nil
            hasFreshNetworkData = true
            firstDataReady = true
            await repository.saveHomeMemory(items: fetched, day: today.isoString)
            recompute(date: today, loading: false, error: nil)
            persistSnapshot(date: today)
        } catch is CancellationError {
            return
        } catch {
            firstDataReady = true
            loading = false
            self.error = "网络请求失败，请下拉重试"
        }
    }

    private func persistSnapshot(date: CNDate? = nil) {
        guard let rawItems, !filterMeta.isEmpty else { return }
        let targetDate = date ?? self.date
        let visible = filterBySchedule(rawItems, meta: filterMeta, settings: settingsStore.scheduleFilter)
        Task {
            await repository.saveHomeSnapshot(items: visible, day: targetDate.isoString)
        }
    }

    private func recompute(date: CNDate? = nil, loading: Bool? = nil, error: String? = nil) {
        let visible: [MatchItem]
        if let rawItems {
            let currentFilter = settingsStore.scheduleFilter
            lastAppliedFilter = currentFilter
            visible = filterBySchedule(rawItems, meta: filterMeta, settings: currentFilter)
        } else if let snapshotDisplayItems {
            visible = snapshotDisplayItems
        } else {
            visible = []
        }

        if let date { self.date = date }
        if let loading { self.loading = loading }
        self.error = error
        self.live = visible.filter { $0.status == MatchStatus.live }.sorted { $0.startTime < $1.startTime }
        self.scheduled = visible.filter { $0.status == MatchStatus.scheduled }.sorted { $0.startTime < $1.startTime }
        self.finished = visible.filter { $0.status == MatchStatus.finished }.sorted { $0.startTime > $1.startTime }
        ValoImageLoader.shared.prefetchMatchLogos(self.live + self.scheduled + self.finished)
    }
}
