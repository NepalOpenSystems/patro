import Foundation
import Observation
import PatroCalendar
import PatroUI

/// What the popover shows. Minutes are since 1970, in UTC, unless they say otherwise.
@MainActor @Observable
public final class PopoverModel {
    public let preferences: Preferences

    /// Set once a minute while the popover is open.
    private(set) var now: Double
    /// How far the sun has been dragged from now.
    private(set) var offset = 0.0
    private var chosenPlace: Place?
    private var chosenDay: Int?
    private var chosenMonth: Int?
    var isMenuOpen = false
    /// The offered place did not fit on the list.
    private(set) var isListFull = false
    public var isOpen = false

    @ObservationIgnored var openSettings: (SettingsPane?) -> Void = { _ in }
    let invitation: Invitation?
    @ObservationIgnored var signUp: () -> Void = {}
    @ObservationIgnored var opened: () -> Void = {}
    @ObservationIgnored public var quit: () -> Void = {}

    init(preferences: Preferences, invitation: Invitation? = nil, now: Date = .now) {
        self.preferences = preferences
        self.invitation = invitation
        self.now = now.timeIntervalSince1970 / 60
    }

    /// Back to today, for the next time it opens.
    public func reset(to date: Date = .now) {
        (offset, chosenPlace, chosenDay, chosenMonth, isMenuOpen) = (0, nil, nil, nil, false)
        isListFull = false
        tick(date)
    }

    public func tick(_ date: Date = .now) { now = date.timeIntervalSince1970 / 60 }

    var opening: Place { preferences.opensWithOther ? preferences.other ?? preferences.home : preferences.home }

    var places: [Place] {
        guard preferences.showsSecondClock, let other = preferences.other else { return [opening] }
        return [preferences.home, other]
    }

    /// Answers the question of the first opening.
    func answerOffer(_ isWanted: Bool) {
        isListFull = !preferences.answerOffer(isWanted)
        (chosenPlace, chosenDay, chosenMonth) = (nil, nil, nil)
    }

    var place: Place {
        if let chosenPlace, places.contains(chosenPlace) { return chosenPlace }
        return opening
    }

    var instant: Double { now + offset }
    var today: Int { place.local(at: now).serial }
    /// The day under the sun, before any other day is picked.
    var sunDay: Int { place.local(at: instant).serial }
    var selected: Int { chosenDay ?? sunDay }
    var month: Int { chosenMonth ?? PatroCalendar.day(selected)?.monthIndex ?? 0 }

    func pick(place: Place) {
        (chosenPlace, chosenDay, chosenMonth) = (place, nil, nil)
    }

    func pick(day: PatroDay) {
        (chosenDay, chosenMonth) = (day.serial, day.monthIndex)
    }

    func turn(by months: Int) {
        let next = month + months
        if (0..<PatroCalendar.monthCount).contains(next) { chosenMonth = next }
    }

    /// Moves the sun to a minute of the shown day, in the place's own time.
    func scrub(to minute: Double) { offset += minute - place.local(at: instant).minute }

    /// The tithi for the footer: right now for the current day, and at sunrise for others.
    var tithi: TithiText {
        let language = preferences.language
        let nepal = Place.kathmandu.local(at: instant)
        let isLive = selected == sunDay
        let base = isLive ? nepal.serial : selected
        let tithi =
            isLive
            ? Astronomy.tithi(nepal.serial, minute: nepal.minute)
            : Astronomy.tithi(selected, minute: Astronomy.sun(selected).rise)
        let end = place.local(at: Double(base) * 1440 + tithi.end - 345)
        let next = Names.tithi((tithi.index + 1) % 30, language)
        let clock = Names.clock(end.minute, language)
        let isTomorrow = end.serial > selected
        return TithiText(
            index: tithi.index, elongation: tithi.elongation,
            until: language(
                (isTomorrow ? "भोलि " : "") + "\(clock) सम्म, त्यसपछि \(next)",
                "Until \(clock)" + (isTomorrow ? " tomorrow" : "") + ", then \(next)"))
    }
}

struct TithiText: Equatable {
    let index: Int
    let elongation: Double
    let until: String
}

/// The weeks of a Nepali month, with the days around it that fill the first and last rows.
struct MonthGrid: Equatable {
    let month: Int
    /// Nil past either end of the calendar.
    let days: [PatroDay?]

    init(month: Int) {
        self.month = month
        let first = PatroCalendar.monthStart(month)
        let length = PatroCalendar.monthLength(month)
        let lead = PatroCalendar.day(first)?.weekday ?? 0
        let rows = (lead + length + 6) / 7
        days = (0..<rows * 7).map { PatroCalendar.day(first - lead + $0) }
    }

    var rows: Int { days.count / 7 }
}
