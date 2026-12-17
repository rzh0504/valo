import SwiftUI

/// 队伍/英雄/地图图标：原样展示不裁切、不加底框；传入 teamNames 时优先使用虎扑队徽，加载失败自动回退号角原图
struct TeamLogo: View {
    @Environment(AppContainer.self) private var container: AppContainer?
    let path: String?
    let size: CGFloat
    var cornerRadius: CGFloat = 8
    var isCircle: Bool = false
    var teamNames: [String?] = []

    @State private var failedPrimaryURL: URL?

    private var fallbackURL: URL? {
        HaojiaoApi.imageUrl(path)
    }

    private var primaryURL: URL? {
        guard !teamNames.isEmpty, let container else { return nil }
        _ = container.teamLogoRevision
        guard let raw = container.teamLogos.logo(names: teamNames) else { return nil }
        return URL(string: raw)
    }

    var body: some View {
        let primary = primaryURL
        let fallback = fallbackURL
        let activeURL = (primary != nil && failedPrimaryURL != primary) ? primary : fallback
        Group {
            if let url = activeURL {
                AsyncImage(url: url, transaction: Transaction(animation: .easeIn(duration: 0.15))) { phase in
                    switch phase {
                    case .success(let image):
                        image
                            .resizable()
                            .scaledToFit()
                    case .failure:
                        Color.clear
                            .onAppear {
                                if let primary,
                                   url == primary,
                                   let fallback,
                                   fallback != primary {
                                    failedPrimaryURL = primary
                                }
                            }
                    default:
                        Color.clear
                    }
                }
                .id(url)
            } else {
                Color.clear
            }
        }
        .frame(width: size, height: size)
        .modifier(LogoClipModifier(cornerRadius: cornerRadius, isCircle: isCircle))
    }
}

private struct LogoClipModifier: ViewModifier {
    let cornerRadius: CGFloat
    let isCircle: Bool

    func body(content: Content) -> some View {
        if isCircle {
            content.clipShape(Circle())
        } else {
            content.clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
        }
    }
}

/// 比赛状态胶囊
struct StatusPill: View {
    let status: Int

    private var label: String {
        switch status {
        case MatchStatus.live: return "进行中"
        case MatchStatus.finished: return "已结束"
        default: return "未开始"
        }
    }

    private var backgroundColor: Color {
        if status == MatchStatus.live {
            return Color.accentColor.opacity(0.16)
        }
        return Color(.systemGray5)
    }

    private var foregroundColor: Color {
        switch status {
        case MatchStatus.live: return Color.accentColor
        case MatchStatus.finished: return .secondary
        default: return .primary
        }
    }

    var body: some View {
        HStack(spacing: 5) {
            if status == MatchStatus.live {
                Circle()
                    .fill(foregroundColor)
                    .frame(width: 7, height: 7)
            }
            Text(label)
                .font(.footnote.weight(.semibold))
                .foregroundStyle(foregroundColor)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 4)
        .background(backgroundColor, in: Capsule())
    }
}

/// 比赛卡片（对齐 Android 端 MatchCard 布局与信息密度）
struct MatchCard: View {
    let item: MatchItem
    var showCountdown: Bool = false
    var nowMs: Int64 = nowMillis()

    private var main: Participant? { item.versus?.mainCamp?.first }
    private var guest: Participant? { item.versus?.guestCamp?.first }
    private var mainWon: Bool { item.isFinished && item.versus?.isMainWin == 1 }
    private var guestWon: Bool { item.isFinished && item.versus?.isMainWin == 2 }

    var body: some View {
        ValoCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 8) {
                    Text(formatTime(item.startTime))
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .monospacedDigit()

                    StatusPill(status: item.status)

                    if showCountdown && item.status == MatchStatus.scheduled,
                       let label = relativeStartLabel(startTime: item.startTime, now: nowMs) {
                        Text(label)
                            .font(.footnote)
                            .foregroundStyle(Color.accentColor)
                    }

                    Spacer()

                    Text("BO\(item.boNum)")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }

                HStack(spacing: 10) {
                    teamSide(main, winner: mainWon, alignTrailing: true)
                    scoreCenter
                        .frame(width: 76)
                    teamSide(guest, winner: guestWon, alignTrailing: false)
                }

