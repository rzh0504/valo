import Foundation

/// 站点赛程时间以中国标准时间为准，展示统一使用 Asia/Shanghai，不跟随设备时区
let cnTimeZone: TimeZone = TimeZone(identifier: "Asia/Shanghai") ?? TimeZone(secondsFromGMT: 8 * 3600)!

private let cnCalendar: Calendar = {
    var cal = Calendar(identifier: .gregorian)
    cal.timeZone = cnTimeZone
    return cal
}()

/// 上海时区的纯日期值（对应 Kotlin 的 LocalDate）
struct CNDate: Hashable, Comparable, Codable, Sendable {
    let year: Int
    let month: Int
    let day: Int

    var isoString: String {
        String(format: "%04d-%02d-%02d", year, month, day)
    }

    static func < (lhs: CNDate, rhs: CNDate) -> Bool {
        if lhs.year != rhs.year { return lhs.year < rhs.year }
        if lhs.month != rhs.month { return lhs.month < rhs.month }
        return lhs.day < rhs.day
    }

    /// 上海时区日期零点 → 纪元毫秒
    func startOfDayMillis() -> Int64 {
        var comps = DateComponents()
        comps.timeZone = cnTimeZone
        comps.year = year
        comps.month = month
        comps.day = day
        comps.hour = 0
        comps.minute = 0
        comps.second = 0
        let date = cnCalendar.date(from: comps) ?? Date(timeIntervalSince1970: 0)
        return Int64((date.timeIntervalSince1970 * 1000.0).rounded())
    }

    /// 加 N 天
    func plusDays(_ days: Int) -> CNDate {
        let base = Date(timeIntervalSince1970: Double(startOfDayMillis()) / 1000.0)
        let target = cnCalendar.date(byAdding: .day, value: days, to: base) ?? base
        return CNDate.from(date: target)
    }

    /// 转为 Date（上海时区当天中午，避免跨时区 DatePicker 边界偏移）
    func toMiddayDate() -> Date {
        var comps = DateComponents()
        comps.timeZone = cnTimeZone
        comps.year = year
        comps.month = month
        comps.day = day
        comps.hour = 12
        comps.minute = 0
        comps.second = 0
        return cnCalendar.date(from: comps) ?? Date()
    }

    static func from(date: Date) -> CNDate {
        let comps = cnCalendar.dateComponents([.year, .month, .day], from: date)
        return CNDate(
            year: comps.year ?? 1970,
            month: comps.month ?? 1,
            day: comps.day ?? 1
        )
    }
}

/// 当前毫秒时间戳
func nowMillis() -> Int64 {
    Int64(Date().timeIntervalSince1970 * 1000.0)
}

/// 上海时区的「今天」
func todayCn() -> CNDate {
    CNDate.from(date: Date())
}

/// 纪元毫秒 → 上海时区日期
func epochToCNDate(_ epochMillis: Int64) -> CNDate {
    CNDate.from(date: Date(timeIntervalSince1970: Double(epochMillis) / 1000.0))
}

/// HH:mm（上海时区）
func formatTime(_ epochMillis: Int64) -> String {
    let date = Date(timeIntervalSince1970: Double(epochMillis) / 1000.0)
    let comps = cnCalendar.dateComponents([.hour, .minute], from: date)
    return String(format: "%02d:%02d", comps.hour ?? 0, comps.minute ?? 0)
}

/// M月d日
func formatCnDate(_ date: CNDate) -> String {
    "\(date.month)月\(date.day)日"
}

/// 星期X
func formatCnWeekday(_ date: CNDate) -> String {
    let d = Date(timeIntervalSince1970: Double(date.startOfDayMillis()) / 1000.0)
    // Calendar weekday: 1 = Sunday, 2 = Monday ... 7 = Saturday
    let weekday = cnCalendar.component(.weekday, from: d)
    switch weekday {
    case 2: return "星期一"
    case 3: return "星期二"
    case 4: return "星期三"
    case 5: return "星期四"
    case 6: return "星期五"
    case 7: return "星期六"
    default: return "星期日"
    }
}

/// M月d日 星期X
func formatCnDateWithWeekday(_ date: CNDate) -> String {
    "\(formatCnDate(date)) \(formatCnWeekday(date))"
}

/// yyyy年M月d日 HH:mm（上海时区）
func formatFullTime(_ epochMillis: Int64) -> String {
    let date = epochToCNDate(epochMillis)
    return "\(date.year)年\(date.month)月\(date.day)日 \(formatTime(epochMillis))"
}

/// 未开赛的相对开赛时间；已到点/已开赛返回 nil
func relativeStartLabel(startTime: Int64, now: Int64 = nowMillis()) -> String? {
    guard startTime > now else { return nil }
    let minutes = (startTime - now) / 60_000
    if minutes < 1 {
        return "即将开始"
    } else if minutes < 60 {
        return "\(minutes) 分钟后"
    } else {
        return "\(minutes / 60) 小时后"
    }
}

/// 保留 decimals 位小数的显示格式，规避浮点尾数、科学计数法与非有限值
func formatFixed(_ value: Double, decimals: Int) -> String {
    if value.isNaN { return "NaN" }
    if value.isInfinite { return value < 0 ? "-Infinity" : "Infinity" }
    if decimals <= 0 {
        return String(Int64(value.rounded()))
    }
    var factor: Int64 = 1
    for _ in 0..<decimals {
        factor *= 10
    }
    let multiplied = value * Double(factor)
    let scaled = Int64(multiplied >= 0 ? floor(multiplied + 0.5) : ceil(multiplied - 0.5))
    let sign = scaled < 0 ? "-" : ""
    let absScaled = scaled < 0 ? -scaled : scaled
    let intPart = absScaled / factor
    let fracPart = String(absScaled % factor)
    let paddedFrac = String(repeating: "0", count: max(0, decimals - fracPart.count)) + fracPart
    return "\(sign)\(intPart).\(paddedFrac)"
}

/// 胜率百分比（total 为 0 时显示占位符）
func percentText(wins: Int, total: Int) -> String {
    guard total > 0 else { return "—" }
    let pct = Int((Double(wins) * 100.0 / Double(total)).rounded())
    return "\(pct)%"
}
