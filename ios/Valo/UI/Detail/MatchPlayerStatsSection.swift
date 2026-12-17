import SwiftUI

struct StatColumn: Sendable {
    let label: String
    let width: CGFloat

    init(_ label: String, width: CGFloat = 68) {
        self.label = label
        self.width = width
    }
}

struct StatsRow: Identifiable, Sendable {
    let id: String
    let playerId: String
    let playerIcon: String
    let heroIcons: [String?]
    let name: String
    let cells: [String]
}

let mapStatColumns: [StatColumn] = [
    StatColumn("K/D/A"),
    StatColumn("首杀/首死"),
    StatColumn("ACS"),
    StatColumn("ADR"),
    StatColumn("KAST"),
    StatColumn("HS"),
]

let fullStatColumns: [StatColumn] = mapStatColumns + [StatColumn("回合")]

private func statText(_ value: Double?, percent: Bool = false) -> String {
    guard let value, value > 0 else { return "—" }
    return formatFixed(value, decimals: 0) + (percent ? "%" : "")
}

func mapTeamRows(_ map: MapRoundData, main: Bool) -> [StatsRow] {
    map.players
        .filter { $0.isMain == main }
        .sorted { ($0.acs ?? 0) > ($1.acs ?? 0) }
        .enumerated()
        .map { idx, p in
            let name = p.career?.idName?.trimmingCharacters(in: .whitespaces).isEmpty == false
                ? (p.career?.idName ?? "")
                : (p.player?.realName ?? "")
            return StatsRow(
                id: p.player?.id ?? "m_\(idx)_\(name)",
                playerId: p.player?.id ?? "",
                playerIcon: p.player?.icon ?? "",
                heroIcons: [p.hero?.icon],
                name: name,
                cells: [
                    "\(p.kills)/\(p.deaths)/\(p.assists)",
                    "\(p.fk)/\(p.fd)",
                    statText(p.acs),
                    statText(p.adr),
                    statText(p.kast, percent: true),
                    statText(p.hs, percent: true),
                ]
            )
        }
}

func fullTeamRows(_ all: [PlayerMatchStats], main: Bool) -> [StatsRow] {
    all
        .filter { $0.isMain == main }
        .sorted { ($0.acs ?? 0) > ($1.acs ?? 0) }
        .enumerated()
        .map { idx, p in
            let name = p.career?.idName?.trimmingCharacters(in: .whitespaces).isEmpty == false
                ? (p.career?.idName ?? "")
                : (p.player?.realName ?? "")
            return StatsRow(
                id: p.player?.id ?? "f_\(idx)_\(name)",
                playerId: p.player?.id ?? "",
                playerIcon: p.player?.icon ?? "",
                heroIcons: p.hero.map(\.icon),
                name: name,
                cells: [
                    "\(p.kills)/\(p.deaths)/\(p.assists)",
                    "\(p.fk)/\(p.fd)",
                    statText(p.acs),
                    statText(p.adr),
                    statText(p.kast, percent: true),
                    statText(p.hs, percent: true),
                    String(p.rounds),
                ]
            )
        }
}

/// 单队数据卡：固定左侧选手列 + 右侧可横向滚动的数据列 + 斑马行
struct TeamStatsCardView: View {
    let team: RoundTeam?
    let score: String?
    let columns: [StatColumn]
    let rows: [StatsRow]

    var body: some View {
        ValoCard {
            VStack(spacing: 0) {
                HStack(spacing: 8) {
                    TeamLogo(
                        path: team?.icon,
                        size: 22,
                        cornerRadius: 6,
                        teamNames: [team?.short, team?.name]
                    )
                    Text(team?.short ?? team?.name ?? "队伍")
                        .font(.body.weight(.bold))
                        .foregroundStyle(.primary)
                        .lineLimit(1)
                    Spacer()
                    if let score {
                        Text(score)
                            .font(.body.weight(.bold))
                            .foregroundStyle(.primary)
                            .monospacedDigit()
                    }
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 10)

                HStack(alignment: .top, spacing: 0) {
                    // 固定左侧「选手」列
                    VStack(spacing: 0) {
                        Text("选手")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                            .padding(.leading, 12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .frame(height: 32)
                            .background(ValoStyle.tableHeaderBand, in: Rectangle())

                        ForEach(Array(rows.enumerated()), id: \.element.id) { index, row in
                            let playerCell = HStack(spacing: 6) {
                                ZStack(alignment: .leading) {
                                    ForEach(Array(row.heroIcons.prefix(3).enumerated()), id: \.offset) { j, icon in
                                        TeamLogo(path: icon, size: 18, cornerRadius: 5)
                                            .offset(x: CGFloat(j * 12))
                                            .zIndex(Double(-j))
                                    }
                                }
                                .frame(width: 40, alignment: .leading)

                                Text(row.name)
                                    .font(.footnote)
                                    .foregroundStyle(.primary)
                                    .lineLimit(2)
                                Spacer(minLength: 0)
                            }
                            .padding(.leading, 12)
                            .frame(height: 36)
                            .background(ValoStyle.tableZebra(index), in: Rectangle())

                            if !row.playerId.isEmpty {
                                NavigationLink(
                                    value: Route.player(
                                        playerId: row.playerId,
                                        name: row.name,
                                        icon: row.playerIcon
                                    )
                                ) {
                                    playerCell
                                }
                                .buttonStyle(.plain)
                            } else {
                                playerCell
                            }
                        }
                    }
                    .frame(width: 132)

                    // 右侧横向滚动数据列
                    ScrollView(.horizontal, showsIndicators: false) {
                        VStack(spacing: 0) {
                            HStack(spacing: 0) {
                                ForEach(Array(columns.enumerated()), id: \.offset) { _, col in
                                    StatsTableCell(value: col.label, width: col.width, isHeader: true)
                                }
                            }
                            .frame(height: 32)
                            .background(ValoStyle.tableHeaderBand, in: Rectangle())

                            ForEach(Array(rows.enumerated()), id: \.element.id) { index, row in
                                HStack(spacing: 0) {
                                    ForEach(Array(row.cells.enumerated()), id: \.offset) { cellIdx, value in
                                        let colWidth = cellIdx < columns.count ? columns[cellIdx].width : 68
                                        StatsTableCell(value: value, width: colWidth)
                                    }
                                }
                                .frame(height: 36)
                                .background(ValoStyle.tableZebra(index), in: Rectangle())
                            }
                        }
                    }
                }
                .padding(.bottom, 6)
            }
            .clipShape(RoundedRectangle(cornerRadius: ValoStyle.cardCornerRadius, style: .continuous))
        }
    }
}
