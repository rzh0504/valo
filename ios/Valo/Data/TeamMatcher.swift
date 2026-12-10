import Foundation

/// 队伍在一场对阵中的位置：1 主队 · 2 客队 · 0 不在场。
/// 优先按跨场次稳定的战队 ID 匹配，其次队标，最后忽略大小写匹配队名/简称。
func teamSide(
    versus: VersusInfo?,
    teamId: String?,
    icons: [String] = [],
    names: [String] = []
) -> Int {
    guard let versus else { return 0 }
    let normalizedId = teamId?.trimmingCharacters(in: .whitespacesAndNewlines)
    let validId = (normalizedId?.isEmpty == false) ? normalizedId : nil
    let normalizedIcons = Set(icons.filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty })
    let normalizedNames = Set(
        names
            .filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
            .map { $0.lowercased() }
    )

    func same(_ a: Participant) -> Bool {
        if let validId, let aId = a.id, aId == validId { return true }
        if let icon = a.icon, normalizedIcons.contains(icon) { return true }
        if normalizedNames.isEmpty { return false }
        let candidates = [a.nameMain, a.nameShort]
            .compactMap { $0 }
            .filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
            .map { $0.lowercased() }
        return candidates.contains(where: { normalizedNames.contains($0) })
    }

    if let main = versus.mainCamp?.first, same(main) { return 1 }
    if let guest = versus.guestCamp?.first, same(guest) { return 2 }
    return 0
}

func teamSide(versus: VersusInfo?, team: Participant) -> Int {
    teamSide(
        versus: versus,
        teamId: team.id,
        icons: [team.icon].compactMap { $0 },
        names: [team.nameMain, team.nameShort].compactMap { $0 }
    )
}
