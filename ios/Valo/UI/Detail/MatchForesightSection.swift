import SwiftUI

struct ForesightSectionView: View {
    let foresight: ForesightUiState
    let main: Participant
    let guest: Participant

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("赛前前瞻")
                .font(.title3.weight(.semibold))
                .foregroundStyle(.primary)

            if foresight.loading {
                ValoCard {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 28)
                }
            } else if foresight.failed {
                ValoCard {
                    Text("前瞻数据加载失败")
                        .font(.body)
                        .foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 28)
                }
            } else {
                VStack(spacing: 12) {
                    if let fight = foresight.fight {
                        h2hCard(fight)
                    }
                    if !foresight.maps.isEmpty {
                        mapWinRateCard(foresight.maps)
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func h2hCard(_ fight: FightHistoryData) -> some View {
        StatsTableCard(title: "历史交手") {
            HStack(spacing: 12) {
                HStack(spacing: 6) {
                    Spacer(minLength: 0)
                    Text(main.displayName)
                        .font(.footnote.weight(.semibold))
                        .lineLimit(1)
                    TeamLogo(
                        path: main.icon,
                        size: 22,
                        cornerRadius: 6,
                        teamNames: [main.nameShort, main.nameMain]
                    )
                }
                .frame(maxWidth: .infinity)

                Text("\(fight.mainScoreCount?.win ?? 0) : \(fight.guestScoreCount?.win ?? 0)")
                    .font(.title3.weight(.bold))
                    .foregroundStyle(.primary)
                    .monospacedDigit()

                HStack(spacing: 6) {
                    TeamLogo(
                        path: guest.icon,
                        size: 22,
                        cornerRadius: 6,
                        teamNames: [guest.nameShort, guest.nameMain]
                    )
                    Text(guest.displayName)
                        .font(.footnote.weight(.semibold))
                        .lineLimit(1)
                    Spacer(minLength: 0)
                }
                .frame(maxWidth: .infinity)
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 10)

            StatsTableHeaderRow(
                title: "对手",
                columns: [("日期", 56), ("比分", 64), ("结果", 52)]
            )

            ForEach(Array(fight.matchList.enumerated()), id: \.element.id) { index, match in
                h2hRow(index: index, match: match)
            }
        }
    }

    @ViewBuilder
    private func h2hRow(index: Int, match: MatchItem) -> some View {
        if let versus = match.versus {
            let side = teamSide(versus: versus, team: main)
            if side != 0 {
                let teamScore = side == 1 ? versus.mainScore : versus.guestScore
                let oppScore = side == 1 ? versus.guestScore : versus.mainScore
                let won = versus.isMainWin == side
                let opponent = (side == 1 ? versus.guestCamp : versus.mainCamp)?.first

                HStack(spacing: 0) {
                    HStack(spacing: 8) {
                        TeamLogo(
                            path: opponent?.icon,
                            size: 22,
                            cornerRadius: 6,
                            teamNames: [opponent?.nameShort, opponent?.nameMain]
                        )
                        VStack(alignment: .leading, spacing: 1) {
                            Text(opponent?.displayName ?? "待定")
                                .font(.body)
                                .foregroundStyle(.primary)
                                .lineLimit(1)
                            Text(match.group?.nameMain ?? match.tournament?.nameMain ?? "")
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                        }
                        Spacer(minLength: 0)
                    }
                    .padding(.leading, 12)
                    .frame(maxWidth: .infinity)

                    StatsTableCell(
                        value: formatCnDate(epochToCNDate(match.startTime)),
                        width: 56,
                        isSecondary: true
                    )
                    StatsTableCell(
                        value: "\(teamScore ?? "0") : \(oppScore ?? "0")",
                        width: 64,
                        isSecondary: !won,
                        isEmphasized: won
                    )
                    Group {
                        if match.isFinished {
                            Text(won ? "胜" : "负")
                                .font(.footnote.weight(.semibold))
                                .foregroundStyle(won ? Color.accentColor : .secondary)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(
                                    won ? Color.accentColor.opacity(0.16) : Color(.systemGray5),
                                    in: Capsule()
                                )
                        } else {
                            StatusPill(status: match.status)
                        }
                    }
                    .frame(width: 52)
                }
                .frame(height: 44)
                .background(ValoStyle.tableZebra(index), in: Rectangle())
            }
        }
    }

    private func mapWinRateCard(_ maps: [MapRecord]) -> some View {
        StatsTableCard(title: "地图胜率") {
            StatsTableHeaderRow(
                title: "地图",
                columns: [(main.displayName, 72), (guest.displayName, 72)]
            )

            ForEach(Array(maps.enumerated()), id: \.element.id) { index, map in
                let mainBetter = map.mainWins * map.guestMatches > map.guestWins * map.mainMatches
                let guestBetter = map.guestWins * map.mainMatches > map.mainWins * map.guestMatches

                HStack(spacing: 0) {
                    HStack(spacing: 8) {
                        TeamLogo(path: map.icon, size: 22, cornerRadius: 5)
                        VStack(alignment: .leading, spacing: 1) {
                            Text(map.displayName)
                                .font(.body)
                                .foregroundStyle(.primary)
                                .lineLimit(1)
                            if let en = map.nameEn, !en.isEmpty, en != map.displayName {
                                Text(en)
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                                    .lineLimit(1)
                            }
                        }
                        Spacer(minLength: 0)
                    }
                    .padding(.leading, 12)
                    .frame(maxWidth: .infinity)

                    mapRateCell(wins: map.mainWins, matches: map.mainMatches, highlight: mainBetter)
                    mapRateCell(wins: map.guestWins, matches: map.guestMatches, highlight: guestBetter)
                }
                .frame(height: 44)
                .background(ValoStyle.tableZebra(index), in: Rectangle())
            }
        }
    }

    private func mapRateCell(wins: Int, matches: Int, highlight: Bool) -> some View {
        Text(percentText(wins: wins, total: matches))
            .font(.body.weight(highlight ? .semibold : .regular))
            .foregroundStyle(highlight ? Color.accentColor : (matches == 0 ? Color.secondary : Color.primary))
            .monospacedDigit()
            .frame(width: 72)
    }
}
