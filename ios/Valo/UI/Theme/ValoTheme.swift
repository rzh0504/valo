import SwiftUI
import UIKit

enum ValoStyle {
    static let cardCornerRadius: CGFloat = 20
    static let pageHorizontalPadding: CGFloat = 16

    /// 页面分组底色：浅白画布 #F5F6F8 / 深炭蓝 #0D0E12
    static let groupedBackground = dynamicColor(light: 0xF5F6F8, dark: 0x0D0E12)

    /// 卡片实底色：冷雾灰卡 #DCE0E8（纯白与深色队徽均清晰可辨）/ 深色卡 #1B1D24
    static let cardBackground = dynamicColor(light: 0xDCE0E8, dark: 0x1B1D24)

    /// 卡片内次级胶囊/信息块底色（浅色 #CDD3DE，深色 #272A34）
    static let chipBackground = dynamicColor(light: 0xCDD3DE, dark: 0x272A34)

    /// 卡片内骨架占位块底色（浅色 #C2C9D6，深色 #2F3340）
    static let skeletonFill = dynamicColor(light: 0xC2C9D6, dark: 0x2F3340)

    /// 进攻胜（红） / 防守胜（绿）
    static let attackWinColor = Color(red: 0xE5 / 255.0, green: 0x48 / 255.0, blue: 0x4D / 255.0)
    static let defenseWinColor = Color(red: 0x2F / 255.0, green: 0xA3 / 255.0, blue: 0x56 / 255.0)

    /// 表头带底色
    static var tableHeaderBand: Color {
        Color.primary.opacity(0.045)
    }

    /// 斑马行底色
    static func tableZebra(_ index: Int) -> Color {
        index.isMultiple(of: 2) ? .clear : Color.primary.opacity(0.03)
    }

    private static func dynamicColor(light: UInt32, dark: UInt32) -> Color {
        Color(uiColor: UIColor { traits in
            let hex = traits.userInterfaceStyle == .dark ? dark : light
            return UIColor(
                red: CGFloat((hex >> 16) & 0xFF) / 255.0,
                green: CGFloat((hex >> 8) & 0xFF) / 255.0,
                blue: CGFloat(hex & 0xFF) / 255.0,
                alpha: 1.0
            )
        })
    }
}

struct ValoCard<Content: View>: View {
    let content: Content

    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    var body: some View {
        content
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                ValoStyle.cardBackground,
                in: RoundedRectangle(cornerRadius: ValoStyle.cardCornerRadius, style: .continuous)
            )
    }
}
