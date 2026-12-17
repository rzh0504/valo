import SwiftUI

struct TeamDetailView: View {
    let teamId: String
    let name: String
    let short: String
    let icon: String

    @Environment(AppContainer.self) private var container
    @State private var viewModel: TeamDetailViewModel?
    @State private var selectedRosterTab = 0

    var body: some View {
        Group {
            if let vm = viewModel {
                content(vm)
            } else {
                ValoStyle.groupedBackground.ignoresSafeArea()
            }
        }
        .navigationTitle(viewModel?.displayTitle ?? (name.isEmpty ? "战队" : name))
        .navigationBarTitleDisplayMode(.inline)
        .task {
            if viewModel == nil {
                let vm = TeamDetailViewModel(
                    repository: container.repository,
                    teamId: teamId,
                    name: name,
                    short: short,
                    icon: icon
                )
                viewModel = vm
                vm.onAppear()
            }
        }
    }

    @ViewBuilder
    private func content(_ vm: TeamDetailViewModel) -> some View {
        if vm.loading {
            LoadingPane(label: "正在获取战队资料")
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(ValoStyle.groupedBackground)
        } else if vm.failed && vm.base == nil {
            ErrorPane(message: "战队资料加载失败") { vm.retry() }
                .background(ValoStyle.groupedBackground)
        } else {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 14) {
                    headerCard(vm)

                    if let stats = vm.stats {
                        statsCard(stats)
                    }

                    recentMatchesSection(vm)

                    if let roster = vm.roster {
                        rosterSection(roster)
                    }

                    if !vm.rewards.isEmpty {
                        rewardsSection(vm)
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

    private func headerCard(_ vm: TeamDetailViewModel) -> some View {
        ValoCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 14) {
                    TeamLogo(
                        path: vm.displayIcon,
                        size: 56,
                        cornerRadius: 12,
                        teamNames: [vm.base?.nameShort, vm.base?.nameMain, vm.fallbackShort, vm.fallbackName]
                    )
                    VStack(alignment: .leading, spacing: 4) {
                        Text(vm.displayTitle)
                            .font(.title3.weight(.bold))
                            .foregroundStyle(.primary)
                        let subParts = [vm.displayShort, vm.base?.zoneName, vm.base?.city]
                            .compactMap { $0?.trimmingCharacters(in: .whitespaces) }
                            .filter { !$0.isEmpty }
                        if !subParts.isEmpty {
                            Text(subParts.joined(separator: " · "))
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                        if let est = vm.base?.establishDate, !est.isEmpty {
                            Text("成立时间：\(est)")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                    Spacer()
                }

                if let desc = vm.base?.describe?.trimmingCharacters(in: .whitespacesAndNewlines), !desc.isEmpty {
                    Text(desc)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(16)
        }
    }

    private func statsCard(_ stats: TeamStats) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("近期数据")
                .font(.footnote)
                .foregroundStyle(.secondary)
                .padding(.horizontal, 4)

            ValoCard {
                VStack(spacing: 0) {
                    HStack(spacing: 0) {
                        statSummaryCell(
                            title: "大场胜率",
                            value: percentText(wins: stats.matchWinCount, total: stats.matchCount),
                            sub: "\(stats.matchWinCount)胜 \(max(0, stats.matchCount - stats.matchWinCount))负"
                        )
                        Divider().frame(height: 36)
                        statSummaryCell(
                            title: "小局胜率",
                            value: percentText(wins: stats.gameWinCount, total: stats.gameCount),
                            sub: "\(stats.gameWinCount)胜 \(max(0, stats.gameCount - stats.gameWinCount))负"
                        )
                    }
                    .padding(.vertical, 14)

                    if !stats.mapStats.isEmpty {
                        StatsTableHeaderRow(
                            title: "地图",
                            columns: [("场次", 56), ("胜负", 64), ("胜率", 56)]
                        )
                        ForEach(Array(stats.mapStats.enumerated()), id: \.element.id) { index, map in
                            HStack(spacing: 0) {
                                HStack(spacing: 8) {
                                    TeamLogo(path: map.icon, size: 22, cornerRadius: 5)
                                    Text(map.displayName)
                                        .font(.subheadline)
                                        .foregroundStyle(.primary)
                                        .lineLimit(1)
                                    Spacer(minLength: 0)
                                }
                                .padding(.leading, 12)
                                .frame(maxWidth: .infinity)

                                StatsTableCell(value: "\(map.games)", width: 56, isSecondary: true)
                                StatsTableCell(
                                    value: "\(map.wins)-\(max(0, map.games - map.wins))",
                                    width: 64,
                                    isSecondary: true
                                )
                                StatsTableCell(
                                    value: percentText(wins: map.wins, total: map.games),
                                    width: 56,
                                    isEmphasized: map.games > 0 && map.wins * 2 >= map.games
                                )
                            }
                            .frame(height: 38)
                            .background(ValoStyle.tableZebra(index), in: Rectangle())
                        }
                    }
                }
                .clipShape(RoundedRectangle(cornerRadius: ValoStyle.cardCornerRadius, style: .continuous))
            }
        }
    }

    private func statSummaryCell(title: String, value: String, sub: String) -> some View {
        VStack(spacing: 3) {
            Text(title)
                .font(.caption)
                .foregroundStyle(.secondary)
            Text(value)
                .font(.title3.weight(.bold))
                .foregroundStyle(Color.accentColor)
                .monospacedDigit()
            Text(sub)
                .font(.caption2)
                .foregroundStyle(.secondary)
                .monospacedDigit()
        }
        .frame(maxWidth: .infinity)
    }

    private func recentMatchesSection(_ vm: TeamDetailViewModel) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("近期比赛")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                Spacer()
                NavigationLink(
                    value: Route.teamSchedule(
                        teamId: vm.teamId,
                        name: vm.displayTitle,
                        short: vm.displayShort,
                        icon: vm.displayIcon
                    )
                ) {
                    HStack(spacing: 2) {
                        Text("全部赛程")
                            .font(.footnote.weight(.medium))
                        Image(systemName: "chevron.right")
                            .font(.caption2)
                    }
                    .foregroundStyle(Color.accentColor)
                }
            }
            .padding(.horizontal, 4)

            if !vm.recentMatches.isEmpty {
                ValoCard {
                    VStack(spacing: 0) {
                        StatsTableHeaderRow(
                            title: "对手",
                            columns: [("日期", 56), ("比分", 60), ("结果", 48)]
                        )
                        ForEach(Array(vm.recentMatches.enumerated()), id: \.element.id) { index, row in
                            NavigationLink(value: Route.match(row.matchId)) {
                                HStack(spacing: 0) {
                                    HStack(spacing: 8) {
                                        TeamLogo(
                                            path: row.opponent?.icon,
                                            size: 22,
                                            cornerRadius: 5,
                                            teamNames: [row.opponent?.nameShort, row.opponent?.nameMain]
                                        )
                                        VStack(alignment: .leading, spacing: 1) {
                                            Text(row.opponent?.displayName ?? "待定")
                                                .font(.subheadline)
                                                .foregroundStyle(.primary)
                                                .lineLimit(1)
                                            if !row.eventLabel.isEmpty {
                                                Text(row.eventLabel)
                                                    .font(.caption2)
                                                    .foregroundStyle(.secondary)
                                                    .lineLimit(1)
                                            }
                                        }
                                        Spacer(minLength: 0)
                                    }
                                    .padding(.leading, 12)
                                    .frame(maxWidth: .infinity)

                                    StatsTableCell(
                                        value: formatCnDate(epochToCNDate(row.startTime)),
                                        width: 56,
                                        isSecondary: true
                                    )
                                    StatsTableCell(
                                        value: "\(row.ownScore) : \(row.oppScore)",
                                        width: 60,
                                        isSecondary: row.won != true,
                                        isEmphasized: row.won == true
                                    )
                                    Group {
                                        if let won = row.won {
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
                                            Text("—")
                                                .font(.footnote)
                                                .foregroundStyle(.secondary)
                                        }
                                    }
                                    .frame(width: 48)
                                }
                                .frame(height: 44)
                                .background(ValoStyle.tableZebra(index), in: Rectangle())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .clipShape(RoundedRectangle(cornerRadius: ValoStyle.cardCornerRadius, style: .continuous))
                }
            }
        }
    }

    private func rosterSection(_ roster: TeamRoster) -> some View {
        let tabs: [(String, [RosterMember])] = [
            ("现役", roster.active),
            ("教练组", roster.organization),
            ("前成员", roster.former),
        ].filter { !$0.1.isEmpty }

        return Group {
            if !tabs.isEmpty {
                let idx = min(selectedRosterTab, tabs.count - 1)
                let members = tabs[idx].1
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("选手名单")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                        Spacer()
                        if tabs.count > 1 {
                            HStack(spacing: 6) {
                                ForEach(Array(tabs.enumerated()), id: \.offset) { i, tab in
                                    Button {
                                        selectedRosterTab = i
                                    } label: {
                                        Text(tab.0)
                                            .font(.caption.weight(i == idx ? .semibold : .regular))
                                            .foregroundStyle(i == idx ? Color.white : Color.secondary)
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 4)
                                            .background(
                                                i == idx ? Color.accentColor : Color(.systemGray5),
                                                in: Capsule()
                                            )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 4)

                    ValoCard {
                        VStack(spacing: 0) {
                            ForEach(Array(members.enumerated()), id: \.offset) { mIdx, member in
                                let personId = member.person?.id ?? ""
                                let displayName = member.career?.idName?.trimmingCharacters(in: .whitespaces).isEmpty == false
                                    ? (member.career?.idName ?? "")
                                    : (member.person?.name ?? "选手")
                                let rowView = HStack(spacing: 10) {
                                    TeamLogo(path: member.person?.icon, size: 36, isCircle: true)
                                    VStack(alignment: .leading, spacing: 2) {
                                        HStack(spacing: 6) {
                                            Text(displayName)
                                                .font(.body.weight(.medium))
                                                .foregroundStyle(.primary)
                                            if member.isSub {
                                                Text("替补")
                                                    .font(.caption2)
                                                    .foregroundStyle(.secondary)
                                                    .padding(.horizontal, 6)
                                                    .padding(.vertical, 2)
                                                    .background(Color(.systemGray5), in: Capsule())
                                            }
                                            if member.isInactive {
                                                Text("非活跃")
                                                    .font(.caption2)
                                                    .foregroundStyle(.secondary)
                                                    .padding(.horizontal, 6)
                                                    .padding(.vertical, 2)
                                                    .background(Color(.systemGray5), in: Capsule())
                                            }
                                        }
                                        let role = member.career?.roleLabel ?? ""
                                        let sub = [role, member.joinDate]
                                            .compactMap { $0?.trimmingCharacters(in: .whitespaces) }
                                            .filter { !$0.isEmpty }
                                            .joined(separator: " · ")
                                        if !sub.isEmpty {
                                            Text(sub)
                                                .font(.caption)
                                                .foregroundStyle(.secondary)
                                        }
                                    }
                                    Spacer()
                                    if !personId.isEmpty {
                                        Image(systemName: "chevron.right")
                                            .font(.caption)
                                            .foregroundStyle(.tertiary)
                                    }
                                }
                                .padding(.horizontal, 14)
                                .padding(.vertical, 10)
                                .background(ValoStyle.tableZebra(mIdx), in: Rectangle())

                                if !personId.isEmpty {
                                    NavigationLink(
                                        value: Route.player(
                                            playerId: personId,
                                            name: displayName,
                                            icon: member.person?.icon ?? ""
                                        )
                                    ) {
                                        rowView
                                    }
                                    .buttonStyle(.plain)
                                } else {
                                    rowView
                                }
                            }
                        }
                        .clipShape(RoundedRectangle(cornerRadius: ValoStyle.cardCornerRadius, style: .continuous))
                    }
                }
            }
        }
    }

    private func rewardsSection(_ vm: TeamDetailViewModel) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("赛事名次")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                Spacer()
                if vm.rewards.count > 5 {
                    NavigationLink(
                        value: Route.teamRewards(teamId: vm.teamId, name: vm.displayTitle)
                    ) {
                        HStack(spacing: 2) {
                            Text("查看全部 (\(vm.rewards.count))")
                                .font(.footnote.weight(.medium))
                            Image(systemName: "chevron.right")
                                .font(.caption2)
                        }
                        .foregroundStyle(Color.accentColor)
                    }
                }
            }
            .padding(.horizontal, 4)

            ValoCard {
                VStack(spacing: 0) {
                    TeamRewardTableHeader()
                    ForEach(Array(vm.rewards.prefix(5).enumerated()), id: \.element.id) { index, reward in
                        TeamRewardRowView(reward: reward, index: index)
                    }
                }
                .clipShape(RoundedRectangle(cornerRadius: ValoStyle.cardCornerRadius, style: .continuous))
            }
        }
    }
}
