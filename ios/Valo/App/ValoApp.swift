import SwiftUI

@main
struct ValoApp: App {
    @State private var container = AppContainer()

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
