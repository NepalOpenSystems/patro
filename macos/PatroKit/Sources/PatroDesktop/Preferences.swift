import AppKit
import Observation
import PatroCalendar
import PatroSync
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

    /// The person's places in their order, the same on all their devices. Nil until they first choose one.
    private var placeIDs: [String]? { didSet { store.set(placeIDs, forKey: "places") } }
    /// The place that was offered and not wanted.
    private var declinedID: String? { didSet { store.set(declinedID, forKey: "declinedPlace") } }

    public let themes: Themes

    /// Where this Mac is, from its time zone.
    public var here: Place

    /// Whether the person agreed to have the place this Mac is in.
    private var usesHere: Bool { placeIDs?.contains(here.id) ?? false }

    /// The first clock: Nepal, until someone abroad adds their own place.
    public var home: Place { usesHere ? here : .kathmandu }

    /// The places beside home, in the person's order.
    var others: [Place] { (placeIDs ?? []).compactMap(place).filter { $0 != home } }

    /// The place for the second clock. Nepal has none until one is picked.
    public var other: Place? {
        let others = others
        return others.first { $0.id == otherID } ?? others.first
    }

    /// Which of the places the second clock shows.
    func show(_ place: Place) { otherID = place.id }

    /// Whether the account would refuse the list. The stand-in is not sent, so it does not count.
    private static func isTooLong(_ ids: [String]) -> Bool { ids.count { $0 != standIn } > Merge.mostPlaces }

    /// Adds a place, and shows it, or takes it away. False when there is no room for one more.
    @discardableResult
    func toggle(_ place: Place) -> Bool {
        guard place != home else { return true }
        let ids = placeIDs ?? [home.id]
        if ids.contains(place.id) {
            placeIDs = ids.filter { $0 != place.id }
            if otherID == place.id { otherID = nil }
            guard other == nil else { return true }
            opensWithOther = false
            if barText == .time { barText = .date }
        } else {
            guard place.id == Self.standIn || !Self.isTooLong(ids + [place.id]) else { return false }
            placeIDs = ids + [place.id]
            show(place)
        }
        return true
    }

    /// The Mac's own place may not be on the list.
    private func place(_ id: String) -> Place? { id == here.id ? here : Place.byID(id) }

    /// The place to offer, when the person has not answered for it yet.
    var offeredPlace: Place? { usesHere || here == .kathmandu || here.id == declinedID ? nil : here }

    /// False when there is no room to add it.
    @discardableResult
    func answerOffer(_ isWanted: Bool) -> Bool {
        if isWanted {
            let rest = (placeIDs ?? []).filter { $0 != here.id && $0 != Place.kathmandu.id }
            let ids = [here.id] + (here == .kathmandu ? [] : [Place.kathmandu.id]) + rest
            guard !Self.isTooLong(ids) else { return false }
            placeIDs = ids
        } else {
            declinedID = here.id
        }
        return true
    }

    /// An icon always shows when there is no text, so that there is something to click.
    var shownIcon: BarIcon { barText == .none && barIcon == .none ? .day : barIcon }

    public init(store: UserDefaults = .standard, here: Place = .forZone(.current), themeFolder: URL? = nil) {
        func value<T: RawRepresentable<String> & Sendable>(_ key: String, _ fallback: T) -> T {
            store.string(forKey: key).flatMap(T.init) ?? fallback
        }
        func flag(_ key: String, _ fallback: Bool) -> Bool { store.object(forKey: key) as? Bool ?? fallback }
        self.store = store
        self.here = here
        themes = Themes(store: store, folder: themeFolder)
        placeIDs = store.stringArray(forKey: "places") ?? Self.oldPlaces(store, here)
        declinedID = store.string(forKey: "declinedPlace")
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
        nameStandIn()
    }

    /// A zone that once had only the stand-in may have a place of its own now. What was saved as "here" is that place.
    private func nameStandIn() {
        guard here.id != Self.standIn else { return }
        func named(_ id: String) -> String { id == Self.standIn ? here.id : id }
        if let ids = placeIDs, ids.contains(Self.standIn) {
            var seen: Set<String> = []
            placeIDs = ids.map(named).filter { seen.insert($0).inserted }
            // Property observers do not run while the object is being made.
            store.set(placeIDs, forKey: "places")
        }
        if otherID == Self.standIn {
            otherID = here.id
            store.set(otherID, forKey: "otherPlace")
        }
        if declinedID == Self.standIn {
            declinedID = here.id
            store.set(declinedID, forKey: "declinedPlace")
        }
    }

    /// The first version kept two places, and only one of them for the account.
    private static func oldPlaces(_ store: UserDefaults, _ here: Place) -> [String]? {
        let other = store.string(forKey: "otherPlace")
        let first = store.bool(forKey: "usesMacPlace") ? here.id : nil
        guard first != nil || other != nil else { return nil }
        var ids: [String] = []
        for id in [first, Place.kathmandu.id, other].compactMap(\.self) where !ids.contains(id) { ids.append(id) }
        store.set(ids, forKey: "places")
        return ids
    }

    /// Red in the calendar: Saturdays always, and holidays when they are shown.
    func isRed(_ day: PatroDay) -> Bool { showsHolidays ? day.isDayOff : day.weekday == 6 }

    // MARK: Shared with the person's other devices

    static let sharedFields: Set = [
        "language", "look", "font", "theme", "showTithi", "showHolidays", "showSecondDate", "showSecondClock",
        "openWithOther", "otherPlace", Merge.places,
    ]

    /// Where this Mac is, if that is not on the list.
    private static let standIn = "here"

    /// The settings that the account keeps, by its names. What the person never chose is left out.
    var shared: Merge.Settings {
        // Every property is read, so that watching this sees each change.
        let all: [(field: String, key: String, value: Value?)] = [
            ("language", "language", .string(language.rawValue)),
            ("look", "look", .string(look.rawValue)),
            ("font", "typeface", .string(typeface.rawValue)),
            ("theme", "theme", themes.chosen.map(Value.string)),
            ("showTithi", "showsTithi", .bool(showsTithi)),
            ("showHolidays", "showsHolidays", .bool(showsHolidays)),
            ("showSecondDate", "showsSecondDate", .bool(showsSecondDate)),
            ("showSecondClock", "showsSecondClock", .bool(showsSecondClock)),
            ("openWithOther", "opensWithOther", .bool(opensWithOther)),
            // The place without a name of its own says where this Mac is, which is nobody else's business.
            (
                Merge.places, "places",
                placeIDs.map { .strings(Array($0.filter { $0 != Self.standIn }.prefix(Merge.mostPlaces))) }
            ),
            ("otherPlace", "otherPlace", otherID.flatMap { $0 == Self.standIn ? nil : .string($0) }),
        ]
        return Dictionary(
            uniqueKeysWithValues: all.compactMap { item in
                store.object(forKey: item.key) == nil ? nil : item.value.map { (item.field, $0) }
            })
    }

    /// Takes over settings from the account. Unknown values change nothing.
    func take(_ settings: Merge.Settings) {
        let now = shared
        func take<T: Equatable>(
            _ path: ReferenceWritableKeyPath<Preferences, T>, _ field: String, _ key: String, _ fallback: T,
            _ read: (Value) -> T?
        ) {
            guard settings[field] != now[field] else { return }
            if let value = settings[field] {
                if let value = read(value) { self[keyPath: path] = value }
            } else {
                self[keyPath: path] = fallback
                store.removeObject(forKey: key)
            }
        }
        take(\.language, "language", "language", .nepali) { $0.string.flatMap(Language.init) }
        take(\.look, "look", "look", .auto) { $0.string.flatMap(Look.init) }
        take(\.typeface, "font", "typeface", .anek) { $0.string.flatMap(Typeface.init) }
        take(\.showsTithi, "showTithi", "showsTithi", true, \.bool)
        take(\.showsHolidays, "showHolidays", "showsHolidays", true, \.bool)
        take(\.showsSecondDate, "showSecondDate", "showsSecondDate", true, \.bool)
        take(\.showsSecondClock, "showSecondClock", "showsSecondClock", true, \.bool)
        if settings[Merge.places] != now[Merge.places] {
            let ids = settings[Merge.places]?.strings
            // One that only a newer version knows stays on the list, unseen.
            if let ids {
                placeIDs = (placeIDs ?? []).filter { $0 == Self.standIn } + ids
            } else {
                placeIDs = nil
                store.removeObject(forKey: "places")
            }
        }
        if settings["otherPlace"] != now["otherPlace"] { otherID = settings["otherPlace"]?.string }
        take(\.opensWithOther, "openWithOther", "opensWithOther", false, \.bool)
        if settings["theme"] != now["theme"] { themes.take(chosen: settings["theme"]?.string) }
    }
}
