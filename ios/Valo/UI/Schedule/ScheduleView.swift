import SwiftUI

struct ScheduleView: View {
    @Binding var bottomAction: ScheduleBottomAction?

    @Environment(AppContainer.self) private var container
    @Environment(\.scenePhase) private var scenePhase
    @State private var viewModel: ScheduleViewModel?
    @State private var showDatePicker = false
    @State private var todayHeaderVisible = true
    @State private var awayFromTop = false

    private enum BottomActionKind: Equatable {
        case custom
        case today
        case backToTop
    }

    private struct ActionSyncKey: Equatable {
        let kind: BottomActionKind?
        let targetId: String?
    }

    var body: some View {
        Group {
            if let vm = viewModel {
                content(vm)
            } else {
                ValoStyle.groupedBackground.ignoresSafeArea()
            }
        }
        .navigationTitle("赛程")
        .navigationBarTitleDisplayMode(.large)
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                NavigationLink(value: Route.tournaments) {
                    Image(systemName: "trophy")
                        .foregroundStyle(Color.accentColor)
                }
                .accessibilityLabel("赛事")

                Button {
                    showDatePicker = true
                } label: {
                    Image(systemName: "calendar")
                        .foregroundStyle(Color.accentColor)
                }
                .accessibilityLabel("选择日期")
            }
        }
        .sheet(isPresented: $showDatePicker) {
            DateRangePickerSheet(
                initialStart: viewModel?.customStart,
                initialEnd: viewModel?.customEnd
            ) { start, end in
                viewModel?.setCustomRange(start: start, end: end)
            }
        }
        .task {
            if viewModel == nil {
                let vm = ScheduleViewModel(
                    repository: container.repository,
                    settingsStore: container.settingsStore
                )
                viewModel = vm
                vm.onAppear()
            } else {
                viewModel?.onResume()
            }
        }
        .onAppear {
            if viewModel != nil {
                viewModel?.onResume()
            }
        }
        .onChange(of: container.settingsStore.scheduleFilter) { _, _ in
            viewModel?.onFilterSettingsChanged()
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active {
                viewModel?.onResume()
            }
        }
    }

    private func actionSyncKey(for vm: ScheduleViewModel) -> ActionSyncKey {
        let todayDay = vm.days.first(where: \.isToday)
        let kind: BottomActionKind?
        if vm.isCustomWindow {
            kind = .custom
        } else if todayDay != nil {
            kind = todayHeaderVisible ? nil : .today
        } else {
            // 今天无比赛分组时退化为回到顶部：滚离列表起点后显示
            kind = awayFromTop ? .backToTop : nil
        }
        return ActionSyncKey(
            kind: kind,
            targetId: kind == .today ? todayDay?.id : (kind == .backToTop ? vm.days.first?.id : nil)
        )
    }

    @ViewBuilder
    private func content(_ vm: ScheduleViewModel) -> some View {
        let syncKey = actionSyncKey(for: vm)

        ScrollViewReader { proxy in
            Group {
                if vm.loading {
                    scheduleSkeleton
                } else if let err = vm.error, vm.days.isEmpty {
                    ScrollView {
                        ErrorPane(message: err) { vm.retry() }
                            .padding(.top, 80)
                    }
                    .background(ValoStyle.groupedBackground)
                    .refreshable { await vm.refresh() }
                } else {
                    scheduleList(vm)
                }
            }
            .onChange(of: syncKey, initial: true) { _, key in
                guard let kind = key.kind else {
                    bottomAction = nil
                    return
                }
                switch kind {
                case .custom:
                    bottomAction = ScheduleBottomAction(
                        title: "回到近期",
                        systemImage: "arrow.uturn.backward"
                    ) {
                        vm.backToDefault()
                    }
                case .today:
                    bottomAction = ScheduleBottomAction(
                        title: "回到今天",
                        systemImage: "scope"
                    ) {
                        if let targetId = key.targetId {
                            withAnimation {
                                proxy.scrollTo(targetId, anchor: .top)
                            }
                        }
                    }
                case .backToTop:
                    bottomAction = ScheduleBottomAction(
                        title: "回到顶部",
                        systemImage: "arrow.up"
                    ) {
                        if let targetId = key.targetId {
                            withAnimation {
                                proxy.scrollTo(targetId, anchor: .top)
                            }
                        }
                    }
                }
            }
        }
    }

    private var scheduleSkeleton: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 12) {
                ForEach(0..<2, id: \.self) { group in
                    // 行盒 20 + 上下 6 = 32pt，横向 4 对齐 dayHeader 文字起始位
                    HStack(spacing: 0) {
                        Capsule()
                            .fill(ValoStyle.skeletonFill)
                            .frame(width: group == 0 ? 112 : 96, height: 16)
                        Spacer(minLength: 0)
                    }
                    .frame(height: 20)
                    .padding(.vertical, 6)
                    .padding(.horizontal, 4)
                    SkeletonMatchCard()
                    SkeletonMatchCard()
                }
            }
            .padding(.horizontal, ValoStyle.pageHorizontalPadding)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .background(ValoStyle.groupedBackground)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("正在加载赛程")
    }

    private func scheduleList(_ vm: ScheduleViewModel) -> some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 12) {
                if vm.isCustomWindow, let start = vm.customStart {
                    let end = vm.customEnd ?? start
                    let label = start == end
                        ? formatCnDate(start)
                        : "\(formatCnDate(start)) – \(formatCnDate(end))"
                    Text("已选日期：\(label)")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .padding(.horizontal, 4)
                }

                if vm.days.isEmpty {
                    VStack(spacing: 10) {
                        Text(vm.filterActive ? "当前过滤条件下暂无比赛" : "该时间段内暂无比赛")
                            .font(.body)
                            .foregroundStyle(.secondary)
                        if vm.filterActive {
                            NavigationLink(value: Route.scheduleFilter) {
                                Text("调整过滤")
                                    .font(.subheadline.weight(.medium))
                            }
                            .buttonStyle(.glass)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 64)
                } else {
                    ForEach(vm.days) { day in
                        dayHeader(day)
                            .id(day.id)
                            .onAppear {
                                if day.isToday { todayHeaderVisible = true }
                            }
                            .onDisappear {
                                if day.isToday { todayHeaderVisible = false }
                            }

                        ForEach(day.matches) { match in
                            NavigationLink(value: Route.match(match.id)) {
                                MatchCard(item: match)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
            .padding(.horizontal, ValoStyle.pageHorizontalPadding)
            .padding(.top, 4)
            .padding(.bottom, 24)
        }
        .background(ValoStyle.groupedBackground)
        .refreshable {
            await vm.refresh()
        }
        .onScrollGeometryChange(for: CGFloat.self, of: { geometry in
            geometry.contentOffset.y + geometry.contentInsets.top
        }) { _, offsetFromTop in
            awayFromTop = offsetFromTop > 24
        }
    }

    private func dayHeader(_ day: DayGroup) -> some View {
        HStack(spacing: 6) {
            Text(day.isToday ? "今天" : formatCnDateWithWeekday(day.date))
                .font(.body.weight(.semibold))
                .foregroundStyle(Color.accentColor)
            if day.isToday {
                Text(formatCnDateWithWeekday(day.date))
                    .font(.body)
                    .foregroundStyle(.secondary)
            }
            Spacer()
        }
        .padding(.vertical, 6)
        .padding(.horizontal, 4)
    }
}
