import SwiftUI

enum ValoStyle {
    static let cardCornerRadius: CGFloat = 20
    static let pageHorizontalPadding: CGFloat = 16

    /// 页面分组底色（浅色 #F2F2F7，深色 #000000）
    static var groupedBackground: Color {
        Color(.systemGroupedBackground)
    }

    /// 卡片实底色（浅色白，深色 #1C1C1E）
    static var cardBackground: Color {
        Color(.secondarySystemGroupedBackground)
    }

    /// 进攻胜（红） / 防守胜（绿）
    static let attackWinColor = Color(red: 0xE5 / 255.0, green: 0x48 / 255.0, blue: 0x4D / 255.0)
    static let defenseWinColor = Color(red: 0x2F / 255.0, green: 0xA3 / 255.0, blue: 0x56 / 255.0)

    /// 表头带底色
    static var tableHeaderBand: Color {
        Color.primary.opacity(0.035)
    }

    /// 斑马行底色
    static func tableZebra(_ index: Int) -> Color {
        index.isMultiple(of: 2) ? .clear : Color.primary.opacity(0.025)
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
