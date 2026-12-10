import Foundation
import Observation

@MainActor
@Observable
final class PlayerDetailViewModel {
    private let repository: MatchRepository
    let playerId: String
    let fallbackName: String
    let fallbackIcon: String

    var loading = true
    var refreshing = false
    var failed = false
    var base: PlayerBase?
    var detailsLoading = true
    var career: [PlayerCareer] = []
    var careerStats: PlayerCareerStats?
    var heroData: PlayerHeroData?
    var achievements: [PlayerAchievement] = []

    private var loadTask: Task<Void, Never>?

    init(
        repository: MatchRepository,
        playerId: String,
        fallbackName: String,
        fallbackIcon: String
    ) {
        self.repository = repository
        self.playerId = playerId
        self.fallbackName = fallbackName
        self.fallbackIcon = fallbackIcon
    }

    var displayName: String {
        if let name = base?.displayName, !name.trimmingCharacters(in: .whitespaces).isEmpty {
            return name
        }
        return fallbackName.isEmpty ? "选手" : fallbackName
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
        if let fetchedBase = try? await repository.playerBase(playerId: playerId, force: true) {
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
                let fetchedBase = try await repository.playerBase(playerId: playerId, force: force)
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
        async let fetchedCareer: [PlayerCareer] = (try? await repository.playerCareer(playerId: playerId, force: force)) ?? []
        async let fetchedStats: PlayerCareerStats? = try? await repository.playerCareerStats(playerId: playerId, force: force)
        async let fetchedHeroes: PlayerHeroData? = try? await repository.playerHeroStats(playerId: playerId, force: force)
        async let fetchedAchievements: [PlayerAchievement] = (try? await repository.playerAchievements(playerId: playerId, force: force)) ?? []

        let (c, s, h, a) = await (fetchedCareer, fetchedStats, fetchedHeroes, fetchedAchievements)
        if Task.isCancelled { return }
        if !c.isEmpty || career.isEmpty { career = c }
        if let s { careerStats = s }
        if let h { heroData = h }
        if !a.isEmpty || achievements.isEmpty { achievements = a }
        detailsLoading = false
    }
}
