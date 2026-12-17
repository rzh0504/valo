import SwiftUI

private enum UpdateCheckState: Equatable {
    case idle
    case checking
    case upToDate
    case available(version: String, url: String)
    case failed

    var summary: String? {
        switch self {
        case .idle: return nil
        case .checking: return "正在检查…"
        case .upToDate: return "已是最新版本"
        case .available(let version, _): return "发现新版本 v\(version)，点击前往下载"
        case .failed: return "检查失败，点击重试"
        }
    }
}

struct SettingsView: View {
    @Environment(AppContainer.self) private var container
    @Environment(\.openURL) private var openURL
    @State private var updateState: UpdateCheckState = .idle
    @State private var imageCacheBytes: Int64?
    @State private var clearingCache = false

    var body: some View {
        @Bindable var settings = container.settingsStore

        Form {
            Section("外观") {
                Picker("主题模式", selection: $settings.themeMode) {
                    ForEach(ThemeMode.allCases) { mode in
                        Text(mode.label).tag(mode)
                    }
                }
            }

            Section("赛程过滤") {
                NavigationLink(value: Route.scheduleFilter) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("管理过滤项")
                            .foregroundStyle(.primary)
                        Text(filterSummary(settings.scheduleFilter))
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                }
            }

            Section("应用") {
                NavigationLink(value: Route.about) {
                    HStack {
                        Text("关于")
                        Spacer()
                        Text(container.appVersion)
                            .foregroundStyle(.secondary)
                    }
                }

                Button {
                    clearImageCache()
                } label: {
                    HStack {
                        Text("清理图片缓存")
                            .foregroundStyle(.primary)
                        Spacer()
                        if clearingCache {
                            ProgressView()
                        } else if let bytes = imageCacheBytes {
                            Text(formatCacheSize(bytes))
                                .foregroundStyle(.secondary)
                        }
                    }
                }
                .disabled(clearingCache)

                Button {
                    handleUpdateTap()
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("检查更新")
                                .foregroundStyle(.primary)
                            if let summary = updateState.summary {
                                Text(summary)
                                    .font(.footnote)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        Spacer()
                        if updateState == .checking {
                            ProgressView()
                        }
                    }
                }
                .disabled(updateState == .checking)
            }
        }
        .navigationTitle("设置")
        .navigationBarTitleDisplayMode(.large)
        .task {
            imageCacheBytes = await ValoImageLoader.shared.diskCacheSizeBytes()
        }
    }

    private func clearImageCache() {
        clearingCache = true
        Task {
            await ValoImageLoader.shared.clearCache()
            imageCacheBytes = await ValoImageLoader.shared.diskCacheSizeBytes()
            clearingCache = false
        }
    }

    private func formatCacheSize(_ bytes: Int64) -> String {
        if bytes < 1024 {
            return "\(bytes) B"
        }
        if bytes < 1024 * 1024 {
            return "\(bytes / 1024) KB"
        }
        return String(format: "%.1f MB", Double(bytes) / (1024.0 * 1024.0))
    }

    private func filterSummary(_ settings: ScheduleFilterSettings) -> String {
        let selectedSeries = seriesCatalog.filter { !settings.hiddenSeries.contains($0.id) }.count
        let zones = tournamentZoneOptions
            .filter { settings.zones.contains($0.zone) }
            .map(\.label)
            .joined(separator: "/")
        let levels = tournamentLevels
            .filter { settings.levels.contains($0) }
            .joined(separator: "/")
        var result = "已选择 \(selectedSeries) 个系列"
        if !zones.isEmpty { result += " · \(zones)" }
        if !levels.isEmpty { result += " · \(levels)级" }
        return result
    }

    private func handleUpdateTap() {
        if case .available(_, let urlString) = updateState, let url = URL(string: urlString) {
            openURL(url)
            return
        }
        updateState = .checking
        let checker = container.updateChecker
        let current = container.appVersion
        Task {
            do {
                let info = try await checker.latestRelease()
                if isNewerVersion(current: current, candidate: info.version) {
                    updateState = .available(version: info.version, url: info.url)
                } else {
                    updateState = .upToDate
                }
            } catch {
                updateState = .failed
            }
        }
    }
}
