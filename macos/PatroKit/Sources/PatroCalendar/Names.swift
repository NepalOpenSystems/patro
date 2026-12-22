import Foundation

public enum Language: String, CaseIterable, Sendable, Codable {
    case nepali = "ne"
    case english = "en"
}

/// A clock reading in parts: the Nepali time of day goes `before`, English AM or PM `after`.
public struct ClockParts: Hashable, Sendable {
    public let before: String
    public let time: String
    public let after: String
}

private let monthsNe = [
    "वैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज", "कात्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत",
]
private let monthsEn = [
    "Baisakh", "Jestha", "Asar", "Shrawan", "Bhadra", "Ashwin", "Kartik", "Mangsir", "Poush", "Magh",
    "Falgun", "Chaitra",
]
private let weekNe = [
    "आइतबार", "सोमबार", "मंगलबार", "बुधबार", "बिहीबार", "शुक्रबार", "शनिबार",
]
private let weekNeShort = [
    "आइत", "सोम", "मंगल", "बुध", "बिही", "शुक्र", "शनि",
]
private let weekEn = [
    "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday",
]
private let adMonths = [
    "January", "February", "March", "April", "May", "June", "July", "August", "September", "October",
    "November", "December",
]
private let tithiNe = [
    "प्रतिपदा", "द्वितीया", "तृतीया", "चतुर्थी", "पञ्चमी", "षष्ठी", "सप्तमी", "अष्टमी", "नवमी", "दशमी",
    "एकादशी", "द्वादशी", "त्रयोदशी", "चतुर्दशी",
]
private let tithiEn = [
    "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami", "Shashthi", "Saptami", "Ashtami", "Navami",
    "Dashami", "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi",
]
private let purnima = 14
private let aunsi = 29

/// Month and weekday arguments start at 0 (Baisakh, January, Sunday).
public enum Names {
    public static func month(_ m: Int, _ l: Language) -> String { l == .nepali ? monthsNe[m] : monthsEn[m] }
    public static func weekday(_ w: Int, _ l: Language) -> String { l == .nepali ? weekNe[w] : weekEn[w] }
    public static func weekdayShort(_ w: Int, _ l: Language) -> String {
        l == .nepali ? weekNeShort[w] : String(weekEn[w].prefix(3))
    }
    public static func adMonth(_ m: Int) -> String { adMonths[m] }
    public static func adMonthShort(_ m: Int) -> String { String(adMonths[m].prefix(3)) }

    public static func tithi(_ index: Int, _ l: Language) -> String {
        switch index {
        case purnima: l == .nepali ? "पूर्णिमा" : "Purnima"
        case aunsi: l == .nepali ? "औंसी" : "Aunsi"
        default: l == .nepali ? tithiNe[index % 15] : tithiEn[index % 15]
        }
    }

    public static func paksha(_ index: Int, _ l: Language) -> String {
        if l == .nepali { return index < 15 ? "शुक्ल पक्ष" : "कृष्ण पक्ष" }
        return index < 15 ? "Shukla, waxing" : "Krishna, waning"
    }

    /// Ekadashi, Purnima and Aunsi.
    public static func isKeyTithi(_ index: Int) -> Bool { index % 15 == 10 || index == purnima || index == aunsi }

    public static func number(_ n: Int, _ l: Language) -> String { l == .nepali ? digits("\(n)") : "\(n)" }

    /// Replaces 0-9 with Devanagari digits.
    public static func digits(_ s: String) -> String {
        var out = String.UnicodeScalarView()
        for scalar in s.unicodeScalars {
            if ("0"..."9").contains(scalar), let digit = Unicode.Scalar(scalar.value - 0x30 + 0x0966) {
                out.append(digit)
            } else {
                out.append(scalar)
            }
        }
        return String(out)
    }

    public static func clock(_ minute: Double, _ l: Language) -> String {
        let parts = clockParts(minute, l)
        return l == .nepali ? "\(parts.before) \(parts.time)" : "\(parts.time) \(parts.after)"
    }

    public static func clockParts(_ minute: Double, _ l: Language) -> ClockParts {
        let total = (Int(floor(minute + 0.5)) % 1440 + 1440) % 1440
        let hour = total / 60
        let minutes = total % 60
        let time = "\(hour % 12 == 0 ? 12 : hour % 12):\(minutes < 10 ? "0" : "")\(minutes)"
        guard l == .nepali else { return ClockParts(before: "", time: time, after: hour < 12 ? "AM" : "PM") }
        let period =
            switch hour {
            case 4..<12: "बिहान"
            case 12..<16: "दिउँसो"
            case 16..<19: "साँझ"
            default: "राति"
            }
        return ClockParts(before: period, time: digits(time), after: "")
    }
}
