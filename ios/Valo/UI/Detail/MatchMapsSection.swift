import SwiftUI

private let roundGroupSize = 12

/// 网格总格数：完赛按实际回合数，未完赛补空位到整组 12
func gridCellCount(_ map: MapRoundData) -> Int {
    let size = map.rounds.count
    if map.isEnd || size == 0 { return size }
    return ((size + roundGroupSize - 1) / roundGroupSize) * roundGroupSize
}

struct MatchMapsSectionView: View {
    let round: RoundData
    @Binding var selectedTab: Int
    let mainSeriesScore: String?
    let guestSeriesScore: String?

    @Namespace private var tabNamespace

    private var mapOffset: Int { round.all.isEmpty ? 0 : 1 }
    private var tabCount: Int { round.list.count + mapOffset }
    private var fullMatchIndex: Int { round.all.isEmpty ? -1 : 0 }

    private var tabLabels: [String] {
        var labels: [String] = []
        if !round.all.isEmpty {
            labels.append("全场数据")
        }
        for (i, mapData) in round.list.enumerated() {
            let name = mapData.map?.displayName ?? ""
            labels.append(name.isEmpty ? "地图 \(i + 1)" : name)
        }
        return labels
    }

    var body: some View {
        if tabCount > 0 {
            let clampedIndex = min(max(selectedTab, 0), tabCount - 1)
            VStack(alignment: .leading, spacing: 12) {
                Text("比赛数据")
                    .font(.title3.weight(.semibold))
                    .foregroundStyle(.primary)
                    .padding(.top, 12)

                mapTabBar(labels: tabLabels, selectedIndex: clampedIndex)
                    .frame(maxWidth: .infinity)

                if clampedIndex == fullMatchIndex {
                    let first = round.list.first
                    TeamStatsCardView(
                        team: first?.mainTeam,
                        score: mainSeriesScore,
                        columns: fullStatColumns,
                        rows: fullTeamRows(round.all, main: true)
                    )
                    TeamStatsCardView(
                        team: first?.guestTeam,
                        score: guestSeriesScore,
                        columns: fullStatColumns,
                        rows: fullTeamRows(round.all, main: false)
                    )
                } else {
                    let map = round.list[clampedIndex - mapOffset]
                    MapPanelView(map: map)
                    TeamStatsCardView(
                        team: map.mainTeam,
                        score: map.mainScore.map { String($0.total) },
                        columns: mapStatColumns,
                        rows: mapTeamRows(map, main: true)
                    )
                    TeamStatsCardView(
                        team: map.guestTeam,
                        score: map.guestScore.map { String($0.total) },
                        columns: mapStatColumns,
                        rows: mapTeamRows(map, main: false)
                    )
                }
            }
        }
    }

    private func mapTabBar(labels: [String], selectedIndex: Int) -> some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 0) {
                ForEach(Array(labels.enumerated()), id: \.offset) { index, label in
                    let isSelected = index == selectedIndex
                    Button {
                        withAnimation(.spring(response: 0.28, dampingFraction: 0.85)) {
                            selectedTab = index
                        }
                    } label: {
                        Text(label)
                            .font(.subheadline.weight(isSelected ? .semibold : .regular))
                            .foregroundStyle(isSelected ? Color.white : Color.secondary)
                            .padding(.horizontal, 14)
                            .frame(height: 32)
                            .background {
                                if isSelected {
                                    Capsule()
                                        .fill(Color.accentColor)
                                        .matchedGeometryEffect(id: "mapTabIndicator", in: tabNamespace)
                                }
                            }
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(3)
            .background(Color(.systemGray5), in: Capsule())
        }
    }
}

private struct MapPanelView: View {
    let map: MapRoundData

