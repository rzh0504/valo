import Foundation
import Observation

struct TeamTournamentTab: Identifiable, Sendable {
    var id: String { tournamentId }
    let tournamentId: String
    let label: String
}

@MainActor
@Observable
final class TeamScheduleViewModel {
    private let repository: MatchRepository
    let teamId: String
    let teamName: String
    let teamShort: String
    let teamIcon: String

    var loading = true
    var refreshing = false
    var loadingMore = false
    var error: String?
    var endReached = false

    var groups: [MatchDateGroup] = []
    var tabs: [TeamTournamentTab] = []
    var selectedTabId: String? = nil
    var statusFilter: Int = 0
    var query: String = ""

    private var allMatches: [MatchItem] = []
    private var nextPage = 1
    private var defaultExhausted = false
    private var tournamentData: [String: [MatchItem]] = [:]
    private var loadTask: Task<Void, Never>?

    var hasActiveFilters: Bool {
        statusFilter != 0 || !query.trimmingCharacters(in: .whitespaces).isEmpty || selectedTabId != nil
    }

    init(
        repository: MatchRepository,
        teamId: String,
        name: String,
        short: String,
        icon: String
    ) {
        self.repository = repository
        self.teamId = teamId
        self.teamName = name.isEmpty ? "战队赛程" : name
        self.teamShort = short
        self.teamIcon = icon
    }

    func onAppear() {
        loadInitial()
    }

    func retry() {
        if let tabId = selectedTabId {
            fetchTournament(tabId, force: true)
        } else {
            loadInitial()
        }
    }

    func refresh() async {
        refreshing = true
        defer { refreshing = false }
        if let tabId = selectedTabId {
            await performFetchTournament(tabId, force: true)
        } else {
            await performFetchDefault(reset: true, forceFirstPage: true)
        }
    }

    func loadMore() {
        guard selectedTabId == nil, !loadingMore, !defaultExhausted else { return }
        loadingMore = true
        loadTask = Task {
            defer { loadingMore = false }
            await performFetchDefault(reset: false, forceFirstPage: false)
        }
    }

    func selectTab(_ tabId: String?) {
        selectedTabId = tabId
        if let tabId {
            if tournamentData[tabId] != nil {
                recompute()
            } else {
                fetchTournament(tabId, force: false)
            }
        } else {
            recompute()
        }
    }

    func selectStatus(_ status: Int) {
        statusFilter = status
        recompute()
    }

    func updateQuery(_ text: String) {
        query = text
        recompute()
    }

    func resetFilters() {
        selectedTabId = nil
        statusFilter = 0
        query = ""
        recompute()
    }

    private func loadInitial() {
        loadTask?.cancel()
        loadTask = Task {
            loading = allMatches.isEmpty
            error = nil
            await performFetchDefault(reset: true, forceFirstPage: false)
            loading = false
        }
    }

    private func fetchTournament(_ tabId: String, force: Bool) {
        loadTask?.cancel()
        loadTask = Task {
            loading = tournamentData[tabId] == nil
            error = nil
            await performFetchTournament(tabId, force: force)
            loading = false
        }
    }

    private func performFetchTournament(_ tabId: String, force: Bool) async {
        do {
            let list = try await repository.tournamentMatches(tournamentId: tabId, force: force)
            if Task.isCancelled { return }
            tournamentData[tabId] = list.filter { matchesTeam($0) }
            recompute()
        } catch is CancellationError {
            return
        } catch {
            if Task.isCancelled { return }
            self.error = "赛事赛程加载失败，请重试"
        }
    }

    private func performFetchDefault(reset: Bool, forceFirstPage: Bool) async {
        if reset {
            nextPage = 1
            defaultExhausted = false
            allMatches = []
        }
        let targetGain = reset ? 12 : 8
        let beforeCount = allMatches.count
        var seen = Set(allMatches.map(\.id))
        var pagesFetched = 0
        let maxBatchPages = 6

        do {
            while !defaultExhausted && (allMatches.count - beforeCount) < targetGain && pagesFetched < maxBatchPages {
                let page = nextPage
                let data = try await repository.recentMatchesPage(page, force: forceFirstPage && page == 1)
                if Task.isCancelled { return }
                pagesFetched += 1
                nextPage += 1
                if data.list.isEmpty || (page * 100 >= data.count && data.count > 0) {
                    defaultExhausted = true
                }
                for item in data.list where matchesTeam(item) {
                    if seen.insert(item.id).inserted {
                        allMatches.append(item)
                    }
                }
            }
            endReached = defaultExhausted
            rebuildTabs()
            recompute()
        } catch is CancellationError {
            return
        } catch {
            if Task.isCancelled { return }
            if allMatches.isEmpty {
                self.error = "网络请求失败，请重试"
            }
        }
    }

    private func matchesTeam(_ item: MatchItem) -> Bool {
        let icons = teamIcon.isEmpty ? [] : [teamIcon]
        let names = [teamName, teamShort].filter { !$0.isEmpty }
        return teamSide(versus: item.versus, teamId: teamId, icons: icons, names: names) != 0
    }

    private func rebuildTabs() {
        var seen = Set<String>()
        var result: [TeamTournamentTab] = []
        for match in allMatches {
            guard let tId = match.tournament?.id, !tId.isEmpty else { continue }
            guard seen.insert(tId).inserted else { continue }
            let label = match.group?.nameMain ?? match.tournament?.nameMain ?? "赛事"
            result.append(TeamTournamentTab(tournamentId: tId, label: label))
        }
        tabs = result
    }

    private func recompute() {
        let source = selectedTabId.flatMap { tournamentData[$0] } ?? allMatches
        let trimmedQuery = query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()

        let filtered = source.filter { match in
            if statusFilter != 0 && match.status != statusFilter {
                return false
            }
            if !trimmedQuery.isEmpty {
                let side = teamSide(
                    versus: match.versus,
                    teamId: teamId,
                    icons: teamIcon.isEmpty ? [] : [teamIcon],
                    names: [teamName, teamShort].filter { !$0.isEmpty }
                )
                let opp = (side == 1 ? match.versus?.guestCamp : match.versus?.mainCamp)?.first
                let haystack = [opp?.nameMain, opp?.nameShort, match.group?.nameMain, match.tournament?.nameMain]
                    .compactMap { $0?.lowercased() }
                    .joined(separator: " ")
                if !haystack.contains(trimmedQuery) {
                    return false
                }
            }
            return true
        }

        let today = todayCn()
        let byDate = Dictionary(grouping: filtered) { epochToCNDate($0.startTime) }
        groups = byDate
            .map { date, list in
                MatchDateGroup(
                    date: date,
                    isToday: date == today,
                    matches: list.sorted { $0.startTime > $1.startTime }
                )
            }
            .sorted { $0.date > $1.date }
    }
}
