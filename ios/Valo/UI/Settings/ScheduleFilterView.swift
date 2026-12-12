import SwiftUI

struct ScheduleFilterView: View {
    @Environment(AppContainer.self) private var container
    @State private var selectedTab: Int = 0

    var body: some View {
        let settings = container.settingsStore.scheduleFilter

        List {
            Section {
                Picker("过滤维度", selection: $selectedTab) {
                    Text("赛区").tag(0)
                    Text("级别").tag(1)
                    Text("系列赛").tag(2)
                }
                .pickerStyle(.segmented)
                .listRowInsets(EdgeInsets(top: 6, leading: 0, bottom: 6, trailing: 0))
                .listRowBackground(Color.clear)
            }

            switch selectedTab {
            case 0:
                Section {
                    ForEach(tournamentZoneOptions) { option in
                        let selected = settings.zones.contains(option.zone)
                        Button {
                            container.settingsStore.setZoneSelected(option.zone, selected: !selected)
                        } label: {
                            HStack(spacing: 12) {
                                TeamLogo(path: option.icon, size: 28, cornerRadius: 7)
                                Text(option.label)
                                    .foregroundStyle(Color.primary)
                                Spacer()
                                choiceMark(selected)
                            }
                        }
                    }
                } header: {
                    Text("赛区")
                } footer: {
                    Text("勾选要显示的赛区，可多选；都不勾选表示全部赛区，无法归类的比赛始终显示")
                }

            case 1:
                Section {
                    ForEach(tournamentLevels, id: \.self) { level in
                        let selected = settings.levels.contains(level)
                        Button {
                            container.settingsStore.setLevelSelected(level, selected: !selected)
                        } label: {
                            HStack {
                                Text("\(level)级")
                                    .foregroundStyle(Color.primary)
                                Spacer()
                                choiceMark(selected)
                            }
                        }
                    }
                } header: {
                    Text("级别")
                } footer: {
                    Text("勾选要显示的级别，可多选；都不勾选表示不限级别，无级别的比赛始终显示")
                }

            default:
                Section {
                    ForEach(seriesCatalog) { series in
                        let selected = !settings.hiddenSeries.contains(series.id)
                        Button {
                            container.settingsStore.setSeriesShown(series.id, shown: !selected)
                        } label: {
                            HStack(spacing: 12) {
                                TeamLogo(path: series.icon, size: 28, cornerRadius: 7)
                                Text(series.label)
                                    .foregroundStyle(Color.primary)
                                Spacer()
                                choiceMark(selected)
                            }
                        }
                    }
                } header: {
                    Text("系列赛")
                } footer: {
                    Text("热门系列默认显示，取消勾选可屏蔽整个系列（如改变者赛）；未收录系列的比赛始终显示")
                }
            }
        }
        .listStyle(.insetGrouped)
        .navigationTitle("赛程过滤")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func choiceMark(_ selected: Bool) -> some View {
        Image(systemName: selected ? "checkmark.circle.fill" : "circle")
            .font(.system(size: 21))
            .foregroundStyle(selected ? Color.accentColor : Color(.tertiaryLabel))
    }
}
