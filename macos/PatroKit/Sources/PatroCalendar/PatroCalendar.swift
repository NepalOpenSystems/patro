/// Days since 1970-01-01 to a proleptic Gregorian date and back, after Howard Hinnant's algorithms.
struct ADDate {
    let year: Int
    /// 0...11
    let month: Int
    let day: Int

    init(serial: Int) {
        let z = serial + 719468
        let era = (z >= 0 ? z : z - 146096) / 146097
        let doe = z - era * 146097
        let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        let doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        let mp = (5 * doy + 2) / 153
        day = doy - (153 * mp + 2) / 5 + 1
        month = mp < 10 ? mp + 2 : mp - 10
        year = yoe + era * 400 + (month < 2 ? 1 : 0)
    }

    /// `month` is 0...11.
    static func serial(year: Int, month: Int, day: Int) -> Int {
        let y = month < 2 ? year - 1 : year
        let era = (y >= 0 ? y : y - 399) / 400
        let yoe = y - era * 400
        let doy = (153 * (month < 2 ? month + 10 : month - 2) + 2) / 5 + day - 1
        return era * 146097 + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719468
    }
}

public struct Holiday: Hashable, Sendable {
    public let ne: String
    public let en: String

    public func name(_ language: Language) -> String { language == .nepali ? ne : en }
}

/// Public holidays for everyone, by month and day. Only 2083 BS is known so far.
private let holidays2083: [Int: Holiday] = {
    var table: [Int: Holiday] = [:]
    func put(_ month: Int, _ days: ClosedRange<Int>, _ ne: String, _ en: String) {
        for day in days { table[month * 100 + day] = Holiday(ne: ne, en: en) }
    }
    put(1, 1...1, "नयाँ वर्ष २०८३", "Nepali New Year")
    put(1, 18...18, "बुद्ध जयन्ती, मजदुर दिवस", "Buddha Jayanti, Labour Day")
    put(2, 15...15, "गणतन्त्र दिवस", "Republic Day")
    put(5, 12...12, "रक्षाबन्धन", "Raksha Bandhan")
    put(5, 19...19, "कृष्ण जन्माष्टमी", "Krishna Janmashtami")
    put(6, 3...3, "संविधान दिवस", "Constitution Day")
    put(6, 25...25, "घटस्थापना", "Ghatasthapana")
    put(6, 31...31, "दशैं बिदा", "Dashain holiday")
    put(7, 29...29, "छठ पर्व", "Chhath")
    put(9, 9...9, "उधौली, योमरी पुन्हि", "Udhauli, Yomari Punhi")
    put(9, 10...10, "क्रिसमस", "Christmas Day")
    put(9, 15...15, "तमु ल्होसार", "Tamu Lhosar")
    put(9, 27...27, "पृथ्वी जयन्ती", "Prithvi Jayanti")
    put(10, 1...1, "माघे संक्रान्ति", "Maghe Sankranti")
    put(10, 16...16, "शहीद दिवस", "Martyrs’ Day")
    put(10, 24...24, "सोनाम ल्होसार", "Sonam Lhosar")
    put(11, 7...7, "प्रजातन्त्र दिवस", "Democracy Day")
    put(11, 22...22, "महाशिवरात्रि", "Maha Shivaratri")
    put(11, 24...24, "महिला दिवस", "Women’s Day")
    put(11, 25...25, "ग्याल्पो ल्होसार", "Gyalpo Lhosar")
    put(12, 7...7, "फागु पूर्णिमा (पहाड)", "Fagu Purnima (hills)")
    put(12, 8...8, "फागु पूर्णिमा (तराई)", "Fagu Purnima (Terai)")
    put(7, 1...6, "दशैं बिदा", "Dashain holiday")
    put(7, 22...26, "तिहार बिदा", "Tihar holiday")
    return table
}()

/// 13 April 1918 as days since 1970-01-01: the first day of 1 Baisakh 1975 BS.
private let tableStart = -18891

