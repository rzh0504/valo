import Foundation
import ImageIO
import UIKit

/// 轻量级共享图片加载器（无第三方依赖）：
/// - 内存层：NSCache 存后台 ImageIO 下采样并强制解码后的位图（同步命中零延迟、无淡入闪白）
/// - 磁盘层：Library/Caches/valo/image_cache 存原始字节，绕开 files.haojiao.cc 缺失 Cache-Control 的问题，带 64MB LRU 淘汰
/// - 调度层：同 URL+分档单飞合并去重、失败短时冷却（5 分钟）与内存警告自动收缩
final class ValoImageLoader: @unchecked Sendable {
    static let shared = ValoImageLoader()

    /// 规范化解码尺寸分档（与 Android 端 108px / 216px 对齐）
    static let smallBucketPx = 108
    static let largeBucketPx = 216

    private static let memoryCacheCostLimit = 32 * 1024 * 1024
    private static let memoryCacheCountLimit = 300
    private static let maxDiskCacheBytes: Int64 = 64 * 1024 * 1024
    private static let failureCooldownMillis: Int64 = 5 * 60 * 1000
    private static let pruneInterval = 25
    private static let defaultMaxPrefetch = 30

    private let memoryCache = NSCache<NSString, UIImage>()
    private let coordinator: FetchCoordinator
    private let diskDirectory: URL
    private let session: URLSession
    private var memoryWarningObserver: NSObjectProtocol?

    init(diskDirectory: URL? = nil, session: URLSession? = nil) {
        self.memoryCache.totalCostLimit = Self.memoryCacheCostLimit
        self.memoryCache.countLimit = Self.memoryCacheCountLimit

        if let diskDirectory {
            self.diskDirectory = diskDirectory
        } else {
            let caches = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first
                ?? FileManager.default.temporaryDirectory
            self.diskDirectory = caches
                .appendingPathComponent("valo", isDirectory: true)
                .appendingPathComponent("image_cache", isDirectory: true)
        }

        if let session {
            self.session = session
        } else {
            let config = URLSessionConfiguration.default
            config.timeoutIntervalForRequest = 12
            config.timeoutIntervalForResource = 20
            config.httpMaximumConnectionsPerHost = 10
            config.urlCache = nil
            self.session = URLSession(configuration: config)
        }

        self.coordinator = FetchCoordinator()
        self.memoryWarningObserver = NotificationCenter.default.addObserver(
            forName: UIApplication.didReceiveMemoryWarningNotification,
            object: nil,
            queue: nil
        ) { [weak memoryCache] _ in
            memoryCache?.removeAllObjects()
        }
    }

    deinit {
        if let observer = memoryWarningObserver {
            NotificationCenter.default.removeObserver(observer)
        }
    }

    static func bucketPx(for sizePt: CGFloat) -> Int {
        sizePt <= 36 ? smallBucketPx : largeBucketPx
    }

    static func cacheKey(url: URL, bucketPx: Int) -> String {
        "\(url.absoluteString)#\(bucketPx)"
    }

    /// 同步读取内存缓存（供 SwiftUI 首帧直出，零异步延迟）
    func cachedImage(url: URL, bucketPx: Int) -> UIImage? {
        memoryCache.object(forKey: Self.cacheKey(url: url, bucketPx: bucketPx) as NSString)
    }

    /// 详情页大标加载期间，同步借用列表已缓存的小标位图占位，避免切页闪白
    func placeholderImage(url: URL, bucketPx: Int) -> UIImage? {
        guard bucketPx > Self.smallBucketPx else { return nil }
        return cachedImage(url: url, bucketPx: Self.smallBucketPx)
    }

