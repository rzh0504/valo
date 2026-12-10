import Foundation
import Observation

struct TournamentYearGroup: Identifiable, Sendable {
    var id: Int { year }
    let year: Int
    let tournaments: [TournamentItem]
}

@MainActor
@Observable
final class TournamentListViewModel {
    private let repository: MatchRepository
    private let settingsStore: SettingsStore

    var loading = true
    var refreshing = false
    var error: String?
    var items: [TournamentItem] = []

    var zone: String = TournamentZones.all
    var level: String? = nil
    var year: Int? = nil
    var status: Int = 0
    var saveFilters: Bool = false

    var yearOptions: [Int] = []
    var groups: [TournamentYearGroup] = []

    var filterActive: Bool {
        zone != TournamentZones.all || level != nil || year != nil || status != 0
    }

    private var lastRequestedAt: Int64 = 0
    private var loadTask: Task<Void, Never>?

    init(repository: MatchRepository, settingsStore: SettingsStore) {
        self.repository = repository
        self.settingsStore = settingsStore

        if settingsStore.tournamentFiltersSaved {
            let saved = settingsStore.tournamentFilters
            self.saveFilters = true
            self.zone = saved.zone
            self.level = saved.level
            self.year = saved.year
            self.status = saved.status
        }
    }

    func onAppear() {
        load(force: false)
    }

    func refresh() async {
        await performLoad(force: true)
    }

    func retry() {
        load(force: false)
    }

    func onResume() {
        if nowMillis() - lastRequestedAt > MatchRepository.windowTtl {
            load(force: false)
        }
    }

    func setSaveFilters(_ enabled: Bool) {
        saveFilters = enabled
        settingsStore.setTournamentFiltersSaved(enabled)
        if enabled {
            persistFilters()
        }
    }

    func selectZone(_ next: String) {
        zone = next
        recomputeGroups()
        persistIfEnabled()
    }

    func selectLevel(_ next: String?) {
        level = next
        recomputeGroups()
        persistIfEnabled()
    }

    func selectYear(_ next: Int?) {
        year = next
        recomputeGroups()
        persistIfEnabled()
    }

    func selectStatus(_ next: Int) {
        status = next
        recomputeGroups()
        persistIfEnabled()
    }

    func resetFilters() {
        zone = TournamentZones.all
        level = nil
        year = nil
        status = 0
        recomputeGroups()
        persistIfEnabled()
    }

    private func load(force: Bool) {
        loadTask?.cancel()
        loadTask = Task {
            await performLoad(force: force)
        }
    }

    private func performLoad(force: Bool) async {
        lastRequestedAt = nowMillis()
        if items.isEmpty { loading = true }
        refreshing = force
        error = nil
        do {
            let list = try await repository.tournamentList(force: force)
            if Task.isCancelled { return }
            items = list
            yearOptions = computeYearOptions(list)
            recomputeGroups()
            loading = false
            refreshing = false
        } catch is CancellationError {
            return
        } catch {
            if Task.isCancelled { return }
            loading = false
            refreshing = false
            self.error = "网络请求失败，请下拉重试"
        }
    }

    private func computeYearOptions(_ list: [TournamentItem]) -> [Int] {
        var seen = Set<Int>()
        return list
            .filter { $0.startDate > 0 }
            .map { epochToCNDate($0.startDate).year }
            .filter { seen.insert($0).inserted }
            .sorted(by: >)
    }

    private func recomputeGroups() {
        let filtered = items.filter { item in
            guard item.startDate > 0 else { return false }
            if zone != TournamentZones.all && tournamentZoneBucket(item.zoneName) != zone {
                return false
            }
            if let level, item.level != level {
                return false
            }
            if let year, epochToCNDate(item.startDate).year != year {
                return false
            }
            if status != 0 && item.status != status {
                return false
            }
            return true
        }
        let byYear = Dictionary(grouping: filtered) { epochToCNDate($0.startDate).year }
        groups = byYear
            .map { y, list in
                TournamentYearGroup(year: y, tournaments: list.sorted { $0.startDate > $1.startDate })
            }
            .sorted { $0.year > $1.year }
    }

    private func persistIfEnabled() {
        guard saveFilters else { return }
        persistFilters()
    }

    private func persistFilters() {
        settingsStore.setTournamentFilters(
            TournamentSavedFilters(zone: zone, level: level, year: year, status: status)
        )
    }
}
