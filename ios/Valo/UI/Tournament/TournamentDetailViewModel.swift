import Foundation
import Observation

struct IntegralGroupUi: Identifiable, Sendable {
    let id: String
    let groupName: String?
    let rows: [IntegralRow]
}

struct MatchDateGroup: Identifiable, Sendable {
    var id: CNDate { date }
    let date: CNDate
    let isToday: Bool
    let matches: [MatchItem]
}

@MainActor
@Observable
final class TournamentDetailViewModel {
    private let repository: MatchRepository
    let tournamentId: String
    let tournamentName: String

    var loading = true
    var refreshing = false
    var error: String?
    var stages: [TournamentStage] = []
    var selectedStageId: String? = nil
    var integralGroups: [IntegralGroupUi] = []
    var integralLoading = false
    var groups: [MatchDateGroup] = []

    private var matches: [MatchItem] = []
    private var integralByStage: [String: [IntegralGroup]] = [:]
    private var lastRequestedAt: Int64 = 0
    private var loadTask: Task<Void, Never>?
    private var integralTask: Task<Void, Never>?

    init(repository: MatchRepository, tournamentId: String, tournamentName: String) {
        self.repository = repository
        self.tournamentId = tournamentId
        self.tournamentName = tournamentName.trimmingCharacters(in: .whitespaces).isEmpty ? "赛事详情" : tournamentName
    }

    func onAppear() {
        load(force: false, fullScreenLoading: true)
    }

    func retry() {
        load(force: false, fullScreenLoading: true)
    }

    func refresh() async {
        await performLoad(force: true, fullScreenLoading: false)
    }

    func onResume() {
        guard nowMillis() - lastRequestedAt > MatchRepository.windowTtl else { return }
        load(force: false, fullScreenLoading: false)
    }

    func selectStage(_ stageId: String?) {
        integralTask?.cancel()
        selectedStageId = stageId
        integralLoading = false
        recompute()
        if let stageId, integralByStage[stageId] == nil {
            fetchIntegral(stageId: stageId, force: false)
        }
    }

    private func load(force: Bool, fullScreenLoading: Bool) {
        loadTask?.cancel()
        loadTask = Task {
            await performLoad(force: force, fullScreenLoading: fullScreenLoading)
        }
    }

    private func performLoad(force: Bool, fullScreenLoading: Bool) async {
        lastRequestedAt = nowMillis()
        if fullScreenLoading && groups.isEmpty { loading = true }
        refreshing = force
        error = nil
        do {
            async let stagesFetch: [TournamentStage] = (try? await repository.tournamentStages(tournamentId: tournamentId, force: force)) ?? []
            let fetchedMatches = try await repository.tournamentMatches(tournamentId: tournamentId, force: force)
            let fetchedStages = await stagesFetch
            if Task.isCancelled { return }
            stages = fetchedStages
            matches = fetchedMatches

            if let selectedStageId {
                if let fetchedIntegral = try? await repository.tournamentIntegral(
                    tournamentId: tournamentId,
                    stageId: selectedStageId,
                    force: force
                ) {
                    integralByStage[selectedStageId] = fetchedIntegral
                }
            }
            recompute()
            loading = false
            refreshing = false
        } catch is CancellationError {
            return
        } catch {
            if Task.isCancelled { return }
            loading = false
            refreshing = false
            if groups.isEmpty {
                self.error = "网络请求失败，请重试"
            }
        }
    }

    private func fetchIntegral(stageId: String, force: Bool) {
        integralTask?.cancel()
        integralLoading = true
        integralTask = Task {
            defer {
                if selectedStageId == stageId {
                    integralLoading = false
                }
            }
            if let fetched = try? await repository.tournamentIntegral(
                tournamentId: tournamentId,
                stageId: stageId,
                force: force
            ), !Task.isCancelled {
                integralByStage[stageId] = fetched
                if selectedStageId == stageId {
                    recompute()
                }
            }
        }
    }

    private func recompute() {
        let today = todayCn()
        let stageFiltered: [MatchItem]
        if let selectedStageId {
            stageFiltered = matches.filter { $0.stage?.id == selectedStageId }
        } else {
            stageFiltered = matches
        }
        let byDate = Dictionary(grouping: stageFiltered) { epochToCNDate($0.startTime) }
        groups = byDate
            .map { date, list in
                MatchDateGroup(
                    date: date,
                    isToday: date == today,
                    matches: list.sorted { $0.startTime < $1.startTime }
                )
            }
            .sorted { $0.date > $1.date }

        if let selectedStageId, let rawGroups = integralByStage[selectedStageId] {
            let groupNames = Dictionary(
                uniqueKeysWithValues: (stages.first { $0.id == selectedStageId }?.groupList ?? [])
                    .map { ($0.id, $0.name) }
            )
            integralGroups = rawGroups.enumerated().compactMap { idx, g in
                guard !g.rows.isEmpty else { return nil }
                let resolvedName = g.groupId.flatMap { groupNames[$0] ?? nil }
                return IntegralGroupUi(
                    id: g.groupId ?? "group_\(idx)",
                    groupName: resolvedName,
                    rows: g.rows
                )
            }
        } else {
            integralGroups = []
        }
    }
}