    var body: some View {
        ValoCard {
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .firstTextBaseline) {
                    Text(map.map?.displayName.isEmpty == false ? (map.map?.displayName ?? "地图") : "地图")
                        .font(.title3.weight(.bold))
                        .foregroundStyle(.primary)
                    Spacer()
                    Text("\(map.mainScore?.total ?? 0) : \(map.guestScore?.total ?? 0)")
                        .font(.title2.weight(.bold))
                        .foregroundStyle(.primary)
                        .monospacedDigit()
                }

                if let en = map.map?.nameEn, !en.isEmpty {
                    Text(en)
                        .font(.body)
                        .foregroundStyle(.secondary)
                }

                if map.isOvertime {
                    Text("加时赛")
                        .font(.footnote)
                        .foregroundStyle(Color.accentColor)
                        .padding(.top, 4)
                }

                if !map.rounds.isEmpty {
                    RoundGridView(map: map)
                        .padding(.top, 14)
                    RoundGridLegendView(showUnplayed: !map.isEnd)
                        .padding(.top, 10)
                }
            }
            .padding(16)
        }
    }
}

private struct RoundGridView: View {
    let map: MapRoundData
    private let cellSize: CGFloat = 20

    var body: some View {
        let total = gridCellCount(map)
        ScrollView(.horizontal, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 4) {
                // 回合号
                HStack(spacing: 2) {
                    Color.clear.frame(width: 64, height: 10)
                    ForEach(0..<total, id: \.self) { i in
                        if i > 0 && i % roundGroupSize == 0 {
                            Spacer().frame(width: 6)
                        }
                        Text("\(i + 1)")
                            .font(.system(size: 8))
                            .foregroundStyle(.secondary)
                            .monospacedDigit()
                            .frame(width: cellSize)
                    }
                }

                roundTeamRow(team: map.mainTeam, total: total, teamId: 1)
                roundTeamRow(team: map.guestTeam, total: total, teamId: 2)
            }
        }
    }

    private func roundTeamRow(team: RoundTeam?, total: Int, teamId: Int) -> some View {
        HStack(spacing: 2) {
            HStack(spacing: 6) {
                TeamLogo(
                    path: team?.icon,
                    size: 20,
                    cornerRadius: 5,
                    teamNames: [team?.short, team?.name]
                )
                Text(team?.short ?? team?.name ?? "")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .frame(width: 38, alignment: .leading)
            }
            .frame(width: 64, alignment: .leading)

            ForEach(0..<total, id: \.self) { i in
                if i > 0 && i % roundGroupSize == 0 {
                    Spacer().frame(width: 6)
                }
                let entry = i < map.rounds.count ? map.rounds[i] : nil
                roundCell(entry: entry, teamId: teamId)
            }
        }
    }

    @ViewBuilder
    private func roundCell(entry: RoundEntry?, teamId: Int) -> some View {
        let shape = RoundedRectangle(cornerRadius: 3, style: .continuous)
        if entry == nil || entry?.winTeam == 0 {
            shape
                .stroke(Color(.tertiaryLabel), lineWidth: 1)
                .frame(width: cellSize, height: cellSize)
        } else if entry?.winTeam != teamId {
            shape
                .fill(Color(.systemGray5))
                .frame(width: cellSize, height: cellSize)
        } else if let entry {
            let bg: Color = switch entry.winCamp {
            case 1: ValoStyle.defenseWinColor
            case 2: ValoStyle.attackWinColor
            default: Color.accentColor
            }
            ZStack {
                shape.fill(bg)
                WinModeIcon(mode: entry.mode, tint: .white)
                    .frame(width: 12, height: 12)
            }
            .frame(width: cellSize, height: cellSize)
        }
    }
}

