import SwiftUI

struct HomeView: View {
    @Environment(AppContainer.self) private var container
    @Environment(\.scenePhase) private var scenePhase
    @State private var viewModel: HomeViewModel?
    @State private var nowMs: Int64 = nowMillis()
    @State private var showDelayedLoading = false

    var body: some View {
        Group {
            if let vm = viewModel {
                content(vm)
            } else {
                ValoStyle.groupedBackground.ignoresSafeArea()
            }
        }
        .navigationTitle("今天")
        .navigationBarTitleDisplayMode(.large)
        .task {
            if viewModel == nil {
                let vm = HomeViewModel(
                    repository: container.repository,
                    settingsStore: container.settingsStore
                )
                viewModel = vm
                vm.onAppear()
            } else {
                nowMs = nowMillis()
                viewModel?.onResume()
            }
        }
        .onAppear {
            if viewModel != nil {
                nowMs = nowMillis()
                viewModel?.onResume()
            }
        }
        .onChange(of: container.settingsStore.scheduleFilter) { _, _ in
            viewModel?.onFilterSettingsChanged()
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active {
                nowMs = nowMillis()
                viewModel?.onResume()
            }
        }
        .task(id: viewModel?.scheduled.isEmpty == false) {
            guard viewModel?.scheduled.isEmpty == false else { return }
            nowMs = nowMillis()
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(60))
                nowMs = nowMillis()
            }
        }
    }

    @ViewBuilder
    private func content(_ vm: HomeViewModel) -> some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 12) {
                Text(formatCnDateWithWeekday(vm.date))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .padding(.horizontal, 4)

                heroHeader(vm)

                if vm.error != nil && !vm.hasMatches && !vm.loading {
                    ErrorPane(message: vm.error ?? "网络请求失败，请下拉重试") {
                        vm.retry()
                    }
                    .padding(.top, 48)
                } else if vm.loading {
                    Group {
                        if showDelayedLoading {
                            LoadingPane(label: "正在获取赛程")
                                .padding(.vertical, 80)
                        } else {
                            Color.clear.frame(height: 160)
                        }
                    }
                    .task {
                        showDelayedLoading = false
                        try? await Task.sleep(for: .milliseconds(500))
                        showDelayedLoading = true
                    }
                } else if !vm.hasMatches {
                    emptyToday
                } else {
                    matchSections(vm)
                }
            }
            .padding(.horizontal, ValoStyle.pageHorizontalPadding)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .background(ValoStyle.groupedBackground)
        .refreshable {
            nowMs = nowMillis()
            await vm.refresh()
        }
    }

    private func heroHeader(_ vm: HomeViewModel) -> some View {
        GlassEffectContainer(spacing: 8) {
            HStack(spacing: 8) {
                summaryChip(label: "进行中", count: vm.live.count, selected: vm.filter == MatchStatus.live) {
                    vm.toggleFilter(MatchStatus.live)
                }
                summaryChip(label: "未开始", count: vm.scheduled.count, selected: vm.filter == MatchStatus.scheduled) {
                    vm.toggleFilter(MatchStatus.scheduled)
                }
                summaryChip(label: "已结束", count: vm.finished.count, selected: vm.filter == MatchStatus.finished) {
                    vm.toggleFilter(MatchStatus.finished)
                }
            }
        }
    }

    @ViewBuilder
    private func summaryChip(label: String, count: Int, selected: Bool, action: @escaping () -> Void) -> some View {
        let chipContent = HStack(spacing: 4) {
            Text(label).fontWeight(.semibold)
            Text("\(count)").monospacedDigit()
        }
        .font(.subheadline)

        if selected {
            Button(action: action) { chipContent }
                .buttonStyle(.glassProminent)
        } else {
            Button(action: action) { chipContent }
                .buttonStyle(.glass)
                .disabled(count == 0)
        }
    }

    private struct HomeSection: Identifiable {
        let status: Int
        let title: String
        let matches: [MatchItem]
        var id: Int { status }
    }

    @ViewBuilder
    private func matchSections(_ vm: HomeViewModel) -> some View {
        let sections: [HomeSection] = [
            HomeSection(status: MatchStatus.live, title: "进行中", matches: vm.live),
            HomeSection(status: MatchStatus.scheduled, title: "未开始", matches: vm.scheduled),
            HomeSection(status: MatchStatus.finished, title: "已结束", matches: vm.finished),
        ].filter { vm.filter == nil || $0.status == vm.filter }

        if sections.allSatisfy({ $0.matches.isEmpty }) {
            Text("该状态下今天没有比赛")
                .font(.body)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 40)
        } else {
            ForEach(sections) { section in
                if !section.matches.isEmpty {
                    sectionHeader(title: section.title, count: section.matches.count)
                    ForEach(section.matches) { match in
                        NavigationLink(value: Route.match(match.id)) {
                            MatchCard(item: match, showCountdown: true, nowMs: nowMs)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }

    private func sectionHeader(title: String, count: Int) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 6) {
            Text(title)
                .font(.title3.weight(.semibold))
                .foregroundStyle(.primary)
            Text("\(count)")
                .font(.footnote)
                .foregroundStyle(.secondary)
                .monospacedDigit()
        }
        .padding(.top, 8)
        .padding(.bottom, 2)
        .padding(.horizontal, 4)
    }

    private var emptyToday: some View {
        VStack(spacing: 4) {
            Text("今天没有比赛")
                .font(.title3)
                .foregroundStyle(.secondary)
            Text("近期比赛会显示在赛程中")
                .font(.body)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 96)
    }
}
