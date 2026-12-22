import PatroCalendar

extension Language {
    /// Picks the text for this language.
    public func callAsFunction(_ nepali: String, _ english: String) -> String { self == .nepali ? nepali : english }
}

/// The two dates of a day, the main one first. Nepali leads in Nepali and the Gregorian date in English.
public struct DayText: Hashable, Sendable {
    public struct Side: Hashable, Sendable {
        public let day: String
        public let month: String
        public let year: String
        public let weekday: String

        public var monthYear: String { month + " " + year }
        public var dayMonth: String { day + " " + month }
        public var full: String { dayMonth + " " + year }
    }

    public let main: Side
    public let second: Side

    public init(_ day: PatroDay, _ language: Language) {
        let bikram = Side(
            day: Names.digits("\(day.day)"), month: Names.month(day.month, .nepali),
            year: Names.digits("\(day.year)"), weekday: Names.weekday(day.weekday, .nepali))
        let gregorian = Side(
            day: "\(day.adDay)", month: Names.adMonthShort(day.adMonth), year: "\(day.adYear)",
            weekday: Names.weekday(day.weekday, .english))
        (main, second) = language == .nepali ? (bikram, gregorian) : (gregorian, bikram)
    }
}

extension Place {
    /// Kathmandu stands for the whole country on clocks.
    public func clockName(_ language: Language) -> String { self == .kathmandu ? country(language) : name(language) }
}