private struct RoundGridLegendView: View {
    let showUnplayed: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 5) {
            HStack(spacing: 12) {
                legendCell(color: ValoStyle.defenseWinColor, label: "防守胜")
                legendCell(color: ValoStyle.attackWinColor, label: "进攻胜")
                legendCell(color: Color(.systemGray5), label: "落败")
                if showUnplayed {
                    HStack(spacing: 4) {
                        RoundedRectangle(cornerRadius: 3, style: .continuous)
                            .stroke(Color(.tertiaryLabel), lineWidth: 1)
                            .frame(width: 10, height: 10)
                        Text("未赛")
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            HStack(spacing: 12) {
                legendIcon(mode: 3, label: "歼灭")
                legendIcon(mode: 2, label: "引爆")
                legendIcon(mode: 4, label: "拆除")
                legendIcon(mode: 1, label: "时间耗尽")
            }
        }
    }

    private func legendCell(color: Color, label: String) -> some View {
        HStack(spacing: 4) {
            RoundedRectangle(cornerRadius: 3, style: .continuous)
                .fill(color)
                .frame(width: 10, height: 10)
            Text(label)
                .font(.caption2)
                .foregroundStyle(.secondary)
        }
    }

    private func legendIcon(mode: Int, label: String) -> some View {
        HStack(spacing: 4) {
            WinModeIcon(mode: mode, tint: .secondary)
                .frame(width: 11, height: 11)
            Text(label)
                .font(.caption2)
                .foregroundStyle(.secondary)
        }
    }
}

/// 获胜方式小图标：1 时间耗尽 · 2 引爆 · 3 歼灭 · 4 拆除
private struct WinModeIcon: View {
    let mode: Int
    let tint: Color

    var body: some View {
        Canvas { context, size in
            let w = size.width
            let h = size.height
            let stroke = StrokeStyle(lineWidth: w * 0.11, lineCap: .round)

            switch mode {
            case 2: // 引爆（爆能器）
                var bodyPath = Path()
                bodyPath.move(to: CGPoint(x: w * 0.38, y: h * 0.82))
                bodyPath.addLine(to: CGPoint(x: w * 0.38, y: h * 0.40))
                bodyPath.addQuadCurve(
                    to: CGPoint(x: w * 0.62, y: h * 0.40),
                    control: CGPoint(x: w * 0.50, y: h * 0.12)
                )
                bodyPath.addLine(to: CGPoint(x: w * 0.62, y: h * 0.82))
                bodyPath.closeSubpath()
                context.fill(bodyPath, with: .color(tint))

                let baseRect = CGRect(x: w * 0.24, y: h * 0.82, width: w * 0.52, height: h * 0.14)
                context.fill(Path(roundedRect: baseRect, cornerRadius: w * 0.06), with: .color(tint))

            case 4: // 拆除（剪线钳）
                var blade1 = Path()
                blade1.move(to: CGPoint(x: w * 0.14, y: h * 0.08))
                blade1.addLine(to: CGPoint(x: w * 0.50, y: h * 0.56))
                context.stroke(blade1, with: .color(tint), style: stroke)

                var blade2 = Path()
                blade2.move(to: CGPoint(x: w * 0.86, y: h * 0.08))
                blade2.addLine(to: CGPoint(x: w * 0.50, y: h * 0.56))
                context.stroke(blade2, with: .color(tint), style: stroke)

                let r = w * 0.13
                let leftRing = CGRect(x: w * 0.30 - r, y: h * 0.82 - r, width: r * 2, height: r * 2)
                let rightRing = CGRect(x: w * 0.70 - r, y: h * 0.82 - r, width: r * 2, height: r * 2)
                context.stroke(Path(ellipseIn: leftRing), with: .color(tint), style: stroke)
                context.stroke(Path(ellipseIn: rightRing), with: .color(tint), style: stroke)

            case 1: // 时间耗尽（沙漏）
                var topTri = Path()
                topTri.move(to: CGPoint(x: w * 0.20, y: h * 0.10))
                topTri.addLine(to: CGPoint(x: w * 0.80, y: h * 0.10))
                topTri.addLine(to: CGPoint(x: w * 0.50, y: h * 0.50))
                topTri.closeSubpath()
                context.fill(topTri, with: .color(tint))

                var botTri = Path()
                botTri.move(to: CGPoint(x: w * 0.20, y: h * 0.90))
                botTri.addLine(to: CGPoint(x: w * 0.80, y: h * 0.90))
                botTri.addLine(to: CGPoint(x: w * 0.50, y: h * 0.50))
                botTri.closeSubpath()
                context.fill(botTri, with: .color(tint))

            default: // 歼灭（交叉剑）
                var line1 = Path()
                line1.move(to: CGPoint(x: w * 0.16, y: h * 0.12))
                line1.addLine(to: CGPoint(x: w * 0.84, y: h * 0.88))
                context.stroke(line1, with: .color(tint), style: stroke)

                var line2 = Path()
                line2.move(to: CGPoint(x: w * 0.84, y: h * 0.12))
                line2.addLine(to: CGPoint(x: w * 0.16, y: h * 0.88))
                context.stroke(line2, with: .color(tint), style: stroke)
            }
        }
    }
}
