import Foundation

/// 队伍徽标映射：内置虎扑队徽种子，并在刷新赛程时从虎扑无畏契约赛程接口增量累积
/// `memberName → memberLogo`（只增不减），供 UI 优先展示虎扑徽标并在失败时回退号角原图。
final class TeamLogoStore: @unchecked Sendable {
    static let refreshIntervalMillis: Int64 = 12 * 3_600_000
    private static let schemaVersion = 1

    private struct Stored: Codable {
        var logos: [String: String]
        var lastFetchAt: Int64
        var schemaVersion: Int?
    }

    private let lock = NSLock()
    private var isRefreshing = false
    private var diskLoaded = false
    private var loadTask: Task<Void, Never>?
    private var dynamicLogos: [String: String] = [:]
    private var logos: [String: String] = TeamLogoCatalog.aliases
    private var lastFetchAt: Int64 = 0
    private var onChange: (@Sendable () -> Void)?
    private let fileURL: URL
    private let session: URLSession

    init(baseDirectory: URL? = nil, session: URLSession? = nil) {
        let root = baseDirectory ?? (FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory).appendingPathComponent("valo", isDirectory: true)
        self.fileURL = root.appendingPathComponent("team_logos.json")
        if let session {
            self.session = session
        } else {
            let config = URLSessionConfiguration.default
            config.timeoutIntervalForRequest = 12
            config.timeoutIntervalForResource = 15
            self.session = URLSession(configuration: config)
        }
    }

    /// 后台加载磁盘已累积的动态映射（幂等，只读一次，避免冷启动阻塞主线程）
    func loadIfNeeded() async {
        guard let task = obtainLoadTask() else { return }
        await task.value
    }

    private func obtainLoadTask() -> Task<Void, Never>? {
        lock.lock()
        defer { lock.unlock() }
        if diskLoaded { return nil }
        if let existing = loadTask { return existing }
        let task: Task<Void, Never> = Task.detached(priority: .utility) { [weak self] in
            guard let self else { return }
            self.performDiskLoad()
        }
        loadTask = task
        return task
    }

    /// 注册映射更新回调（用于通知 UI 重新解析新收录的队徽）
    func setOnChange(_ handler: (@Sendable () -> Void)?) {
        lock.lock()
        onChange = handler
        lock.unlock()
    }

    private func notifyChange() {
        lock.lock()
        let handler = onChange
        lock.unlock()
        handler?()
    }

    /// 按队名（任一命中即可）返回虎扑徽标 URL；未收录返回 nil
    func logo(names: [String?]) -> String? {
        lock.lock()
        let map = logos
        lock.unlock()
        for name in names {
            guard let key = Self.normalizeTeamName(name) else { continue }
            if let hit = map[key] { return hit }
        }
        return nil
    }

    /// 拉取虎扑赛程并合并队徽映射；带节流与单飞，失败静默保留旧数据
    func refresh(force: Bool = false) async {
        await loadIfNeeded()
        guard beginRefresh(force: force) else { return }
        defer { endRefresh() }
        guard let fetched = await fetchLogos(), !fetched.isEmpty else { return }
        let stamp = nowMillis()
        let dynamic = applyFetched(fetched, at: stamp)
        notifyChange()
        persist(dynamic, lastFetchAt: stamp)
    }

    private func beginRefresh(force: Bool) -> Bool {
        lock.lock()
        defer { lock.unlock() }
        if isRefreshing { return false }
        if !force, nowMillis() - lastFetchAt < Self.refreshIntervalMillis { return false }
        isRefreshing = true
        return true
    }

    private func endRefresh() {
        lock.lock()
        isRefreshing = false
        lock.unlock()
    }

    @discardableResult
    func applyFetched(_ fetched: [String: String], at stamp: Int64) -> [String: String] {
        lock.lock()
        defer { lock.unlock() }
        var nextDynamic = dynamicLogos
        for (key, value) in fetched {
            if TeamLogoCatalog.aliases[key] == value {
                nextDynamic.removeValue(forKey: key)
            } else {
                nextDynamic[key] = value
            }
        }
        dynamicLogos = nextDynamic
        logos = Self.mergeWithSeed(nextDynamic)
        lastFetchAt = stamp
        return nextDynamic
    }

    private static func mergeWithSeed(_ dynamic: [String: String]) -> [String: String] {
        if dynamic.isEmpty { return TeamLogoCatalog.aliases }
        var merged = TeamLogoCatalog.aliases
        for (key, value) in dynamic { merged[key] = value }
        return merged
    }