/// Month lengths minus 29, twelve digits a year, 1975 to 2100 BS. Later years are forecasts.
private let monthTable: StaticString = """
    223321101011232321110012132321110102223222101011223321101011232321110012222322011011223222101011\
    223321101011232321110012222322011011223222101011232321101011232321110012222322011011223222101011\
    232321110011232321110102223222101011223222101011232321110011232321110102223222101011223222101011\
    232321110012132321110102223222101011223321101011232321110012132321110102223222101011223321101011\
    232321110012222322011002223222101011223321101011232321110012222322011011223222101011223321101011\
    232321110012222322011011223222101011232321101011232321110102222322101011223222101011232321110011\
    232321110102222322101011223222101011232321110012132321110102223222101011223231101011232321110012\
    132321110102223222101011223321101011232321110012132322011002223222101011223321101011232321110012\
    222322011011223222101011223321101011232321110012222322011011223222101011232321101011232321110012\
    222322101011223222101011232321110011232321110102222322101011223222101011232321110011232321110102\
    223222101011223231101011232321110012132321110102223222101011223321101011232321110012222322010102\
    223222101011223321101011232321110012222322011002223222101011223321101011232321110012222322011011\
    223222101011232321101011232321110012222322101011223222101011232321110011232321110102222322101011\
    223222101011232321110011232321110102223222101011223222101011223221110111232312110111132321110111\
    223222101111123312110111132321110111132321110111223222110111123321110111132321110111223221110111\
    223222101111123321101011232321110111223222010102223222100111232312101011
    """

/// First day of every month, plus the day after the last one.
private let monthStarts: [Int] = monthTable.withUTF8Buffer { digits in
    var starts = [tableStart]
    starts.reserveCapacity(digits.count + 1)
    var next = tableStart
    for digit in digits {
        next += 29 + Int(digit - UInt8(ascii: "0"))
        starts.append(next)
    }
    return starts
}

/// The Bikram Sambat calendar, 1975 to 2100 BS. Serials are days since 1970-01-01.
public enum PatroCalendar {
    public static let firstYear = 1975
    public static let lastYear = 2100
    /// The last year with an official calendar. Move it once the next one is out.
    public static let lastOfficialYear = 2083
    public static let monthCount = monthStarts.count - 1

    /// Running month number for a BS year and a month in 0...11.
    public static func monthIndex(year: Int, month: Int) -> Int { (year - firstYear) * 12 + month }

    public static func monthLength(_ index: Int) -> Int { monthStarts[index + 1] - monthStarts[index] }

    /// Serial of the first day; `monthCount` itself gives the day after the table.
    public static func monthStart(_ index: Int) -> Int { monthStarts[index] }

    /// The day for a serial, or nil outside the table.
    public static func day(_ serial: Int) -> PatroDay? {
        guard serial >= tableStart, serial < monthStarts[monthCount] else { return nil }
        var low = 0
        var high = monthCount
        while high - low > 1 {
            let mid = (low + high) / 2
            if monthStarts[mid] <= serial { low = mid } else { high = mid }
        }
        let ad = ADDate(serial: serial)
        let year = firstYear + low / 12
        let day = serial - monthStarts[low] + 1
        return PatroDay(
            serial: serial, monthIndex: low, year: year, month: low % 12, day: day,
            // 1970-01-01 was a Thursday.
            weekday: ((serial + 4) % 7 + 7) % 7,
            adYear: ad.year, adMonth: ad.month, adDay: ad.day,
            holiday: year == 2083 ? holidays2083[(low % 12 + 1) * 100 + day] : nil,
            tithiIndex: Astronomy.tithiIndex(serial, minute: Astronomy.sun(serial).rise))
    }

    /// First day and length of the AD month a serial is in.
    public static func adMonth(containing serial: Int) -> Range<Int> {
        let ad = ADDate(serial: serial)
        let start = ADDate.serial(year: ad.year, month: ad.month, day: 1)
        let next = ad.month == 11 ? (ad.year + 1, 0) : (ad.year, ad.month + 1)
        return start..<ADDate.serial(year: next.0, month: next.1, day: 1)
    }
}

/// One day. Months are 0...11, `weekday` is 0 for Sunday.
public struct PatroDay: Hashable, Sendable, Identifiable {
    public let serial: Int
    public let monthIndex: Int
    public let year: Int
    public let month: Int
    public let day: Int
    public let weekday: Int
    public let adYear: Int
    public let adMonth: Int
    public let adDay: Int
    public let holiday: Holiday?
    /// 0...29, the tithi running at sunrise in Kathmandu.
    public let tithiIndex: Int

    public var id: Int { serial }
    public var isDayOff: Bool { weekday == 6 || holiday != nil }

    /// The tithi running at sunrise in Kathmandu, with its start and end.
    public var tithi: Tithi { Astronomy.tithi(serial, minute: Astronomy.sun(serial).rise) }
}
