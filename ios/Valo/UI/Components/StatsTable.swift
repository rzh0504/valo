import SwiftUI

/// 数据表区块卡：标题在卡外，卡内为表头带 + 斑马行
struct StatsTableCard<Content: View>: View {
    let title: String
    let content: Content

    init(title: String, @ViewBuilder content: () -> Content) {
        self.title = title
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(.footnote)
                .foregroundStyle(.secondary)
                .padding(.horizontal, 4)

            ValoCard {
                VStack(spacing: 0) {
                    content
                }
                .clipShape(RoundedRectangle(cornerRadius: ValoStyle.cardCornerRadius, style: .continuous))
            }
        }
    }
}

/// 表头带行：左侧块标题占剩余宽度，右侧为若干定宽列表头
struct StatsTableHeaderRow: View {
    let title: String
    let columns: [(label: String, width: CGFloat)]

    var body: some View {
        HStack(spacing: 0) {
            Text(title)
                .font(.footnote)
                .foregroundStyle(.secondary)
                .padding(.leading, 12)
                .frame(maxWidth: .infinity, alignment: .leading)

            ForEach(Array(columns.enumerated()), id: \.offset) { _, col in
                StatsTableCell(value: col.label, width: col.width, isHeader: true)
            }
        }
        .frame(height: 32)
        .background(ValoStyle.tableHeaderBand, in: Rectangle())
    }
}

/// 居中定宽单元格
struct StatsTableCell: View {
    let value: String
    let width: CGFloat
    var isHeader: Bool = false
    var isSecondary: Bool = false
    var isEmphasized: Bool = false

    var body: some View {
        Text(value)
            .font(.footnote)
            .fontWeight(isHeader ? .regular : (isEmphasized ? .semibold : .medium))
            .foregroundStyle(textColor)
            .lineLimit(1)
            .monospacedDigit()
            .frame(width: width)
            .frame(maxHeight: .infinity)
    }

    private var textColor: Color {
        if isHeader || isSecondary { return .secondary }
        if isEmphasized { return Color.accentColor }
        return .primary
    }
}
