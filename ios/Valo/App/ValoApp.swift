import SwiftUI

@main
struct ValoApp: App {
    @State private var container = AppContainer()

    init() {
        // 增大 URLCache 容量，提升队标/英雄/地图图标二次加载速度
        URLCache.shared.memoryCapacity = 32 * 1024 * 1024
        URLCache.shared.diskCapacity = 128 * 1024 * 1024
    }

    var body: some Scene {
        WindowGroup {
            RootTabView()
                .environment(container)
                .preferredColorScheme(container.settingsStore.themeMode.preferredColorScheme)
                .onAppear {
                    container.warmUpHome()
                }
        }
    }
}
