import Foundation

struct ReleaseInfo: Sendable, Equatable {
    /// 不含 v 前缀的版本号，如 1.0.14
    let version: String
    /// Release 页面地址
    let url: String
}

/// 语义化比较点分版本号：candidate 比 current 新时返回 true；容忍 v 前缀与位数不足
func isNewerVersion(current: String, candidate: String) -> Bool {
    func parse(_ v: String) -> [Int] {
        var trimmed = v.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.hasPrefix("v") || trimmed.hasPrefix("V") {
            trimmed.removeFirst()
        }
        return trimmed.split(separator: ".").map { Int($0) ?? 0 }
    }
    let a = parse(current)
    let b = parse(candidate)
    let count = max(a.count, b.count)
    for i in 0..<count {
        let x = i < a.count ? a[i] : 0
        let y = i < b.count ? b[i] : 0
        if x != y { return y > x }
    }
    return false
}

/// 通过 GitHub Releases 检查新版本；官方 API 失败后回落镜像
final class UpdateChecker: Sendable {
    private let repo: String
    private let session: URLSession

    init(repo: String = "rzh0504/valo") {
        self.repo = repo
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 8
        config.timeoutIntervalForResource = 12
        self.session = URLSession(configuration: config)
    }

    func latestRelease() async throws -> ReleaseInfo {
        let endpoints = [
            "https://api.github.com/repos/\(repo)/releases/latest",
            "https://gh-proxy.com/https://api.github.com/repos/\(repo)/releases/latest",
        ]
        var lastError: Error?
        for endpoint in endpoints {
            do {
                return try await requestLatest(endpoint)
            } catch is CancellationError {
                throw CancellationError()
            } catch {
                lastError = error
            }
        }
        throw lastError ?? ApiError(message: "无可用检查更新接口")
    }

    private func requestLatest(_ endpoint: String) async throws -> ReleaseInfo {
        guard let url = URL(string: endpoint) else {
            throw ApiError(message: "无效的检查更新地址")
        }
        var req = URLRequest(url: url)
        req.setValue("valo-app", forHTTPHeaderField: "User-Agent")
        let (data, response) = try await session.data(for: req)
        guard let http = response as? HTTPURLResponse, (200..<300).contains(http.statusCode) else {
            let code = (response as? HTTPURLResponse)?.statusCode ?? 0
            throw ApiError(message: "HTTP \(code)")
        }
        struct TagPayload: Decodable {
            let tagName: String?
            enum CodingKeys: String, CodingKey {
                case tagName = "tag_name"
            }
        }
        let payload = try JSONDecoder().decode(TagPayload.self, from: data)
        guard var tag = payload.tagName, !tag.isEmpty else {
            throw ApiError(message: "响应缺少 tag_name")
        }
        if tag.hasPrefix("v") || tag.hasPrefix("V") {
            tag.removeFirst()
        }
        return ReleaseInfo(version: tag, url: "https://github.com/\(repo)/releases/latest")
    }
}