    /// 异步加载图片：内存 → 磁盘 → 网络（同 key 单飞合并）
    func load(url: URL, bucketPx: Int) async -> UIImage? {
        if let hit = cachedImage(url: url, bucketPx: bucketPx) {
            return hit
        }
        let key = Self.cacheKey(url: url, bucketPx: bucketPx)
        let urlKey = url.absoluteString
        let task = await coordinator.obtainTask(key: key, urlKey: urlKey) {
            Task<UIImage?, Never>.detached(priority: .userInitiated) { [weak self] in
                guard let self else { return nil }
                return await self.fetchAndDecode(url: url, bucketPx: bucketPx)
            }
        }
        guard let task else { return nil }
        let image = await task.value
        await coordinator.finishTask(key: key, urlKey: urlKey, succeeded: image != nil)
        return image
    }

    /// 预热比赛列表中的队徽（会话去重 + 限量）
    func prefetchMatchLogos(_ matches: [MatchItem], maxMatches: Int = 15) {
        guard !matches.isEmpty else { return }
        var paths: [String] = []
        paths.reserveCapacity(maxMatches * 2)
        for match in matches.prefix(maxMatches) {
            if let icon = match.versus?.mainCamp?.first?.icon { paths.append(icon) }
            if let icon = match.versus?.guestCamp?.first?.icon { paths.append(icon) }
        }
        prefetch(paths: paths)
    }

    /// 批量预热指定路径到规范化小标内存缓存
    func prefetch(paths: [String?], bucketPx: Int = smallBucketPx, maxCount: Int = defaultMaxPrefetch) {
        var urls: [URL] = []
        urls.reserveCapacity(min(paths.count, maxCount))
        var seen: Set<String> = []
        for path in paths {
            if urls.count >= maxCount { break }
            guard let url = HaojiaoApi.imageUrl(path) else { continue }
            let key = Self.cacheKey(url: url, bucketPx: bucketPx)
            guard seen.insert(key).inserted else { continue }
            if cachedImage(url: url, bucketPx: bucketPx) != nil { continue }
            urls.append(url)
        }
        guard !urls.isEmpty else { return }
        Task.detached(priority: .utility) { [weak self] in
            guard let self else { return }
            for url in urls {
                let key = Self.cacheKey(url: url, bucketPx: bucketPx)
                guard await self.coordinator.markPrefetched(key: key) else { continue }
                _ = await self.load(url: url, bucketPx: bucketPx)
            }
        }
    }

    /// 统计磁盘图片缓存占用字节数
    func diskCacheSizeBytes() async -> Int64 {
        let dir = diskDirectory
        return await Task<Int64, Never>.detached(priority: .utility) {
            Self.directorySize(at: dir)
        }.value
    }

    /// 清理内存与磁盘图片缓存
    func clearCache() async {
        memoryCache.removeAllObjects()
        await coordinator.reset()
        let dir = diskDirectory
        await Task<Void, Never>.detached(priority: .utility) {
            try? FileManager.default.removeItem(at: dir)
        }.value
    }

    // MARK: - 内部解码与磁盘缓存

    private func fetchAndDecode(url: URL, bucketPx: Int) async -> UIImage? {
        let fileURL = diskFileURL(for: url)
        if let diskData = try? Data(contentsOf: fileURL),
           let image = Self.decodeDownsampled(data: diskData, maxPixelSize: bucketPx) {
            storeInMemory(image, url: url, bucketPx: bucketPx)
            return image
        }

        var request = URLRequest(url: url)
        request.cachePolicy = .reloadIgnoringLocalCacheData
        guard let (data, response) = try? await session.data(for: request),
              let http = response as? HTTPURLResponse,
              (200..<300).contains(http.statusCode),
              !data.isEmpty,
              let image = Self.decodeDownsampled(data: data, maxPixelSize: bucketPx) else {
            return nil
        }

        storeInMemory(image, url: url, bucketPx: bucketPx)
        writeToDisk(data: data, to: fileURL)
        if await coordinator.recordDiskWrite() {
            Self.pruneDiskCache(at: diskDirectory, maxBytes: Self.maxDiskCacheBytes)
        }
        return image
    }

    private func storeInMemory(_ image: UIImage, url: URL, bucketPx: Int) {
        let key = Self.cacheKey(url: url, bucketPx: bucketPx) as NSString
        memoryCache.setObject(image, forKey: key, cost: Self.bitmapCost(image))
    }

