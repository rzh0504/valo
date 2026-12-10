import SwiftUI

private let rewardResultWidth: CGFloat = 68
private let rewardBonusWidth: CGFloat = 68

struct TeamRewardTableHeader: View {
    var body: some View {
        StatsTableHeaderRow(
            title: "赛事",
            columns: [("战绩", rewardResultWidth), ("奖金", rewardBonusWidth)]
        )
    }
}

struct TeamRewardRowView: View {
    let reward: TeamReward
    let index: Int

    private var shortDate: String {
        guard let date = reward.date else { return "" }
        return String(date.prefix { $0 != " " })
    }

    var body: some View {
        HStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 2) {
                Text(reward.group?.nameMain ?? "")
                    .font(.subheadline)
                    .foregroundStyle(.primary)
                    .lineLimit(2)

                HStack(spacing: 6) {
                    if let rank = reward.rank, !rank.isEmpty {
                        Text(rank)
                            .font(.footnote.weight(.semibold))
                            .foregroundStyle(Color.accentColor)
                            .lineLimit(1)
                    }
                    if !shortDate.isEmpty {
                        Text(shortDate)
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.leading, 12)

            StatsTableCell(
                value: "\(reward.matchWinCount)胜\(max(0, reward.matchCount - reward.matchWinCount))负",
                width: rewardResultWidth,
                isSecondary: true
            )
            let bonusText = reward.bonus?.trimmingCharacters(in: .whitespaces)
            StatsTableCell(
                value: (bonusText?.isEmpty == false) ? bonusText! : "—",
                width: rewardBonusWidth,
                isSecondary: true
            )
        }
        .padding(.vertical, 8)
        .background(ValoStyle.tableZebra(index), in: Rectangle())
    }
}

struct TeamRewardsView: View {
    let teamId: String
    let teamName: String

    @Environment(AppContainer.self) private var container
    @State private var loading = true
    @State private var error: String?
    @State private var rewards: [TeamReward] = []

    var body: some View {
        Group {
            if loading && rewards.isEmpty {
                LoadingPane(label: "正在获取赛事名次")
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(ValoStyle.groupedBackground)
            } else if let error, rewards.isEmpty {
                ErrorPane(message: error) {
                    Task { await load(force: true) }
                }
                .background(ValoStyle.groupedBackground)
            } else {
                ScrollView {
                    VStack(spacing: 12) {
                        if rewards.isEmpty {
                            Text("暂无赛事名次记录")
                                .font(.body)
                                .foregroundStyle(.secondary)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 64)
                        } else {
                            ValoCard {
                                VStack(spacing: 0) {
                                    TeamRewardTableHeader()
                                    ForEach(Array(rewards.enumerated()), id: \.element.id) { index, reward in
                                        TeamRewardRowView(reward: reward, index: index)
                                    }
                                }
                                .clipShape(RoundedRectangle(cornerRadius: ValoStyle.cardCornerRadius, style: .continuous))
                            }
                        }
                    }
                    .padding(.horizontal, ValoStyle.pageHorizontalPadding)
                    .padding(.top, 12)
                    .padding(.bottom, 28)
                }
                .background(ValoStyle.groupedBackground)
                .refreshable { await load(force: true) }
            }
        }
        .navigationTitle(teamName.isEmpty ? "赛事名次" : "\(teamName) · 赛事名次")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            if rewards.isEmpty {
                await load(force: false)
            }
        }
    }

    private func load(force: Bool) async {
        if rewards.isEmpty { loading = true }
        error = nil
        do {
            rewards = try await container.repository.teamRewards(teamId: teamId, force: force)
            loading = false
        } catch is CancellationError {
            return
        } catch {
            loading = false
            self.error = "加载失败，请重试"
        }
    }
}
