import SwiftUI

struct TournamentListView: View {
    @Environment(AppContainer.self) private var container
    @Environment(\.scenePhase) private var scenePhase
    @State private var viewModel: TournamentListViewModel?
    @State private var showFilterSheet = false

    var body: some View {
        Group {
            if let vm = viewModel {
                content(vm)
            } else {
                ValoStyle.groupedBackground.ignoresSafeArea()
            }
        }
        .navigationTitle("赛事")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    showFilterSheet = true
                } label: {
                    Image(systemName: "line.3.horizontal.decrease")
                        .foregroundStyle((viewModel?.filterActive == true) ? Color.accentColor : Color.primary)
                }
                .accessibilityLabel("筛选")
            }
        }
        .sheet(isPresented: $showFilterSheet) {
            if let vm = viewModel {
                TournamentFilterSheet(viewModel: vm)
            }
        }
        .task {
            if viewModel == nil {
                let vm = TournamentListViewModel(
                    repository: container.repository,
                    settingsStore: container.settingsStore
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
    private func content(_ vm: TournamentListViewModel) -> some View {
        if vm.loading {
            skeletonList
        } else if let err = vm.error, vm.items.isEmpty {
            ScrollView {
                ErrorPane(message: err) { vm.retry() }
                    .padding(.top, 80)
            }
            .background(ValoStyle.groupedBackground)
            .refreshable { await vm.refresh() }
        } else {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 12) {
                    if vm.groups.isEmpty {
                        Text(vm.filterActive ? "当前筛选条件下暂无赛事" : "暂无赛事")
                            .font(.body)
                            .foregroundStyle(.secondary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 64)
                    } else {
                        ForEach(vm.groups) { group in
                            Text("\(group.year) 年")
                                .font(.body.weight(.semibold))
                                .foregroundStyle(Color.accentColor)
                                .padding(.top, 6)
                                .padding(.horizontal, 4)

                            ForEach(group.tournaments) { item in
                                let title = item.group?.nameMain?.trimmingCharacters(in: .whitespaces).isEmpty == false
                                    ? (item.group?.nameMain ?? "")
                                    : (item.name ?? "赛事")
                                NavigationLink(value: Route.tournament(id: item.id, name: title)) {
                                    TournamentRowCard(item: item)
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

    private var skeletonList: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 12) {
                Capsule()
                    .fill(ValoStyle.skeletonFill)
                    .frame(width: 64, height: 16)
                    .padding(.top, 6)
                ForEach(0..<5, id: \.self) { _ in
                    ValoCard {
                        HStack(spacing: 12) {
                            RoundedRectangle(cornerRadius: 10, style: .continuous)
                                .fill(ValoStyle.skeletonFill)
                                .frame(width: 44, height: 44)
                            VStack(alignment: .leading, spacing: 8) {
                                Capsule().fill(ValoStyle.skeletonFill).frame(width: 180, height: 16)
                                Capsule().fill(ValoStyle.skeletonFill).frame(width: 120, height: 13)
                            }
                            Spacer()
                        }
                        .padding(14)
                    }
                }
            }
            .padding(.horizontal, ValoStyle.pageHorizontalPadding)
            .padding(.top, 8)
        }
        .background(ValoStyle.groupedBackground)
    }
}

private struct TournamentRowCard: View {
    let item: TournamentItem

    private var displayName: String {
        if let g = item.group?.nameMain?.trimmingCharacters(in: .whitespaces), !g.isEmpty {
            return g
        }
        return item.name ?? "赛事"
    }

    private var dateRangeText: String {
        guard item.startDate > 0 else { return "" }
        let start = formatCnDate(epochToCNDate(item.startDate))
        if item.endDate > 0 && item.endDate != item.startDate {
            return "\(start) – \(formatCnDate(epochToCNDate(item.endDate)))"
        }
        return start
    }

    var body: some View {
        ValoCard {
            HStack(spacing: 12) {
                TeamLogo(path: item.icon, size: 44, cornerRadius: 10)

                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 6) {
                        Text(displayName)
                            .font(.body.weight(.semibold))
                            .foregroundStyle(.primary)
                            .lineLimit(2)
                        Spacer(minLength: 0)
                        if item.status == MatchStatus.live {
                            StatusPill(status: MatchStatus.live)
                        }
                    }

                    HStack(spacing: 6) {
                        if let level = item.level, !level.isEmpty {
                            Text("\(level)级")
                                .font(.caption2.weight(.semibold))
                                .foregroundStyle(Color.accentColor)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(Color.accentColor.opacity(0.14), in: Capsule())
                        }
                        if let zone = item.zoneName, !zone.isEmpty {
                            Text(zone)
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                        }
                        if !dateRangeText.isEmpty {
                            Text(dateRangeText)
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                                .monospacedDigit()
                                .lineLimit(1)
                        }
                    }

                    if let bonus = item.totalBonus?.trimmingCharacters(in: .whitespaces), !bonus.isEmpty {
                        Text("总奖金 \(bonus)")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
        }
    }
}

private struct TournamentFilterSheet: View {
    @Environment(\.dismiss) private var dismiss
    let viewModel: TournamentListViewModel

    private let statusOptions: [(Int, String)] = [
        (0, "全部"),
        (MatchStatus.live, "进行中"),
        (MatchStatus.scheduled, "未开始"),
        (MatchStatus.finished, "已结束"),
    ]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    filterRow(title: "赛区") {
                        chip("全部", selected: viewModel.zone == TournamentZones.all) {
                            viewModel.selectZone(TournamentZones.all)
                        }
                        ForEach(tournamentZoneOptions) { opt in
                            chip(opt.label, selected: viewModel.zone == opt.zone) {
                                viewModel.selectZone(opt.zone)
                            }
                        }
                    }

                    filterRow(title: "等级") {
                        chip("全部", selected: viewModel.level == nil) {
                            viewModel.selectLevel(nil)
                        }
                        ForEach(tournamentLevels, id: \.self) { lv in
                            chip("\(lv) 级", selected: viewModel.level == lv) {
                                viewModel.selectLevel(lv)
                            }
                        }
                    }

                    if !viewModel.yearOptions.isEmpty {
                        filterRow(title: "年份") {
                            chip("全部", selected: viewModel.year == nil) {
                                viewModel.selectYear(nil)
                            }
                            ForEach(viewModel.yearOptions, id: \.self) { y in
                                chip("\(y)", selected: viewModel.year == y) {
                                    viewModel.selectYear(y)
                                }
                            }
                        }
                    }

                    filterRow(title: "状态") {
                        ForEach(statusOptions, id: \.0) { code, label in
                            chip(label, selected: viewModel.status == code) {
                                viewModel.selectStatus(code)
                            }
                        }
                    }

                    ValoCard {
                        Toggle(
                            "保存筛选",
                            isOn: Binding(
                                get: { viewModel.saveFilters },
                                set: { viewModel.setSaveFilters($0) }
                            )
                        )
                        .padding(.horizontal, 16)
                        .padding(.vertical, 12)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
            .background(ValoStyle.groupedBackground)
            .navigationTitle("筛选")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    if viewModel.filterActive {
                        Button("重置") {
                            viewModel.resetFilters()
                        }
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button("完成") {
                        dismiss()
                    }
                    .fontWeight(.semibold)
                }
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func filterRow<Content: View>(title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(.footnote)
                .foregroundStyle(.secondary)
                .padding(.horizontal, 4)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    content()
                }
                .padding(.vertical, 2)
            }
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