    private func diskFileURL(for url: URL) -> URL {
        diskDirectory.appendingPathComponent(sha1Hex(url.absoluteString))
    }

    private func writeToDisk(data: Data, to fileURL: URL) {
        do {
            try FileManager.default.createDirectory(at: diskDirectory, withIntermediateDirectories: true)
            try data.write(to: fileURL, options: .atomic)
        } catch {
            // 磁盘缓存写入失败不影响展示
        }
    }

    private static func bitmapCost(_ image: UIImage) -> Int {
        if let cg = image.cgImage {
            return cg.bytesPerRow * cg.height
        }
        return Int(image.size.width * image.size.height * image.scale * image.scale * 4)
    }

    private static func decodeDownsampled(data: Data, maxPixelSize: Int) -> UIImage? {
        let sourceOptions: [CFString: Any] = [kCGImageSourceShouldCache: false]
        guard let source = CGImageSourceCreateWithData(data as CFData, sourceOptions as CFDictionary) else {
            return UIImage(data: data)
        }
        let thumbOptions: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceShouldCacheImmediately: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixelSize,
        ]
        if let cgImage = CGImageSourceCreateThumbnailAtIndex(source, 0, thumbOptions as CFDictionary) {
            return UIImage(cgImage: cgImage)
        }
        return UIImage(data: data)
    }

    private static func directorySize(at dir: URL) -> Int64 {
        guard let files = try? FileManager.default.contentsOfDirectory(
            at: dir,
            includingPropertiesForKeys: [.fileSizeKey]
        ) else {
            return 0
        }
        var total: Int64 = 0
        for file in files {
            let size = (try? file.resourceValues(forKeys: [.fileSizeKey]).fileSize) ?? 0
            total += Int64(size)
        }
        return total
    }

    private static func pruneDiskCache(at dir: URL, maxBytes: Int64) {
        guard let files = try? FileManager.default.contentsOfDirectory(
            at: dir,
            includingPropertiesForKeys: [.fileSizeKey, .contentModificationDateKey]
        ) else {
            return
        }
        var entries: [(url: URL, size: Int64, date: Date)] = []
        var total: Int64 = 0
        for file in files {
            let values = try? file.resourceValues(forKeys: [.fileSizeKey, .contentModificationDateKey])
            let size = Int64(values?.fileSize ?? 0)
            let date = values?.contentModificationDate ?? .distantPast
            entries.append((file, size, date))
            total += size
        }
        guard total > maxBytes else { return }
        let targetBytes = (maxBytes * 3) / 4
        for entry in entries.sorted(by: { $0.date < $1.date }) {
            if total <= targetBytes { break }
            try? FileManager.default.removeItem(at: entry.url)
            total -= entry.size
        }
    }

    private actor FetchCoordinator {
        private var inFlight: [String: Task<UIImage?, Never>] = [:]
        private var failedAt: [String: Int64] = [:]
        private var prefetchedKeys: Set<String> = []
        private var diskWrites = 0

        func obtainTask(
            key: String,
            urlKey: String,
            create: () -> Task<UIImage?, Never>
        ) -> Task<UIImage?, Never>? {
            if let existing = inFlight[key] {
                return existing
            }
            if let failed = failedAt[urlKey],
               nowMillis() - failed < ValoImageLoader.failureCooldownMillis {
                return nil
            }
            let task = create()
            inFlight[key] = task
            return task
        }

        func finishTask(key: String, urlKey: String, succeeded: Bool) {
            inFlight.removeValue(forKey: key)
            if succeeded {
                failedAt.removeValue(forKey: urlKey)
            } else {
                failedAt[urlKey] = nowMillis()
            }
        }

        func markPrefetched(key: String) -> Bool {
            prefetchedKeys.insert(key).inserted
        }

        func recordDiskWrite() -> Bool {
            diskWrites += 1
            return diskWrites % ValoImageLoader.pruneInterval == 0
        }

        func reset() {
            failedAt.removeAll()
            prefetchedKeys.removeAll()
        }
    }
}
