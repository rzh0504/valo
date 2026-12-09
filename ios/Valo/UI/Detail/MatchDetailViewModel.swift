import Foundation
import Observation

struct ForesightUiState: Sendable, Equatable {
    var loading: Bool = true
    var failed: Bool = false
    var fight: FightHistoryData? = nil
    var maps: [MapRecord] = []
}

@MainActor
@Observable
final class MatchDetailViewModel {
    var loading: Bool = true
    var item: MatchItem? = nil
    var round: RoundData = RoundData()
    var foresight: ForesightUiState? = nil
    var error: String? = nil

    private let repository: MatchRepository
    let matchId: String
    private var loadTask: Task<Void, Never>? = nil
    private var foresightTask: Task<Void, Never>? = nil
    private var started = false

    init(repository: MatchRepository, matchId: String) {
        self.repository = repository
        self.matchId = matchId
    }

    func onAppear() {
        guard !started else { return }
        started = true
        load(force: false)
    }

    func retry() {
        load(force: true)
    }

    func refresh() async {
        loadTask?.cancel()
        do {
            let (fetchedItem, fetchedRound) = try await fetchDetail(force: true)
            try Task.checkCancellation()
            self.item = fetchedItem
            self.round = fetchedRound
            self.error = nil
            if fetchedItem.status == MatchStatus.scheduled {
                loadForesight(force: true)
            }
        } catch is CancellationError {
            return
        } catch {
            // 下拉刷新失败保留当前内容
        }
    }

    private func load(force: Bool) {
        loadTask?.cancel()
        loadTask = Task {
            loading = true
            error = nil
            do {
                let (fetchedItem, fetchedRound) = try await fetchDetail(force: force)
                try Task.checkCancellation()
                self.item = fetchedItem
                self.round = fetchedRound
                self.loading = false
                if fetchedItem.status == MatchStatus.scheduled {
                    loadForesight(force: force)
                }
            } catch is CancellationError {
                return
            } catch {
                self.loading = false
                self.error = "加载失败，请重试"
            }
        }
    }

    private func loadForesight(force: Bool) {
        foresightTask?.cancel()
        foresightTask = Task {
            foresight = ForesightUiState(loading: true)
            let repo = repository
            let id = matchId
            async let fightReq: FightHistoryData? = try? repo.fightHistory(matchId: id, force: force)
            async let mapsReq: [MapRecord] = (try? repo.mapForesight(matchId: id, force: force)) ?? []
            let (fightData, mapData) = await (fightReq, mapsReq)
            guard !Task.isCancelled else { return }
            foresight = ForesightUiState(
                loading: false,
                failed: fightData == nil && mapData.isEmpty,
                fight: fightData,
                maps: mapData
            )
        }
    }

    private func fetchDetail(force: Bool) async throws -> (MatchItem, RoundData) {
        let repo = repository
        let id = matchId
        async let roundReq: RoundData = (try? repo.matchRound(matchId: id, force: force)) ?? RoundData()
        let fetchedItem = try await repo.matchDetail(matchId: id, force: force)
        let fetchedRound = await roundReq
        if fetchedItem.status == MatchStatus.finished {
            await repo.cacheFinishedRound(matchId: id, round: fetchedRound)
        }
        return (fetchedItem, fetchedItem.status == MatchStatus.scheduled ? RoundData() : fetchedRound)
    }
}
