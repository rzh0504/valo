import SwiftUI

struct TournamentDetailView: View {
    let tournamentId: String
    let tournamentName: String

    @Environment(AppContainer.self) private var container
    @Environment(\.scenePhase) private var scenePhase
    @State private var viewModel: TournamentDetailViewModel?

    var body: some View {
        Group {
            if let vm = viewModel {
                content(vm)
            } else {
                ValoStyle.groupedBackground.ignoresSafeArea()
            }
        }
        .navigationTitle(viewModel?.tournamentName ?? tournamentName)
        .navigationBarTitleDisplayMode(.inline)
        .task {
            if viewModel == nil {
                let vm = TournamentDetailViewModel(
                    repository: container.repository,
                    tournamentId: tournamentId,
                    tournamentName: tournamentName
                )
                viewModel = vm
                vm.onAppear()
            } else {
                viewModel?.onResume()
            }
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active {
                viewModel?.onResume()
            }
        }
    }

    @ViewBuilder
    private func content(_ vm: TournamentDetailViewModel) -> some View {
        if vm.loading {
            LoadingPane(label: "正在获取赛事信息")
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(ValoStyle.groupedBackground)
        } else if let err = vm.error, vm.groups.isEmpty {
            ErrorPane(message: err) { vm.retry() }
                .background(ValoStyle.groupedBackground)
        } else {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 12) {
                    if !vm.stages.isEmpty {
                        stageTabs(vm)
                    }

                    if vm.selectedStageId != nil {
                        if vm.integralLoading && vm.integralGroups.isEmpty {
                            ProgressView()
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 20)
                        } else if !vm.integralGroups.isEmpty {
                            Text("积分榜")
                                .font(.title3.weight(.semibold))
                                .padding(.top, 4)

                            ForEach(vm.integralGroups) { group in
                                if let name = group.groupName, !name.isEmpty, !name.hasPrefix("默认") {
                                    Text(name)
                                        .font(.body.weight(.semibold))
                                        .foregroundStyle(Color.accentColor)
                                }
                                IntegralTableView(rows: group.rows)
                            }
                        }
                    }

                    Text("赛程")
                        .font(.title3.weight(.semibold))
                        .padding(.top, 4)

                    if vm.groups.isEmpty {
                        Text(vm.selectedStageId == nil ? "该赛事暂无比赛" : "该阶段暂无比赛")
                            .font(.body)
                            .foregroundStyle(.secondary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 40)
                    } else {
                        ForEach(vm.groups) { group in
                            HStack(spacing: 6) {
                                Text(group.isToday ? "今天" : formatCnDateWithWeekday(group.date))
                                    .font(.body.weight(.semibold))
                                    .foregroundStyle(Color.accentColor)
                                if group.isToday {
                                    Text(formatCnDateWithWeekday(group.date))
                                        .font(.body)
                                        .foregroundStyle(.secondary)
                                }
                            }
                            .padding(.vertical, 4)
                            .padding(.horizontal, 4)

                            ForEach(group.matches) { match in
                                NavigationLink(value: Route.match(match.id)) {
                                    MatchCard(item: match)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .padding(.horizontal, ValoStyle.pageHorizontalPadding)
                .padding(.top, 8)
                .padding(.bottom, 24)
            }
            .background(ValoStyle.groupedBackground)
            .refreshable { await vm.refresh() }
        }
    }

    private func stageTabs(_ vm: TournamentDetailViewModel) -> some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                stageChip("全部", selected: vm.selectedStageId == nil) {
                    vm.selectStage(nil)
                }
                ForEach(vm.stages) { stage in
                    stageChip(stage.name ?? "", selected: vm.selectedStageId == stage.id) {
                        vm.selectStage(stage.id)
                    }
                }
            }
            .padding(.vertical, 4)
        }
    }

    @ViewBuilder
    private func stageChip(_ label: String, selected: Bool, action: @escaping () -> Void) -> some View {
        if selected {
            Button(label, action: action)
                .font(.subheadline.weight(.semibold))
                .buttonStyle(.glassProminent)
                .controlSize(.small)
        } else {
            Button(label, action: action)
                .font(.subheadline)
                .buttonStyle(.glass)
                .controlSize(.small)
        }
    }
}

private struct IntegralTableView: View {
    let rows: [IntegralRow]

    var body: some View {
        ValoCard {
            VStack(spacing: 0) {
                HStack(spacing: 0) {
                    Spacer().frame(width: 50)
                    Text("队伍")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Text("胜")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .frame(width: 30)
                    Text("负")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .frame(width: 30)
                    Text("回合")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .frame(width: 46)
                }
                .padding(.horizontal, 14)
                .frame(height: 32)
                .background(ValoStyle.tableHeaderBand, in: Rectangle())

                ForEach(Array(rows.enumerated()), id: \.offset) { index, row in
                    HStack(spacing: 0) {
                        Text("\(index + 1)")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                            .monospacedDigit()
                            .frame(width: 22)

                        TeamLogo(
                            path: row.team?.icon,
                            size: 22,
                            cornerRadius: 5,
                            teamNames: [row.team?.nameShort, row.team?.nameMain]
                        )
                            .padding(.horizontal, 4)

                        Text(row.team?.displayName ?? "待定")
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(.primary)
                            .lineLimit(1)
                            .frame(maxWidth: .infinity, alignment: .leading)

                        Text("\(row.win)")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(Color.accentColor)
                            .monospacedDigit()
                            .frame(width: 30)

                        Text("\(row.lose)")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .monospacedDigit()
                            .frame(width: 30)

                        let diff = row.roundDiff
                        Text(diff > 0 ? "+\(diff)" : "\(diff)")
                            .font(.subheadline.weight(diff > 0 ? .semibold : .regular))
                            .foregroundStyle(diff > 0 ? Color.accentColor : .secondary)
                            .monospacedDigit()
                            .frame(width: 46)
                    }
                    .padding(.horizontal, 14)
                    .frame(height: 40)
                    .background(ValoStyle.tableZebra(index), in: Rectangle())
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: ValoStyle.cardCornerRadius, style: .continuous))
        }
    }
}
