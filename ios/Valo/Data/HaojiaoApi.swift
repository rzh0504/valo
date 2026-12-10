import Foundation

struct ApiError: Error, LocalizedError {
    let message: String
    var errorDescription: String? { message }
}

/// 号角（web.haojiao.cc）无畏契约分区 API 客户端。
/// 请求需携带 5 个自定义头，签名为 SHA1(SALT + nonce + timestamp)；
/// Content-Type 为 text/plain 的响应是 AES-192-CBC 加密的 Base64 文本，
/// key 固定 24 字节，IV 取 key 前 16 字节，PKCS7 填充。
final class HaojiaoApi: Sendable {
    static let base = "https://api.haojiao.cc"
    static let gameId = "t2Ud5pOQlscKLbRC"
    static let version = "1.52.159"

    private static let salt = "N61P#=Pf$yz=fwFZa)U8"
    private static let keyData = Data("B-:9bzB8K%~q{Au?^>Pfl*)k".utf8)
    private static let nonceLength = 10
    private static let nonceChars = Array("abcdefghijklmnopqrstuvwxyz0123456789")

    private let session: URLSession

    init(session: URLSession? = nil) {
        if let session {
            self.session = session
        } else {
            let config = URLSessionConfiguration.default
            config.timeoutIntervalForRequest = 15
            config.timeoutIntervalForResource = 30
            self.session = URLSession(configuration: config)
        }
    }

    /// 相对路径 → 完整图片地址（图片资源在 files 域名下）
    static func imageUrl(_ path: String?) -> URL? {
        guard let path = path?.trimmingCharacters(in: .whitespacesAndNewlines), !path.isEmpty else {
            return nil
        }
        if path.hasPrefix("http") {
            return URL(string: path)
        }
        return URL(string: "https://files.haojiao.cc\(path)")
    }

    /// 比赛列表（POST，按时间窗口 [startTime, endTime) 过滤）
    func matchList(_ request: MatchListRequest) async throws -> MatchListData {
        try await postJson("\(Self.base)/wiki/api/v1/match/list_visitor", body: request)
    }

    /// 比赛总览
    func battleDetail(matchId: String) async throws -> MatchItem {
        let data: BattleDetailData = try await get(
            "\(Self.base)/wiki/api/v1/match/battle_detail",
            query: [
                URLQueryItem(name: "match_id", value: matchId),
                URLQueryItem(name: "platform", value: "web"),
            ]
        )
        guard let match = data.match else {
            throw ApiError(message: "响应数据为空")
        }
        return match
    }

    /// 逐回合明细
    func roundData(matchId: String) async throws -> RoundData {
        try await get(
            "\(Self.base)/wiki/api/v1/match/get_valorant_round",
            query: [URLQueryItem(name: "match_id", value: matchId)]
        )
    }

    /// 前瞻 · 历史交手记录
    func fightHistory(matchId: String) async throws -> FightHistoryData {
        try await get(
            "\(Self.base)/wiki/api/v1/foresight/fight_big_match",
            query: [URLQueryItem(name: "match_id", value: matchId)]
        )
    }

    /// 前瞻 · 地图胜率
    func mapForesight(matchId: String) async throws -> [MapRecord] {
        try await get(
            "\(Self.base)/wiki/api/v1/foresight/valorant_map",
            query: [URLQueryItem(name: "match_id", value: matchId)]
        )
    }

    /// 全地图列表（map_status=1 为当前竞技图池）
    func valorantMaps() async throws -> [GameMap] {
        try await get("\(Self.base)/wiki/api/v1/game/valorant_map", query: [])
    }

    /// 赛事列表（POST）
    func tournamentList(_ request: TournamentListRequest) async throws -> TournamentListData {
        try await postJson("\(Self.base)/wiki/api/v1/tournament/list", body: request)
    }

    // MARK: - 内部请求构造与解密

    private func get<T: Decodable>(_ urlString: String, query: [URLQueryItem]) async throws -> T {
        guard var components = URLComponents(string: urlString) else {
            throw ApiError(message: "无效的请求地址")
        }
        if !query.isEmpty {
            components.queryItems = query
        }
        guard let url = components.url else {
            throw ApiError(message: "无效的请求地址")
        }
        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        return try await exec(req)
    }

    private func postJson<B: Encodable, T: Decodable>(_ urlString: String, body: B) async throws -> T {
        guard let url = URL(string: urlString) else {
            throw ApiError(message: "无效的请求地址")
        }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = try JSONEncoder().encode(body)
        return try await exec(req)
    }

    private func exec<T: Decodable>(_ request: URLRequest) async throws -> T {
        var req = request
        let ts = String(nowMillis())
        let nonce = String((0..<Self.nonceLength).map { _ in Self.nonceChars.randomElement()! })
        let sign = sha1Hex(Self.salt + nonce + ts)

        req.setValue(ts, forHTTPHeaderField: "x-hj-timestamp")
        req.setValue(nonce, forHTTPHeaderField: "x-hj-nonce")
        req.setValue("web", forHTTPHeaderField: "x-hj-os")
        req.setValue(sign, forHTTPHeaderField: "x-hj-sign")
        req.setValue(Self.version, forHTTPHeaderField: "x-hj-version")

        let (data, response) = try await session.data(for: req)
        guard let http = response as? HTTPURLResponse else {
            throw ApiError(message: "无效的 HTTP 响应")
        }
        guard (200..<300).contains(http.statusCode) else {
            throw ApiError(message: "HTTP \(http.statusCode)")
        }

        let contentType = http.value(forHTTPHeaderField: "Content-Type") ?? ""
        let payloadData: Data
        if contentType.localizedCaseInsensitiveContains("text/plain") {
            let base64Text = String(decoding: data, as: UTF8.self)
            let cipherText = try decodeBase64(base64Text)
            payloadData = try aesCbcDecrypt(key: Self.keyData, data: cipherText)
        } else {
            payloadData = data
        }

        let envelope = try JSONDecoder().decode(ApiEnvelope<T>.self, from: payloadData)
        guard envelope.code == 200 else {
            throw ApiError(message: "业务码 \(envelope.code)")
        }
        guard let result = envelope.data else {
            throw ApiError(message: "响应数据为空")
        }
        return result
    }
}
