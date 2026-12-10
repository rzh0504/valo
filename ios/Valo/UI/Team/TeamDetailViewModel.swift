import Foundation
import Observation

struct RecentMatchRow: Identifiable, Sendable {
    var id: String { matchId }
    let matchId: String
    let opponent: Participant?
    let ownScore: String
    let oppScore: String
    let won: Bool?
    let startTime: Int64
    let eventLabel: String
}

@MainActor
@Observable
final class TeamDetailViewModel {
    private let repository: MatchRepository
    let teamId: String
    let fallbackName: String
    let fallbackShort: String
    let fallbackIcon: String

    var loading = true
    var refreshing = false
    var failed = false
    var base: TeamBase?
    var detailsLoading = true
    var roster: TeamRoster?
    var stats: TeamStats?
    var rewards: [TeamReward] = []
    var recentMatches: [RecentMatchRow] = []

    private var loadTask: Task<Void, Never>?

    init(
        repository: MatchRepository,
        teamId: String,
        name: String,
        short: String,
        icon: String
    ) {
        self.repository = repository
        self.teamId = teamId
        self.fallbackName = name
        self.fallbackShort = short
        self.fallbackIcon = icon
    }

    var displayTitle: String {
        if let name = base?.nameMain, !name.trimmingCharacters(in: .whitespaces).isEmpty {
            return name
        }
        return fallbackName.isEmpty ? "战队" : fallbackName
    }

    var displayShort: String {
        if let short = base?.nameShort, !short.trimmingCharacters(in: .whitespaces).isEmpty {
            return short
        }
        return fallbackShort
    }

    var displayIcon: String {
        if let icon = base?.icon, !icon.isEmpty {
            return icon
        }
        return fallbackIcon
    }

    func onAppear() {
        load(force: false)
    }

    func retry() {
        load(force: true)
    }

    func refresh() async {
        refreshing = true
        defer { refreshing = false }
        if let fetchedBase = try? await repository.teamBase(teamId: teamId, force: true) {
            base = fetchedBase
            failed = false
        }
        await loadDetails(force: true)
    }

    private func load(force: Bool) {
        loadTask?.cancel()
        loadTask = Task {
            loading = true
            failed = false
            do {
                let fetchedBase = try await repository.teamBase(teamId: teamId, force: force)
                if Task.isCancelled { return }
                base = fetchedBase
                loading = false
                detailsLoading = true
                await loadDetails(force: force)
            } catch is CancellationError {
                return
            } catch {
                if Task.isCancelled { return }
                loading = false
                failed = true
            }
        }
    }

    private func loadDetails(force: Bool) async {
        async let fetchedRoster: TeamRoster? = try? await repository.teamRoster(teamId: teamId, force: force)
        async let fetchedStats: TeamStats? = try? await repository.teamStats(teamId: teamId, force: force)
        async let fetchedRewards: [TeamReward] = (try? await repository.teamRewards(teamId: teamId, force: force)) ?? []
        async let fetchedRecent: [RecentMatchRow] = (try? await fetchRecentMatches(force: force)) ?? []

        let (r, s, rw, rec) = await (fetchedRoster, fetchedStats, fetchedRewards, fetchedRecent)
        if Task.isCancelled { return }
        if let r { roster = r }
        if let s { stats = s }
        if !rw.isEmpty || rewards.isEmpty { rewards = rw }
        if !rec.isEmpty || recentMatches.isEmpty { recentMatches = rec }
        detailsLoading = false
    }

    private func fetchRecentMatches(force: Bool) async throws -> [RecentMatchRow] {
        let icons = [base?.icon, fallbackIcon].compactMap { $0 }.filter { !$0.isEmpty }
        let names = [base?.nameMain, base?.nameShort, fallbackName, fallbackShort]
            .compactMap { $0 }
            .filter { !$0.isEmpty }
        var collected: [RecentMatchRow] = []
        var seen = Set<String>()
        for page in 1...4 {
            let data = try await repository.recentMatchesPage(page, force: force && page == 1)
            for match in data.list where match.isFinished {
                guard seen.insert(match.id).inserted else { continue }
                let side = teamSide(versus: match.versus, teamId: teamId, icons: icons, names: names)
                guard side != 0, let versus = match.versus else { continue }
                let opponent = (side == 1 ? versus.guestCamp : versus.mainCamp)?.first
                let ownScore = (side == 1 ? versus.mainScore : versus.guestScore) ?? "0"
                let oppScore = (side == 1 ? versus.guestScore : versus.mainScore) ?? "0"
                let won: Bool? = versus.isMainWin == 0 ? nil : (versus.isMainWin == side)
                let event = match.group?.nameMain ?? match.tournament?.nameMain ?? ""
                collected.append(
                    RecentMatchRow(
                        matchId: match.id,
                        opponent: opponent,
                        ownScore: ownScore,
                        oppScore: oppScore,
                        won: won,
                        startTime: match.startTime,
                        eventLabel: event
                    )
                )
                if collected.count >= 5 { return collected }
            }
            if data.list.isEmpty { break }
        }
        return collected
    }
}
