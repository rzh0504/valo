import Foundation

/// 底部页签标识
enum AppTab: Hashable {
    case home
    case schedule
    case settings
}

/// 二级导航路由（各页签独立 NavigationStack 共用）
enum Route: Hashable {
    case match(String)
    case scheduleFilter
    case about
}
