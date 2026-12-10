import SwiftUI

struct ScheduleBottomAction {
    let title: String
    let systemImage: String
    let onTap: () -> Void
}

struct RootTabView: View {
    @State private var selectedTab: AppTab = .home
    @State private var homePath = NavigationPath()
    @State private var schedulePath = NavigationPath()
    @State private var settingsPath = NavigationPath()
    @State private var scheduleBottomAction: ScheduleBottomAction?

    private var activeBottomAccessory: ScheduleBottomAction? {
        selectedTab == .schedule && schedulePath.isEmpty ? scheduleBottomAction : nil
    }

    var body: some View {
        TabView(selection: $selectedTab) {
            Tab("今天", systemImage: "clock", value: AppTab.home) {
                NavigationStack(path: $homePath) {
                    HomeView()
                        .navigationDestination(for: Route.self, destination: routeDestination)
                }
            }

            Tab("赛程", systemImage: "square.stack", value: AppTab.schedule) {
                NavigationStack(path: $schedulePath) {
                    ScheduleView(bottomAction: $scheduleBottomAction)
                        .navigationDestination(for: Route.self, destination: routeDestination)
                }
            }

            Tab("设置", systemImage: "gearshape", value: AppTab.settings) {
                NavigationStack(path: $settingsPath) {
                    SettingsView()
                        .navigationDestination(for: Route.self, destination: routeDestination)
                }
            }
        }
        .tabBarMinimizeBehavior(.onScrollDown)
        .modifier(ScheduleBottomAccessoryModifier(action: activeBottomAccessory))
    }

    @ViewBuilder
    private func routeDestination(_ route: Route) -> some View {
        Group {
            switch route {
            case .tournaments:
                TournamentListView()
            case .tournament(let id, let name):
                TournamentDetailView(tournamentId: id, tournamentName: name)
            case .teamInfo(let teamId, let name, let short, let icon):
                TeamDetailView(teamId: teamId, name: name, short: short, icon: icon)
            case .teamSchedule(let teamId, let name, let short, let icon):
                TeamScheduleView(teamId: teamId, name: name, short: short, icon: icon)
            case .teamRewards(let teamId, let name):
                TeamRewardsView(teamId: teamId, teamName: name)
            case .player(let playerId, let name, let icon):
                PlayerDetailView(playerId: playerId, fallbackName: name, fallbackIcon: icon)
            case .match(let matchId):
                MatchDetailView(matchId: matchId)
            case .scheduleFilter:
                ScheduleFilterView()
            case .about:
                AboutView()
            }
        }
        .toolbar(.hidden, for: .tabBar)
    }
}

/// 赛程页底部快捷按钮（回到今天 / 回到近期）：通过系统 tabViewBottomAccessory 在底栏收起时并排停靠在右侧，展开时自动上移避让
private struct ScheduleBottomAccessoryModifier: ViewModifier {
    let action: ScheduleBottomAction?

    func body(content: Content) -> some View {
        if #available(iOS 26.1, *) {
            content.tabViewBottomAccessory(isEnabled: action != nil) {
                if let action {
                    ScheduleBottomAccessoryButton(action: action)
                }
            }
        } else if let action {
            content.tabViewBottomAccessory {
                ScheduleBottomAccessoryButton(action: action)
            }
        } else {
            content
        }
    }
}

private struct ScheduleBottomAccessoryButton: View {
    let action: ScheduleBottomAction

    var body: some View {
        Button(action: action.onTap) {
            Label(action.title, systemImage: action.systemImage)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(Color.accentColor)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}
