import SwiftUI

/// 自定义日期区间选择弹窗（支持单日或起止区间）
struct DateRangePickerSheet: View {
    let initialStart: CNDate?
    let initialEnd: CNDate?
    let onConfirm: (CNDate, CNDate) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var startDate: Date
    @State private var endDate: Date

    init(
        initialStart: CNDate?,
        initialEnd: CNDate?,
        onConfirm: @escaping (CNDate, CNDate) -> Void
    ) {
        self.initialStart = initialStart
        self.initialEnd = initialEnd
        self.onConfirm = onConfirm
        let defaultStart = (initialStart ?? todayCn()).toMiddayDate()
        let defaultEnd = (initialEnd ?? initialStart ?? todayCn().plusDays(6)).toMiddayDate()
        _startDate = State(initialValue: defaultStart)
        _endDate = State(initialValue: max(defaultStart, defaultEnd))
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("快捷选择") {
                    HStack(spacing: 8) {
                        quickButton("今天") {
                            let d = todayCn().toMiddayDate()
                            startDate = d
                            endDate = d
                        }
                        quickButton("近 7 天") {
                            startDate = todayCn().plusDays(-6).toMiddayDate()
                            endDate = todayCn().toMiddayDate()
                        }
                        quickButton("未来 7 天") {
                            startDate = todayCn().toMiddayDate()
                            endDate = todayCn().plusDays(6).toMiddayDate()
                        }
                    }
                    .listRowInsets(EdgeInsets(top: 10, leading: 16, bottom: 10, trailing: 16))
                }

                Section("日期区间（北京时间）") {
                    DatePicker("开始日期", selection: $startDate, displayedComponents: .date)
                        .environment(\.timeZone, cnTimeZone)
                        .onChange(of: startDate) { _, newValue in
                            if endDate < newValue {
                                endDate = newValue
                            }
                        }
                    DatePicker("结束日期", selection: $endDate, in: startDate..., displayedComponents: .date)
                        .environment(\.timeZone, cnTimeZone)
                }
            }
            .navigationTitle("选择日期")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("确定") {
                        let s = CNDate.from(date: startDate)
                        let e = CNDate.from(date: endDate)
                        onConfirm(min(s, e), max(s, e))
                        dismiss()
                    }
                }
            }
        }
        .presentationDetents([.medium])
    }

    private func quickButton(_ title: String, action: @escaping () -> Void) -> some View {
        Button(title, action: action)
            .font(.footnote.weight(.medium))
            .buttonStyle(.glass)
    }
}
