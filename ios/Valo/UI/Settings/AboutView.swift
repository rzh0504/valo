import SwiftUI

struct AboutView: View {
    @Environment(AppContainer.self) private var container
    @Environment(\.openURL) private var openURL
    @State private var showDisclaimer = false

    var body: some View {
        Form {
            Section("应用") {
                HStack {
                    Text("版本")
                    Spacer()
                    Text(container.appVersion)
                        .foregroundStyle(.secondary)
                }

                Button {
                    if let url = URL(string: "https://github.com/rzh0504/valo") {
                        openURL(url)
                    }
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("开源仓库")
                                .foregroundStyle(.primary)
                            Text("github.com/rzh0504/valo")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        Image(systemName: "arrow.up.right")
                            .font(.footnote)
                            .foregroundStyle(.tertiary)
                    }
                }

                Button {
                    if let url = URL(string: "https://web.haojiao.cc") {
                        openURL(url)
                    }
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("数据来源")
                                .foregroundStyle(.primary)
                            Text("haojiao.cc")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        Image(systemName: "arrow.up.right")
                            .font(.footnote)
                            .foregroundStyle(.tertiary)
                    }
                }

                Button {
                    showDisclaimer = true
                } label: {
                    HStack {
                        Text("免责声明")
                            .foregroundStyle(.primary)
                        Spacer()
                        Image(systemName: "chevron.right")
                            .font(.footnote.weight(.semibold))
                            .foregroundStyle(.tertiary)
                    }
                }
            }
        }
        .navigationTitle("关于")
        .navigationBarTitleDisplayMode(.inline)
        .alert("免责声明", isPresented: $showDisclaimer) {
            Button("知道了", role: .cancel) {}
        } message: {
            Text(
                "本应用仅为赛程查询工具，请合理使用；仅供个人学习和研究使用，" +
                "不得用于商业用途，请勿高频请求接口。\n\n" +
                "数据可能存在延迟或疏漏，赛程与赛果以赛事官方发布为准。\n\n" +
                "本应用与 Riot Games 无关，VALORANT 及相关标识归其各自所有者所有。"
            )
        }
    }
}
