import Foundation
import Observation

/// 应用级依赖容器
@MainActor
@Observable
final class AppContainer {
    let settingsStore: SettingsStore
    let teamLogos: TeamLogoStore
    let repository: MatchRepository
    let updateChecker: UpdateChecker
    let appVersion: String
    /// 虎扑队徽映射更新计数，供 TeamLogo 在后台刷新后自动重取
    var teamLogoRevision: Int = 0

    init() {
        self.settingsStore = SettingsStore()
        let teamLogos = TeamLogoStore()
        self.teamLogos = teamLogos
        self.repository = MatchRepository(
            api: HaojiaoApi(),
            store: SnapshotStore(),
            teamLogos: teamLogos
        )
        self.updateChecker = UpdateChecker()
        self.appVersion = (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String) ?? "1.0.14"
        teamLogos.setOnChange { [weak self] in
            guard let container = self else { return }
            Task { @MainActor in
                container.teamLogoRevision += 1
            }
        }
    }

    /// 冷启动预热：并行加载今日快照、过滤元数据与今日赛程（TtlCache 单飞复用）
    func warmUpHome() {
        let today = todayCn()
        let day = today.isoString
        let start = today.startOfDayMillis()
        let end = today.plusDays(1).startOfDayMillis()
        let repo = repository
        let logos = teamLogos
        Task.detached(priority: .userInitiated) {
            async let loadLogos: Void = logos.loadIfNeeded()
            async let warm = repo.loadHomeWarm(day: day, startTime: start, endTime: end)
            async let meta = repo.cachedFilterMeta()
            async let sched = try? repo.schedule(startTime: start, endTime: end, force: false)
            _ = await (loadLogos, warm, meta, sched)
        }
    }
}