    private func performDiskLoad() {
        var loadedDynamic: [String: String] = [:]
        var loadedFetchAt: Int64 = 0
        if let data = try? Data(contentsOf: fileURL),
           let stored = try? JSONDecoder().decode(Stored.self, from: data) {
            if (stored.schemaVersion ?? 0) >= Self.schemaVersion {
                loadedDynamic = stored.logos
            } else {
                // 兼容旧版：旧文件曾把种子表一并落盘，升级时剔除与种子一致的条目
                loadedDynamic = stored.logos.filter { TeamLogoCatalog.aliases[$0.key] != $0.value }
            }
            loadedFetchAt = stored.lastFetchAt
        }
        let changed = finishDiskLoad(loadedDynamic, fetchedAt: loadedFetchAt)
        if changed {
            notifyChange()
        }
    }

    private func finishDiskLoad(_ loadedDynamic: [String: String], fetchedAt: Int64) -> Bool {
        lock.lock()
        defer { lock.unlock() }
        diskLoaded = true
        loadTask = nil
        if fetchedAt > lastFetchAt {
            lastFetchAt = fetchedAt
        }
        guard !loadedDynamic.isEmpty else { return false }
        var mergedDynamic = loadedDynamic
        for (key, value) in dynamicLogos { mergedDynamic[key] = value }
        dynamicLogos = mergedDynamic
        logos = Self.mergeWithSeed(mergedDynamic)
        return true
    }

    func persist(_ dynamic: [String: String], lastFetchAt: Int64) {
        let payload = Stored(logos: dynamic, lastFetchAt: lastFetchAt, schemaVersion: Self.schemaVersion)
        guard let data = try? JSONEncoder().encode(payload) else { return }
        do {
            try FileManager.default.createDirectory(at: fileURL.deletingLastPathComponent(), withIntermediateDirectories: true)
            try data.write(to: fileURL, options: .atomic)
        } catch {
            // 映射持久化为最佳努力兜底，失败不影响主流程
        }
    }

    private func fetchLogos() async -> [String: String]? {
        guard let url = URL(string: Self.scheduleURL) else { return nil }
        var request = URLRequest(url: url)
        request.httpMethod = "GET"
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        request.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")
        request.setValue(Self.referer, forHTTPHeaderField: "Referer")
        guard let (data, response) = try? await session.data(for: request),
              let http = response as? HTTPURLResponse,
              (200..<300).contains(http.statusCode) else { return nil }
        return Self.parseLogos(from: data)
    }

    // MARK: - 解析

    private static let placeholderTeamNames: Set<String> = ["待定", "tbd"]

    static func normalizeTeamName(_ name: String?) -> String? {
        guard let name, !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return nil }
        let decomposed = name.decomposedStringWithCanonicalMapping.lowercased()
        var view = String.UnicodeScalarView()
        for scalar in decomposed.unicodeScalars {
            if CharacterSet.nonBaseCharacters.contains(scalar) { continue }
            if CharacterSet.alphanumerics.contains(scalar) {
                view.append(scalar)
            }
        }
        let key = String(view)
        return key.isEmpty ? nil : key
    }

    static func parseLogos(from data: Data) -> [String: String] {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let result = root["result"] as? [String: Any],
              let days = result["dayGameData"] as? [[String: Any]] else { return [:] }
        var map: [String: String] = [:]
        for day in days {
            guard let matches = day["matchData"] as? [[String: Any]] else { continue }
            for match in matches {
                guard let against = match["againstInfo"] as? [String: Any],
                      let infos = against["memberInfos"] as? [[String: Any]] else { continue }
                for info in infos {
                    guard let name = stringValue(info, "memberName"),
                          let logo = stringValue(info, "memberLogo"),
                          logo.hasPrefix("http://") || logo.hasPrefix("https://"),
                          let key = normalizeTeamName(name),
                          !Self.placeholderTeamNames.contains(key) else { continue }
                    map[key] = logo
                }
            }
        }
        return map
    }

    private static func stringValue(_ obj: [String: Any], _ key: String) -> String? {
        guard let value = obj[key] as? String else { return nil }
        let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? nil : trimmed
    }

    private static let scheduleURL =
        "https://match-api.hupu.com/1/8.2.10/matchallapi/bff/standard/getScheduleListByTagForH5?businessType=common&businessId=val&datasource=navigation"
    private static let userAgent =
        "Mozilla/5.0 (Linux; Android 14; Valo) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36"
    private static let referer =
        "https://offline-download.hupu.com/online/prod/310016/detail.html"
}
