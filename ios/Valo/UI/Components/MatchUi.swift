import SwiftUI

/// 队伍/英雄/地图图标：原样展示不裁切、不加底框；走共享 ValoImageLoader，内存命中同步直出无闪烁
struct TeamLogo: View {
    let path: String?
    let size: CGFloat
    var cornerRadius: CGFloat = 8
    var isCircle: Bool = false

    @State private var loadedImage: UIImage?
    @State private var loadedKey: String?

    var body: some View {
        let url = HaojiaoApi.imageUrl(path)
        let bucketPx = ValoImageLoader.bucketPx(for: size)
        let key = url.map { ValoImageLoader.cacheKey(url: $0, bucketPx: bucketPx) }
        let cached = url.flatMap { ValoImageLoader.shared.cachedImage(url: $0, bucketPx: bucketPx) }
        let placeholder = cached == nil
            ? url.flatMap { ValoImageLoader.shared.placeholderImage(url: $0, bucketPx: bucketPx) }
            : nil
        let displayImage = cached ?? (loadedKey == key ? loadedImage : nil) ?? placeholder

        Group {
            if let uiImage = displayImage {
                Image(uiImage: uiImage)
                    .resizable()
                    .scaledToFit()
            } else {
                Color.clear
            }
        }
        .frame(width: size, height: size)
        .modifier(LogoClipModifier(cornerRadius: cornerRadius, isCircle: isCircle))
        .task(id: key) {
            guard let url, let key else { return }
            if ValoImageLoader.shared.cachedImage(url: url, bucketPx: bucketPx) != nil {
                return
            }
            if let fetched = await ValoImageLoader.shared.load(url: url, bucketPx: bucketPx) {
                withAnimation(.easeIn(duration: 0.15)) {
                    loadedKey = key
                    loadedImage = fetched
                }
            }
        }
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
        return ValoStyle.chipBackground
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
                TeamLogo(path: participant?.icon, size: 30)
            } else {
                TeamLogo(path: participant?.icon, size: 30)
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

/// 骨架比赛卡：外框实色不动，仅灰块透明度脉冲；行高与 MatchCard 对齐
struct SkeletonMatchCard: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var pulsing = false

    var body: some View {
        ValoCard {
            VStack(alignment: .leading, spacing: 10) {
                // 时间条 + 状态胶囊 + BO 条，胶囊撑起 24pt 行高
                HStack(spacing: 8) {
                    skeletonBlock(width: 34, height: 13, cornerRadius: 4)
                    skeletonBlock(width: 58, height: 24)
                    Spacer(minLength: 0)
                    skeletonBlock(width: 24, height: 13, cornerRadius: 4)
                }
                .frame(height: 24)

                HStack(spacing: 10) {
                    HStack(spacing: 8) {
                        Spacer(minLength: 0)
                        skeletonBlock(width: 56, height: 15, cornerRadius: 4)
                        skeletonBlock(width: 30, height: 30, cornerRadius: 8)
                    }
                    .frame(maxWidth: .infinity)

                    skeletonBlock(width: 38, height: 22, cornerRadius: 4)
                        .frame(width: 76)

                    HStack(spacing: 8) {
                        skeletonBlock(width: 30, height: 30, cornerRadius: 8)
                        skeletonBlock(width: 56, height: 15, cornerRadius: 4)
                        Spacer(minLength: 0)
                    }
                    .frame(maxWidth: .infinity)
                }
                .frame(height: 30)

                GeometryReader { proxy in
                    HStack(spacing: 0) {
                        skeletonBlock(width: proxy.size.width * 0.55, height: 13, cornerRadius: 4)
                        Spacer(minLength: 0)
                    }
                    .frame(height: 20)
                }
                .frame(height: 20)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .accessibilityHidden(true)
        .onAppear { startPulse() }
        .onChange(of: reduceMotion) { _, reduced in
            if reduced {
                pulsing = false
            } else {
                startPulse()
            }
        }
    }

    private var blockOpacity: Double {
        pulsing && !reduceMotion ? 0.45 : 1.0
    }

    private func startPulse() {
        guard !reduceMotion, !pulsing else { return }
        withAnimation(.easeInOut(duration: 0.65).repeatForever(autoreverses: true)) {
            pulsing = true
        }
    }

    private func skeletonBlock(width: CGFloat? = nil, height: CGFloat, cornerRadius: CGFloat? = nil) -> some View {
        Group {
            if let cornerRadius {
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .fill(ValoStyle.skeletonFill)
            } else {
                Capsule().fill(ValoStyle.skeletonFill)
            }
        }
        .frame(width: width, height: height)
        .frame(maxWidth: width == nil ? .infinity : nil)
        .opacity(blockOpacity)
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
