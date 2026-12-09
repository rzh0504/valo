import SwiftUI

struct RootTabView: View {
    @State private var selectedTab: AppTab = .home
    @State private var homePath = NavigationPath()
    @State private var schedulePath = NavigationPath()
    @State private var settingsPath = NavigationPath()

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
                    ScheduleView()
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
    }

    @ViewBuilder
    private func routeDestination(_ route: Route) -> some View {
        switch route {
        case .match(let matchId):
            MatchDetailView(matchId: matchId)
        case .scheduleFilter:
            ScheduleFilterView()
        case .about:
            AboutView()
        }
    }
}
