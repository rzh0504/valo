import SwiftUI

struct PlayerDetailView: View {
    let playerId: String
    let fallbackName: String
    let fallbackIcon: String

    @Environment(AppContainer.self) private var container
    @State private var viewModel: PlayerDetailViewModel?

    var body: some View {
        Group {
            if let vm = viewModel {
                content(vm)
            } else {
                ValoStyle.groupedBackground.ignoresSafeArea()
            }
        }
        .navigationTitle(viewModel?.displayName ?? (fallbackName.isEmpty ? "选手" : fallbackName))
        .navigationBarTitleDisplayMode(.inline)
        .task {
            if viewModel == nil {
                let vm = PlayerDetailViewModel(
                    repository: container.repository,
                    playerId: playerId,
                    fallbackName: fallbackName,
                    fallbackIcon: fallbackIcon
                )
                viewModel = vm
                vm.onAppear()
            }
        }
    }

    @ViewBuilder
    private func content(_ vm: PlayerDetailViewModel) -> some View {
        if vm.loading {
            LoadingPane(label: "正在获取选手资料")
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(ValoStyle.groupedBackground)
        } else if vm.failed && vm.base == nil {
            ErrorPane(message: "选手资料加载失败") { vm.retry() }
                .background(ValoStyle.groupedBackground)
        } else {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 14) {
                    headerCard(vm)

                    if let team = vm.base?.team, !team.id.isEmpty {
                        currentTeamCard(team)
                    }

                    if let stats = vm.careerStats, stats.matchCount > 0 || stats.acs != nil {
                        careerStatsSection(stats)
                    }

                    if let heroes = vm.heroData?.heroes, !heroes.isEmpty {
                        heroStatsSection(heroes)
                    }

                    if !vm.career.isEmpty {
                        careerHistorySection(vm.career)
                    }

                    if !vm.achievements.isEmpty {
                        achievementsSection(vm.achievements)
                    }

                    if vm.detailsLoading {
                        ProgressView()
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 16)
                    }
                }
                .padding(.horizontal, ValoStyle.pageHorizontalPadding)
                .padding(.top, 12)
                .padding(.bottom, 28)
            }
            .background(ValoStyle.groupedBackground)
            .refreshable { await vm.refresh() }
        }
    }

    private func headerCard(_ vm: PlayerDetailViewModel) -> some View {
        let base = vm.base
        return ValoCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 14) {
                    TeamLogo(path: vm.displayIcon, size: 60, isCircle: true)
                    VStack(alignment: .leading, spacing: 4) {
                        HStack(spacing: 6) {
                            Text(vm.displayName)
                                .font(.title3.weight(.bold))
                                .foregroundStyle(.primary)
                            if base?.isRetire == true {
                                statusBadge("退役")
                            } else if base?.isSub == true {
                                statusBadge("替补")
                            } else if base?.isInactive == true {
                                statusBadge("非活跃")
                            }
                        }

                        let realNames = [base?.realName, base?.realNameEn]
                            .compactMap { $0?.trimmingCharacters(in: .whitespaces) }
                            .filter { !$0.isEmpty && $0 != vm.displayName }
                        if !realNames.isEmpty {
                            Text(realNames.joined(separator: " · "))
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }

                        let meta = [base?.nationality, base?.birth, base?.position, base?.role]
                            .compactMap { $0?.trimmingCharacters(in: .whitespaces) }
                            .filter { !$0.isEmpty }
                        if !meta.isEmpty {
                            Text(meta.joined(separator: " · "))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                    Spacer()
                }

                if let bio = base?.bio.trimmingCharacters(in: .whitespacesAndNewlines), !bio.isEmpty {
                    Text(bio)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(16)
        }
    }

    private func statusBadge(_ text: String) -> some View {
        Text(text)
            .font(.caption2.weight(.medium))
            .foregroundStyle(.secondary)
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background(Color(.systemGray5), in: Capsule())
    }

    private func currentTeamCard(_ team: TeamRef) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("所属战队")
                .font(.footnote)
                .foregroundStyle(.secondary)
                .padding(.horizontal, 4)

            NavigationLink(
                value: Route.teamInfo(
                    teamId: team.id,
                    name: team.name ?? "",
                    short: team.short ?? "",
                    icon: team.icon ?? ""
                )
            ) {
                ValoCard {
                    HStack(spacing: 12) {
                        TeamLogo(
                            path: team.icon,
                            size: 36,
                            cornerRadius: 8,
                            teamNames: [team.short, team.name]
                        )
                        VStack(alignment: .leading, spacing: 2) {
                            Text(team.name ?? team.short ?? "战队")
                                .font(.body.weight(.semibold))
                                .foregroundStyle(.primary)
                            if let short = team.short, !short.isEmpty, short != team.name {
                                Text(short)
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        Spacer()
                        Image(systemName: "chevron.right")
                            .font(.caption)
                            .foregroundStyle(.tertiary)
                    }
                    .padding(.horizontal, 14)
                    .padding(.vertical, 12)
                }
            }
            .buttonStyle(.plain)
        }
    }

    private func careerStatsSection(_ stats: PlayerCareerStats) -> some View {
        let tiles: [(String, String, String)] = [
            (
                "场次胜率",
                percentText(wins: stats.matchWinCount, total: stats.matchCount),
                "\(stats.matchWinCount)/\(stats.matchCount)"
            ),
            (
                "回合胜率",
                percentText(wins: stats.roundWinCount, total: stats.roundCount),
                "\(stats.roundWinCount)/\(stats.roundCount)"
            ),
            ("ACS", stats.acs.map { formatFixed($0, decimals: 1) } ?? "—", ""),
            ("ADR", stats.adr.map { formatFixed($0, decimals: 1) } ?? "—", ""),
            ("K/D", stats.kd.map { formatFixed($0, decimals: 2) } ?? "—", ""),
            ("KAST", stats.kast.map { "\(formatFixed($0, decimals: 1))%" } ?? "—", ""),
        ]

        return VStack(alignment: .leading, spacing: 8) {
            Text("生涯数据（S 级赛事）")
                .font(.footnote)
                .foregroundStyle(.secondary)
                .padding(.horizontal, 4)

            ValoCard {
                LazyVGrid(
                    columns: [
                        GridItem(.flexible(), spacing: 10),
                        GridItem(.flexible(), spacing: 10),
                        GridItem(.flexible(), spacing: 10),
                    ],
                    spacing: 10
                ) {
                    ForEach(Array(tiles.enumerated()), id: \.offset) { _, tile in
                        VStack(alignment: .leading, spacing: 2) {
                            Text(tile.0)
                                .font(.caption)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                            Text(tile.1)
                                .font(.body.weight(.semibold))
                                .foregroundStyle(.primary)
                                .monospacedDigit()
                                .lineLimit(1)
                            if !tile.2.isEmpty {
                                Text(tile.2)
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                                    .monospacedDigit()
                                    .lineLimit(1)
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 8)
                        .background(
                            Color(.systemGray5),
                            in: RoundedRectangle(cornerRadius: 12, style: .continuous)
                        )
                    }
                }
                .padding(14)
            }
        }
    }

    private func heroStatsSection(_ heroes: [PlayerHeroStat]) -> some View {
        StatsTableCard(title: "特工数据（近三个月）") {
            StatsTableHeaderRow(
                title: "特工",
                columns: [("回合", 48), ("ACS", 52), ("ADR", 52), ("K/D/A", 74)]
            )
            ForEach(Array(heroes.prefix(10).enumerated()), id: \.offset) { index, item in
                HStack(spacing: 0) {
                    HStack(spacing: 8) {
                        TeamLogo(path: item.hero?.icon, size: 22, cornerRadius: 5)
                        Text(item.hero?.displayName ?? "—")
                            .font(.subheadline)
                            .foregroundStyle(.primary)
                            .lineLimit(1)
                        Spacer(minLength: 0)
                    }
                    .padding(.leading, 12)
                    .frame(maxWidth: .infinity)

                    StatsTableCell(value: "\(item.rounds)", width: 48, isSecondary: true)
                    StatsTableCell(
                        value: item.acs.map { formatFixed($0, decimals: 0) } ?? "—",
                        width: 52
                    )
                    StatsTableCell(
                        value: item.adr.map { formatFixed($0, decimals: 0) } ?? "—",
                        width: 52,
                        isSecondary: true
                    )
                    StatsTableCell(
                        value: "\(item.kills)/\(item.deaths)/\(item.assists)",
                        width: 74,
                        isSecondary: true
                    )
                }
                .frame(height: 38)
                .background(ValoStyle.tableZebra(index), in: Rectangle())
            }
        }
    }

    private func careerHistorySection(_ history: [PlayerCareer]) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("职业生涯")
                .font(.footnote)
                .foregroundStyle(.secondary)
                .padding(.horizontal, 4)

            ValoCard {
                VStack(spacing: 0) {
                    ForEach(Array(history.enumerated()), id: \.offset) { index, entry in
                        let team = entry.team
                        let period = [entry.startDate, entry.endDate ?? "至今"]
                            .compactMap { $0?.trimmingCharacters(in: .whitespaces) }
                            .filter { !$0.isEmpty }
                            .joined(separator: " – ")
                        let row = HStack(spacing: 10) {
                            TeamLogo(
                                path: team?.icon,
                                size: 30,
                                cornerRadius: 7,
                                teamNames: [team?.short, team?.name]
                            )
                            VStack(alignment: .leading, spacing: 2) {
                                Text(team?.name ?? team?.short ?? "未知战队")
                                    .font(.subheadline.weight(.medium))
                                    .foregroundStyle(.primary)
                                if !period.isEmpty {
                                    Text(period)
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                        .monospacedDigit()
                                }
                            }
                            Spacer()
                            if !entry.roleLabel.isEmpty {
                                Text(entry.roleLabel)
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            if let tId = team?.id, !tId.isEmpty {
                                Image(systemName: "chevron.right")
                                    .font(.caption)
                                    .foregroundStyle(.tertiary)
                            }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .background(ValoStyle.tableZebra(index), in: Rectangle())

                        if let team, !team.id.isEmpty {
                            NavigationLink(
                                value: Route.teamInfo(
                                    teamId: team.id,
                                    name: team.name ?? "",
                                    short: team.short ?? "",
                                    icon: team.icon ?? ""
                                )
                            ) {
                                row
                            }
                            .buttonStyle(.plain)
                        } else {
                            row
                        }
                    }
                }
                .clipShape(RoundedRectangle(cornerRadius: ValoStyle.cardCornerRadius, style: .continuous))
            }
        }
    }

    private func achievementsSection(_ items: [PlayerAchievement]) -> some View {
        StatsTableCard(title: "赛事成绩") {
            StatsTableHeaderRow(
                title: "赛事",
                columns: [("名次", 60), ("战绩", 64)]
            )
            ForEach(Array(items.prefix(20).enumerated()), id: \.offset) { index, item in
                let matchId = item.lastMatch?.matchId ?? ""
                let row = HStack(spacing: 0) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(item.group?.nameMain ?? "")
                            .font(.subheadline)
                            .foregroundStyle(.primary)
                            .lineLimit(2)
                        if let date = item.date, !date.isEmpty {
                            Text(String(date.prefix { $0 != " " }))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                                .monospacedDigit()
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.leading, 12)

                    StatsTableCell(
                        value: (item.ranking?.isEmpty == false) ? item.ranking! : "—",
                        width: 60,
                        isEmphasized: item.ranking?.contains("1") == true || item.ranking?.contains("冠") == true
                    )
                    StatsTableCell(
                        value: item.matchCount > 0
                            ? "\(item.matchWinCount)胜\(max(0, item.matchCount - item.matchWinCount))负"
                            : "—",
                        width: 64,
                        isSecondary: true
                    )
                }
                .padding(.vertical, 8)
                .background(ValoStyle.tableZebra(index), in: Rectangle())

                if !matchId.isEmpty {
                    NavigationLink(value: Route.match(matchId)) {
                        row
                    }
                    .buttonStyle(.plain)
                } else {
                    row
                }
            }
        }
    }
}
