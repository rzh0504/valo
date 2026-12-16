import Foundation

/// 磁盘快照与长缓存 JSON 持久化（存放在应用 Caches/valo 目录）
actor SnapshotStore {
    struct HomeSnapshot: Codable, Sendable {
        let date: String
        let items: [MatchItem]
    }

    struct ScheduleSnapshot: Codable, Sendable {
        let fetchedAt: Int64
        let items: [MatchItem]
        let coveredStart: Int64
        let coveredEnd: Int64
    }

    struct CachedJson: Sendable {
        let data: Data
        let savedAt: Int64
    }

    private struct ApiCacheEntry: Codable {
        let payloadBase64: String
        let savedAt: Int64
    }

    private let baseURL: URL
    private let apiCacheURL: URL
    private let fileManager = FileManager.default
    private let encoder = JSONEncoder()
    private let decoder = JSONDecoder()
    /// 读取缓存 JSON 前的改写（把旧缓存/快照里的号角队徽替换为虎扑队徽）
    private let transformPayload: @Sendable (Data) -> Data
    private var apiCacheWrites = 0

    private static let maxApiCacheEntries = 300
    private static let pruneInterval = 20

    init(baseDirectory: URL? = nil, transformPayload: @escaping @Sendable (Data) -> Data = { $0 }) {
        let root: URL
        if let baseDirectory {
            root = baseDirectory
        } else {
            let caches = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first
                ?? FileManager.default.temporaryDirectory
            root = caches.appendingPathComponent("valo", isDirectory: true)
        }
        self.baseURL = root
        self.apiCacheURL = root.appendingPathComponent("api_cache", isDirectory: true)
        self.transformPayload = transformPayload
    }

    private var scheduleFile: URL { baseURL.appendingPathComponent("schedule_snapshot.json") }
    private var homeFile: URL { baseURL.appendingPathComponent("home_snapshot.json") }
    private var filterMetaFile: URL { baseURL.appendingPathComponent("tournament_filter_meta.json") }

    func saveSchedule(items: [MatchItem], coveredStart: Int64, coveredEnd: Int64) {
        let snap = ScheduleSnapshot(
            fetchedAt: nowMillis(),
            items: items,
            coveredStart: coveredStart,
            coveredEnd: coveredEnd
        )
        writeJson(snap, to: scheduleFile)
    }

    func loadSchedule() -> ScheduleSnapshot? {
        readJson(ScheduleSnapshot.self, from: scheduleFile)
    }

    func saveHome(items: [MatchItem], date: String) {
        writeJson(HomeSnapshot(date: date, items: items), to: homeFile)
    }

    func loadHome() -> HomeSnapshot? {
        readJson(HomeSnapshot.self, from: homeFile)
    }

    func saveFilterMeta(_ meta: [String: TournamentFilterMeta]) {
        writeJson(meta, to: filterMetaFile)
    }

    func loadFilterMeta() -> [String: TournamentFilterMeta]? {
        readJson([String: TournamentFilterMeta].self, from: filterMetaFile)
    }

    func loadCachedJson(key: String, maxAgeMillis: Int64) -> CachedJson? {
        let url = cacheEntryURL(for: key)
        guard let entry = readJson(ApiCacheEntry.self, from: url) else { return nil }
        guard nowMillis() - entry.savedAt <= maxAgeMillis else { return nil }
        guard let raw = Data(base64Encoded: entry.payloadBase64) else { return nil }
        return CachedJson(data: transformPayload(raw), savedAt: entry.savedAt)
    }

    func saveCachedJson(key: String, data: Data) {
        let entry = ApiCacheEntry(payloadBase64: data.base64EncodedString(), savedAt: nowMillis())
        writeJson(entry, to: cacheEntryURL(for: key))
        apiCacheWrites += 1
        if apiCacheWrites % Self.pruneInterval == 0 {
            pruneApiCache()
        }
    }

    private func cacheEntryURL(for key: String) -> URL {
        apiCacheURL.appendingPathComponent("\(sha1Hex(key)).json")
    }

    private func pruneApiCache() {
        guard let files = try? fileManager.contentsOfDirectory(
            at: apiCacheURL,
            includingPropertiesForKeys: [.contentModificationDateKey]
        ) else {
            return
        }
        let jsonFiles = files.filter { $0.pathExtension == "json" }
        guard jsonFiles.count > Self.maxApiCacheEntries else { return }
        let sorted = jsonFiles.sorted { a, b in
            let da = (try? a.resourceValues(forKeys: [.contentModificationDateKey]).contentModificationDate) ?? .distantPast
            let db = (try? b.resourceValues(forKeys: [.contentModificationDateKey]).contentModificationDate) ?? .distantPast
            return da < db
        }
        for url in sorted.prefix(jsonFiles.count - Self.maxApiCacheEntries) {
            try? fileManager.removeItem(at: url)
        }
    }

    private func readJson<T: Decodable>(_ type: T.Type, from url: URL) -> T? {
        guard let data = try? Data(contentsOf: url) else { return nil }
        return try? decoder.decode(type, from: transformPayload(data))
    }

    private func writeJson<T: Encodable>(_ value: T, to url: URL) {
        do {
            try fileManager.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
            let data = try encoder.encode(value)
            try data.write(to: url, options: .atomic)
        } catch {
            // 磁盘快照为最佳努力兜底，失败不影响主流程
        }
    }
}
