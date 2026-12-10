import Foundation

/// 底部页签标识
enum AppTab: Hashable {
    case home
    case schedule
    case settings
}

/// 二级导航路由（各页签独立 NavigationStack 共用）
enum Route: Hashable {
    case tournaments
    case tournament(id: String, name: String)
    case teamInfo(teamId: String, name: String, short: String, icon: String)
    case teamSchedule(teamId: String, name: String, short: String, icon: String)
    case teamRewards(teamId: String, name: String)
    case player(playerId: String, name: String, icon: String)
    case match(String)
    case scheduleFilter
    case about
}
