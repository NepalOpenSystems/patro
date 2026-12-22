import Foundation
import PatroCalendar
import PatroUI

public enum WidgetKind: String, CaseIterable, Sendable { case today, week, month, moon, clocks, world, countdown }

/// The design's sizes. A widget is laid out at one of these and scaled to the real one.
public enum WidgetSize: Sendable {
    case small, medium, large

    var width: Double { self == .small ? 158 : 338 }
    var height: Double { self == .large ? 354 : 158 }
}

/// Everything a widget shows at one time.
public struct WidgetMoment: Sendable {
    public let date: Date
    public let language: Language
    public let home: Place
    /// The clocks, for the widgets that have them.
    public let places: [Place]

    public init(date: Date, language: Language, home: Place, places: [Place] = []) {
        self.date = date
        self.language = language
        self.home = home
        self.places = places
    }

    var instant: Double { date.timeIntervalSince1970 / 60 }
    var local: LocalMoment { home.local(at: instant) }
    var day: PatroDay? { PatroCalendar.day(local.serial) }

    /// The tithi right now, and when it ends on this place's clock.
    var tithi: (now: Tithi, until: String) {
        let nepal = Place.kathmandu.local(at: instant)
        let tithi = Astronomy.tithi(nepal.serial, minute: nepal.minute)
        let end = home.local(at: instant + tithi.end - nepal.minute)
        let clock = Names.clock(end.minute, language)
        let isTomorrow = end.serial > local.serial
        return (
            tithi,
            language(
                (isTomorrow ? "भोलि " : "") + clock + " सम्म", "until " + clock + (isTomorrow ? ", tomorrow" : ""))
        )
    }
}

/// A holiday still to come.
struct Upcoming: Identifiable {
    let day: PatroDay
    let holiday: Holiday
    let daysAway: Int

    var id: Int { day.serial }

    /// The next few, each festival once even when it lasts for days.
    static func after(_ serial: Int, count: Int) -> [Upcoming] {
        var found: [Upcoming] = []
        var last = PatroCalendar.day(serial)?.holiday
        for away in 1..<400 where found.count < count {
            guard let day = PatroCalendar.day(serial + away) else { break }
            if let holiday = day.holiday, holiday != last {
                found.append(Upcoming(day: day, holiday: holiday, daysAway: away))
            }
            last = day.holiday ?? last
        }
        return found
    }
}

/// When each widget has to be drawn again. All of it is known ahead, so the system rarely has to wake the widget.
public enum WidgetSchedule {
    public static func dates(for kind: WidgetKind, from now: Date, home: Place) -> [Date] {
        let instant = now.timeIntervalSince1970 / 60
        switch kind {
        case .clocks, .world:
            // Every minute for two hours.
            return [now] + steps(of: 1, count: 119, after: instant)
        case .today:
            // The sun moves about a point in this time.
            return merge(now, steps(of: 15, count: 32, after: instant) + midnights(1, after: instant, home))
        case .moon:
            let nepal = Place.kathmandu.local(at: instant)
            let end = instant + Astronomy.tithi(nepal.serial, minute: nepal.minute).end - nepal.minute
            return merge(
                now, steps(of: 180, count: 8, after: instant) + midnights(1, after: instant, home) + [date(end + 0.1)])
        case .week, .month, .countdown:
            return merge(now, midnights(7, after: instant, home))
        }
    }

    private static func date(_ instant: Double) -> Date { Date(timeIntervalSince1970: instant * 60) }

    private static func steps(of minutes: Double, count: Int, after instant: Double) -> [Date] {
        let first = (instant / minutes).rounded(.down) * minutes
        return (1...count).map { date(first + Double($0) * minutes) }
    }

    private static func midnights(_ count: Int, after instant: Double, _ home: Place) -> [Date] {
        let today = home.local(at: instant).serial
        return (1...count).map { days in
            // The clock may change before then, so ask for the offset near that midnight.
            let guess = Double(today + days) * 1440 - Double(home.offsetMinutes(at: instant))
            return date(Double(today + days) * 1440 - Double(home.offsetMinutes(at: guess)))
        }
    }

    private static func merge(_ now: Date, _ dates: [Date]) -> [Date] {
        [now] + Set(dates).filter { $0 > now }.sorted()
    }
}
