import SwiftUI

struct TeamScheduleView: View {
    let teamId: String
    let name: String
    let short: String
    let icon: String

    @Environment(AppContainer.self) private var container
    @State private var viewModel: TeamScheduleViewModel?

    private let statusOptions: [(Int, String)] = [
        (0, "全部"),
        (MatchStatus.live, "进行中"),
        (MatchStatus.scheduled, "未开始"),
        (MatchStatus.finished, "已结束"),
    ]

    var body: some View {
        Group {
            if let vm = viewModel {
                content(vm)
            } else {
                ValoStyle.groupedBackground.ignoresSafeArea()
            }
        }
        .navigationTitle("\(name.isEmpty ? "战队" : name)赛程")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            if viewModel == nil {
                let vm = TeamScheduleViewModel(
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
    private func content(_ vm: TeamScheduleViewModel) -> some View {
        if vm.loading && vm.groups.isEmpty {
            LoadingPane(label: "正在获取战队赛程")
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(ValoStyle.groupedBackground)
        } else if let err = vm.error, vm.groups.isEmpty {
            ErrorPane(message: err) { vm.retry() }
                .background(ValoStyle.groupedBackground)
        } else {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 12) {
                    statusRow(vm)

                    if !vm.tabs.isEmpty {
                        tournamentRow(vm)
                    }

                    if vm.groups.isEmpty {
                        VStack(spacing: 10) {
                            Text(vm.hasActiveFilters ? "当前筛选条件下暂无比赛" : "暂无比赛记录")
                                .font(.body)
                                .foregroundStyle(.secondary)
                            if vm.hasActiveFilters {
                                Button("重置筛选") { vm.resetFilters() }
                                    .buttonStyle(.glass)
                            }
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 56)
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

                        if vm.selectedTabId == nil && !vm.endReached {
                            Button {
                                vm.loadMore()
                            } label: {
                                if vm.loadingMore {
                                    ProgressView()
                                } else {
                                    Text("加载更早比赛")
                                        .font(.subheadline.weight(.medium))
                                }
                            }
                            .buttonStyle(.glass)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 8)
                        }
                    }
                }
                .padding(.horizontal, ValoStyle.pageHorizontalPadding)
                .padding(.top, 8)
                .padding(.bottom, 24)
            }
            .background(ValoStyle.groupedBackground)
            .searchable(
                text: Binding(
                    get: { vm.query },
                    set: { vm.updateQuery($0) }
                ),
                prompt: "搜索对手或赛事"
            )
            .refreshable { await vm.refresh() }
        }
    }

    private func statusRow(_ vm: TeamScheduleViewModel) -> some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(statusOptions, id: \.0) { code, label in
                    chip(label, selected: vm.statusFilter == code) {
                        vm.selectStatus(code)
                    }
                }
            }
            .padding(.vertical, 2)
        }
    }

    private func tournamentRow(_ vm: TeamScheduleViewModel) -> some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                chip("全部赛事", selected: vm.selectedTabId == nil) {
                    vm.selectTab(nil)
                }
                ForEach(vm.tabs) { tab in
                    chip(tab.label, selected: vm.selectedTabId == tab.tournamentId) {
                        vm.selectTab(tab.tournamentId)
                    }
                }
            }
            .padding(.vertical, 2)
        }
    }

    @ViewBuilder
    private func chip(_ label: String, selected: Bool, action: @escaping () -> Void) -> some View {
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
