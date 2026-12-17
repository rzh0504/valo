import SwiftUI

struct MatchDetailView: View {
    let matchId: String

    @Environment(AppContainer.self) private var container
    @Environment(\.openURL) private var openURL
    @State private var viewModel: MatchDetailViewModel?
    @State private var selectedMapTab: Int = 0

    var body: some View {
        Group {
            if let vm = viewModel {
                content(vm)
            } else {
                ValoStyle.groupedBackground.ignoresSafeArea()
            }
        }
        .navigationTitle("比赛详情")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            if viewModel == nil {
                let vm = MatchDetailViewModel(repository: container.repository, matchId: matchId)
                viewModel = vm
                vm.onAppear()
            }
        }
    }

    @ViewBuilder
    private func content(_ vm: MatchDetailViewModel) -> some View {
        if vm.loading {
            LoadingPane(label: "正在加载详情")
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(ValoStyle.groupedBackground)
        } else if let err = vm.error {
            ErrorPane(message: err) { vm.retry() }
                .background(ValoStyle.groupedBackground)
        } else if let item = vm.item {
            ScrollView {
                LazyVStack(spacing: 12) {
                    headerSection(item)

                    if item.status == MatchStatus.scheduled,
                       let foresight = vm.foresight,
                       let main = item.versus?.mainCamp?.first,
                       let guest = item.versus?.guestCamp?.first {
                        ForesightSectionView(foresight: foresight, main: main, guest: guest)
                            .padding(.top, 12)
                    }

                    if !vm.round.list.isEmpty || !vm.round.all.isEmpty {
                        MatchMapsSectionView(
                            round: vm.round,
                            selectedTab: $selectedMapTab,
                            mainSeriesScore: item.versus?.mainScore,
                            guestSeriesScore: item.versus?.guestScore
                        )
                    } else if item.status == MatchStatus.scheduled {
                        Text("比赛开始后可查看地图与选手数据")
                            .font(.body)
                            .foregroundStyle(.secondary)
                            .padding(.top, 4)
                    }

                    if !item.links.isEmpty {
                        linksSection(item.links)
                    }
                }
                .padding(.horizontal, ValoStyle.pageHorizontalPadding)
                .padding(.top, 12)
                .padding(.bottom, 28)
            }
            .background(ValoStyle.groupedBackground)
            .refreshable {
                await vm.refresh()
            }
            .onChange(of: vm.round) { _, _ in
                selectedMapTab = 0
            }
        }
    }

    private func headerSection(_ item: MatchItem) -> some View {
        let versus = item.versus
        let main = versus?.mainCamp?.first
        let guest = versus?.guestCamp?.first
        let tournamentLabel = item.group?.nameMain ?? item.tournament?.nameMain ?? ""
        let stageParts = [
            item.stage?.name,
            item.scheduleName?.trimmingCharacters(in: .whitespaces).isEmpty == false ? item.scheduleName : nil,
        ].compactMap { $0 }

        let tournamentId = item.tournament?.id?.trimmingCharacters(in: .whitespaces) ?? ""
        return VStack(spacing: 0) {
            if !tournamentId.isEmpty && !tournamentLabel.isEmpty {
                NavigationLink(value: Route.tournament(id: tournamentId, name: tournamentLabel)) {
                    HStack(spacing: 4) {
                        Text(tournamentLabel)
                            .font(.title3.weight(.semibold))
                            .foregroundStyle(.primary)
                            .multilineTextAlignment(.center)
                        Image(systemName: "chevron.right")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(.secondary)
                    }
                }
                .buttonStyle(.plain)
            } else {
                Text(tournamentLabel)
                    .font(.title3.weight(.semibold))
                    .foregroundStyle(.primary)
                    .multilineTextAlignment(.center)
            }

            if !stageParts.isEmpty {
                Text(stageParts.joined(separator: " · "))
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .padding(.top, 2)
            }

            HStack(alignment: .center, spacing: 0) {
                teamBlock(main, winner: item.isFinished && versus?.isMainWin == 1)
                scoreBlock(item)
                    .frame(width: 112)
                teamBlock(guest, winner: item.isFinished && versus?.isMainWin == 2)
            }
            .padding(.top, 20)

            HStack(spacing: 10) {
                StatusPill(status: item.status)
                Text(formatFullTime(item.startTime))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .monospacedDigit()
                Text("BO\(item.boNum)")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            .padding(.top, 20)
        }
        .frame(maxWidth: .infinity)
    }

    @ViewBuilder
    private func teamBlock(_ participant: Participant?, winner: Bool) -> some View {
        let block = VStack(spacing: 8) {
            TeamLogo(
                path: participant?.icon,
                size: 60,
                isCircle: true,
                teamNames: [participant?.nameShort, participant?.nameMain]
            )
            Text(participant?.nameMain ?? "待定")
                .font(.body)
                .fontWeight(winner ? .bold : .regular)
                .foregroundStyle(winner ? Color.accentColor : Color.primary)
                .multilineTextAlignment(.center)
                .lineLimit(2)
        }
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 4)

        if let p = participant, let teamId = p.id, !teamId.isEmpty {
            NavigationLink(
                value: Route.teamInfo(
                    teamId: teamId,
                    name: p.nameMain ?? p.displayName,
                    short: p.nameShort ?? "",
                    icon: p.icon ?? ""
                )
            ) {
                block
            }
            .buttonStyle(.plain)
        } else {
            block
        }
    }

    @ViewBuilder
    private func scoreBlock(_ item: MatchItem) -> some View {
        let versus = item.versus
        let showScore = (item.isLive || item.isFinished) && (versus?.mainCamp?.isEmpty == false)
        if showScore, let versus {
            HStack(spacing: 0) {
                Text(versus.mainScore ?? "0")
                    .font(.title.weight(item.isFinished && versus.isMainWin == 1 ? .bold : .regular))
                    .foregroundStyle(item.isFinished && versus.isMainWin == 1 ? Color.accentColor : Color.primary)
                Text(" : ")
                    .font(.title3)
                    .foregroundStyle(.secondary)
                Text(versus.guestScore ?? "0")
                    .font(.title.weight(item.isFinished && versus.isMainWin == 2 ? .bold : .regular))
                    .foregroundStyle(item.isFinished && versus.isMainWin == 2 ? Color.accentColor : Color.primary)
            }
            .monospacedDigit()
        } else {
            Text("vs")
                .font(.title2)
                .foregroundStyle(.secondary)
        }
    }

    private func linksSection(_ links: [LinkInfo]) -> some View {
        var seen = Set<String>()
        let uniqueLinks = links.filter { seen.insert(($0.desc ?? "") + ($0.url ?? "")).inserted }

        return VStack(alignment: .leading, spacing: 8) {
            Divider()
                .padding(.vertical, 4)
            Text("相关链接")
                .font(.footnote)
                .foregroundStyle(.secondary)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(Array(uniqueLinks.enumerated()), id: \.offset) { _, link in
                        Button {
                            if let urlStr = link.url, let url = URL(string: urlStr) {
                                openURL(url)
                            }
                        } label: {
                            HStack(spacing: 4) {
                                Text(link.desc ?? "链接")
                                    .font(.footnote)
                                    .lineLimit(1)
                                Image(systemName: "arrow.up.right.square")
                                    .font(.caption2)
                            }
                            .foregroundStyle(.secondary)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(Color(.systemGray5), in: Capsule())
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
