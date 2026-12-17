import Foundation
import Observation

/// 应用级依赖容器
@MainActor
@Observable
final class AppContainer {
    let settingsStore: SettingsStore
    let repository: MatchRepository
    let updateChecker: UpdateChecker
    let appVersion: String

    init() {
        self.settingsStore = SettingsStore()
        self.repository = MatchRepository(api: HaojiaoApi(), store: SnapshotStore())
        self.updateChecker = UpdateChecker()
        self.appVersion = (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String) ?? "1.0.14"
    }

    /// 冷启动预热：并行加载今日快照、过滤元数据与今日赛程（TtlCache 单飞复用）
    func warmUpHome() {
        let today = todayCn()
        let day = today.isoString
        let start = today.startOfDayMillis()
        let end = today.plusDays(1).startOfDayMillis()
        let repo = repository
        Task.detached(priority: .userInitiated) {
            async let warm = repo.loadHomeWarm(day: day, startTime: start, endTime: end)
            async let meta = repo.cachedFilterMeta()
            async let sched = try? repo.schedule(startTime: start, endTime: end, force: false)
            _ = await (warm, meta, sched)
        }
    }
}