                Text(subtitle)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
    }

    private var subtitle: String {
        let parts = [
            item.group?.nameMain,
            item.stage?.name,
            item.scheduleName?.trimmingCharacters(in: .whitespaces).isEmpty == false ? item.scheduleName : nil,
        ].compactMap { $0 }
        let joined = parts.joined(separator: " · ")
        return joined.isEmpty ? (item.tournament?.nameMain ?? "") : joined
    }

    @ViewBuilder
    private func teamSide(_ participant: Participant?, winner: Bool, alignTrailing: Bool) -> some View {
        HStack(spacing: 8) {
            if alignTrailing {
                Spacer(minLength: 0)
                Text(participant?.displayName ?? "待定")
                    .font(.body)
                    .fontWeight(winner ? .bold : .regular)
                    .foregroundStyle(winner ? Color.accentColor : Color.primary)
                    .lineLimit(1)
                    .multilineTextAlignment(.trailing)
                TeamLogo(
                    path: participant?.icon,
                    size: 30,
                    teamNames: [participant?.nameShort, participant?.nameMain]
                )
            } else {
                TeamLogo(
                    path: participant?.icon,
                    size: 30,
                    teamNames: [participant?.nameShort, participant?.nameMain]
                )
                Text(participant?.displayName ?? "待定")
                    .font(.body)
                    .fontWeight(winner ? .bold : .regular)
                    .foregroundStyle(winner ? Color.accentColor : Color.primary)
                    .lineLimit(1)
                Spacer(minLength: 0)
            }
        }
        .frame(maxWidth: .infinity)
    }

    @ViewBuilder
    private var scoreCenter: some View {
        let versus = item.versus
        let showScore = (item.isLive || item.isFinished) && (versus?.mainCamp?.isEmpty == false)
        if showScore, let versus {
            HStack(spacing: 0) {
                scoreDigit(versus.mainScore ?? "0", isWinner: item.isFinished && versus.isMainWin == 1)
                Text(" : ")
                    .font(.body)
                    .foregroundStyle(.secondary)
                scoreDigit(versus.guestScore ?? "0", isWinner: item.isFinished && versus.isMainWin == 2)
            }
            .monospacedDigit()
        } else {
            Text("vs")
                .font(.body)
                .foregroundStyle(.secondary)
        }
    }

    private func scoreDigit(_ score: String, isWinner: Bool) -> some View {
        Text(score)
            .font(.title2)
            .fontWeight(isWinner ? .bold : .regular)
            .foregroundStyle(isWinner ? Color.accentColor : Color.primary)
    }
}

/// 骨架比赛卡
struct SkeletonMatchCard: View {
    @State private var pulsing = false

    var body: some View {
        ValoCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 8) {
                    skeletonBlock(width: 40, height: 14)
                    skeletonBlock(width: 52, height: 24)
                    Spacer()
                    skeletonBlock(width: 32, height: 14)
                }
                .frame(height: 26)

                HStack(spacing: 10) {
                    skeletonBlock(height: 18, cornerRadius: 4)
                    skeletonBlock(width: 30, height: 30, cornerRadius: 8)
                    skeletonBlock(width: 44, height: 24, cornerRadius: 4)
                        .frame(width: 76)
                    skeletonBlock(width: 30, height: 30, cornerRadius: 8)
                    skeletonBlock(height: 18, cornerRadius: 4)
                }
                .frame(height: 30)

                skeletonBlock(width: 180, height: 14)
                    .frame(height: 20, alignment: .leading)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .opacity(pulsing ? 0.45 : 1.0)
        .onAppear {
            withAnimation(.easeInOut(duration: 0.65).repeatForever(autoreverses: true)) {
                pulsing = true
            }
        }
    }

    private func skeletonBlock(width: CGFloat? = nil, height: CGFloat, cornerRadius: CGFloat? = nil) -> some View {
        Group {
            if let cornerRadius {
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .fill(Color(.systemGray4))
            } else {
                Capsule().fill(Color(.systemGray4))
            }
        }
        .frame(width: width, height: height)
        .frame(maxWidth: width == nil ? .infinity : nil)
    }
}

struct LoadingPane: View {
    var label: String = "正在获取赛程"

    var body: some View {
        VStack(spacing: 16) {
            ProgressView()
                .controlSize(.large)
            Text(label)
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
    }
}

struct ErrorPane: View {
    let message: String
    let onRetry: () -> Void

    var body: some View {
        VStack(spacing: 14) {
            Text(message)
                .font(.body)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
            Button("重试", action: onRetry)
                .buttonStyle(.glass)
        }
        .padding(32)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}
