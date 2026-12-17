import Foundation

/// 队伍徽标映射：内置虎扑队徽种子，并在刷新赛程时从虎扑无畏契约赛程接口增量累积
/// `memberName → memberLogo`（只增不减），解码号角响应时把队伍图标覆盖为虎扑徽标。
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
        loadFromDisk()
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

    /// 把号角 JSON 里队伍对象的 icon/team_icon 替换为虎扑徽标；无改动时原样返回
    func rewritePayload(_ data: Data) -> Data {
        lock.lock()
        let map = logos
        lock.unlock()
        if map.isEmpty { return data }
        guard let root = try? JSONSerialization.jsonObject(with: data, options: [.fragmentsAllowed]) else {
            return data
        }
        var changed = false
        let rewritten = Self.rewriteElement(root, map: map, changed: &changed)
        guard changed,
              let output = try? JSONSerialization.data(withJSONObject: rewritten, options: [.withoutEscapingSlashes]) else {
            return data
        }
        return output
    }

    /// 拉取虎扑赛程并合并队徽映射；带节流与单飞，失败静默保留旧数据
    func refresh(force: Bool = false) async {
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

    private func loadFromDisk() {
        guard let data = try? Data(contentsOf: fileURL),
              let stored = try? JSONDecoder().decode(Stored.self, from: data) else { return }
        let loadedDynamic: [String: String]
        if (stored.schemaVersion ?? 0) >= Self.schemaVersion {
            loadedDynamic = stored.logos
        } else {
            // 兼容旧版：旧文件曾把种子表一并落盘，升级时剔除与种子一致的条目
            loadedDynamic = stored.logos.filter { TeamLogoCatalog.aliases[$0.key] != $0.value }
        }
        dynamicLogos = loadedDynamic
        logos = Self.mergeWithSeed(loadedDynamic)
        lastFetchAt = stored.lastFetchAt
    }

    private func persist(_ dynamic: [String: String], lastFetchAt: Int64) {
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

    // MARK: - 解析与重写

    static func normalizeTeamName(_ name: String?) -> String? {
        guard let name, !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return nil }
        var view = String.UnicodeScalarView()
        for scalar in name.lowercased().unicodeScalars where CharacterSet.alphanumerics.contains(scalar) {
            view.append(scalar)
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
                          let key = normalizeTeamName(name), key != "待定" else { continue }
                    map[key] = logo
                }
            }
        }
        return map
    }

    private static func rewriteElement(_ element: Any, map: [String: String], changed: inout Bool) -> Any {
        if let dict = element as? [String: Any] {
            var updated: [String: Any] = [:]
            updated.reserveCapacity(dict.count + 1)
            for (key, value) in dict {
                updated[key] = rewriteElement(value, map: map, changed: &changed)
            }
            if let edit = teamIconEdit(updated, map: map) {
                updated[edit.key] = edit.logo
                changed = true
            }
            return updated
        }
        if let array = element as? [Any] {
            return array.map { rewriteElement($0, map: map, changed: &changed) }
        }
        return element
    }

    private static func teamIconEdit(_ obj: [String: Any], map: [String: String]) -> (key: String, logo: String)? {
        let nameShort = stringValue(obj, "name_short")
        let teamShort = stringValue(obj, "team_name_short")
        let teamName = stringValue(obj, "team_name")
        let nameMain = stringValue(obj, "name_main")
        let identifier = stringValue(obj, "participant_id") ?? stringValue(obj, "unique_id")
        guard nameShort != nil || teamShort != nil || teamName != nil || (identifier != nil && nameMain != nil) else {
            return nil
        }
        let candidates: [String?] = [nameShort, teamShort, teamName, nameMain, stringValue(obj, "name")]
        var logo: String?
        for candidate in candidates {
            if let key = normalizeTeamName(candidate), let hit = map[key] {
                logo = hit
                break
            }
        }
        guard let logo else { return nil }
        let iconKey: String
        if obj.keys.contains("team_icon") {
            iconKey = "team_icon"
        } else if obj.keys.contains("icon") {
            iconKey = "icon"
        } else if teamName != nil || teamShort != nil {
            iconKey = "team_icon"
        } else {
            iconKey = "icon"
        }
        if let current = obj[iconKey] as? String, current == logo { return nil }
        return (iconKey, logo)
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
