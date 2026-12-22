import AppKit
import Observation
import PatroCalendar
import PatroUI

public enum Look: String, CaseIterable, Sendable {
    case auto, light, dark

    var appearance: NSAppearance? {
        switch self {
        case .auto: nil
        case .light: NSAppearance(named: .aqua)
        case .dark: NSAppearance(named: .darkAqua)
        }
    }
}

/// What the menu bar item says.
public enum BarText: String, CaseIterable, Sendable { case date, tithi, time, none }

public enum BarIcon: String, CaseIterable, Sendable { case moon, day, none }

/// Everything a person can choose, kept in the app's own defaults on this Mac.
@MainActor @Observable
public final class Preferences {
    @ObservationIgnored private let store: UserDefaults

    public var language: Language { didSet { store.set(language.rawValue, forKey: "language") } }
    public var look: Look { didSet { store.set(look.rawValue, forKey: "look") } }
    public var typeface: Typeface { didSet { store.set(typeface.rawValue, forKey: "typeface") } }
    public var shortcut: Shortcut { didSet { store.set(shortcut.stored, forKey: "shortcut") } }
    public var barText: BarText { didSet { store.set(barText.rawValue, forKey: "barText") } }
    public var barIcon: BarIcon { didSet { store.set(barIcon.rawValue, forKey: "barIcon") } }
    public var showsTithi: Bool { didSet { store.set(showsTithi, forKey: "showsTithi") } }
    public var showsHolidays: Bool { didSet { store.set(showsHolidays, forKey: "showsHolidays") } }
    public var showsSecondDate: Bool { didSet { store.set(showsSecondDate, forKey: "showsSecondDate") } }
    public var showsSecondClock: Bool { didSet { store.set(showsSecondClock, forKey: "showsSecondClock") } }
    public var opensWithOther: Bool { didSet { store.set(opensWithOther, forKey: "opensWithOther") } }
    private var otherID: String? { didSet { store.set(otherID, forKey: "otherPlace") } }

    /// Where this Mac is, from its time zone.
    public var home: Place

    /// The place for the second clock.
    public var other: Place {
        get {
            if let place = otherID.flatMap(Place.byID), place != home { return place }
            return home == .kathmandu ? .sydney : .kathmandu
        }
        set { otherID = newValue.id }
    }

    /// An icon always shows when there is no text, so that there is something to click.
    var shownIcon: BarIcon { barText == .none && barIcon == .none ? .day : barIcon }

    public init(store: UserDefaults = .standard, home: Place = .forZone(.current)) {
        func value<T: RawRepresentable<String> & Sendable>(_ key: String, _ fallback: T) -> T {
            store.string(forKey: key).flatMap(T.init) ?? fallback
        }
        func flag(_ key: String, _ fallback: Bool) -> Bool { store.object(forKey: key) as? Bool ?? fallback }
        self.store = store
        self.home = home
        language = value("language", .nepali)
        look = value("look", .auto)
        typeface = value("typeface", .anek)
        shortcut = store.string(forKey: "shortcut").flatMap(Shortcut.init(stored:)) ?? .standard
        barText = value("barText", .date)
        barIcon = value("barIcon", .moon)
        showsTithi = flag("showsTithi", true)
        showsHolidays = flag("showsHolidays", true)
        showsSecondDate = flag("showsSecondDate", true)
        showsSecondClock = flag("showsSecondClock", true)
        opensWithOther = flag("opensWithOther", false)
        otherID = store.string(forKey: "otherPlace")
    }

    /// Red in the calendar: Saturdays always, and holidays when they are shown.
    func isRed(_ day: PatroDay) -> Bool { showsHolidays ? day.isDayOff : day.weekday == 6 }
}
