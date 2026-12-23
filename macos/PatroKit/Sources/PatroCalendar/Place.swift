import Foundation
import Synchronization

/// Which skyline the sky picture draws.
public enum Skyline: Sendable { case kathmandu, sydney, gulf, city }

/// A wall clock reading: date, minute after midnight and minutes ahead of UTC.
public struct LocalMoment: Hashable, Sendable {
    public let serial: Int
    public let minute: Double
    public let offsetMinutes: Int
}

/// A place to show the sky for. Two places are equal when their `id` is.
public struct Place: Identifiable, Hashable, Sendable {
    public let id: String
    public let ne: String
    public let en: String
    public let countryNe: String
    public let countryEn: String
    public let latitude: Double
    public let longitude: Double
    public let skyline: Skyline
    /// Other names to search by.
    let also: String
    let countryAlso: String
    private let zoneID: String
    /// Only the stand-in comes with its zone. The others find theirs when asked.
    private let givenZone: TimeZone?

    public var zone: TimeZone { givenZone ?? Self.zone(zoneID) }

    public static func == (a: Place, b: Place) -> Bool { a.id == b.id }
    public func hash(into hasher: inout Hasher) { hasher.combine(id) }

    public func name(_ language: Language) -> String { language == .nepali ? ne : en }
    public func country(_ language: Language) -> String { language == .nepali ? countryNe : countryEn }

    /// Minutes ahead of UTC at an instant (minutes since the Unix epoch), read at the start of its hour.
    public func offsetMinutes(at instant: Double) -> Int {
        let hour = Date(timeIntervalSince1970: floor(instant / 60) * 3600)
        return Int(floor(Double(zone.secondsFromGMT(for: hour)) / 60))
    }

    /// The local date and time at an instant (minutes since the Unix epoch).
    public func local(at instant: Double) -> LocalMoment {
        let offset = offsetMinutes(at: instant)
        let wall = instant + Double(offset)
        let serial = floor(wall / 1440)
        return LocalMoment(serial: Int(serial), minute: wall - serial * 1440, offsetMinutes: offset)
    }

    public func local(_ date: Date) -> LocalMoment { local(at: date.timeIntervalSince1970 / 60) }
}

extension Place {
    /// The shared list, in its order.
    public static var all: [Place] { placeTable }
    /// The first places of the list, offered first.
    public static var popular: ArraySlice<Place> { placeTable.prefix(popularPlaces) }
    public static var kathmandu: Place { placeTable[0] }
    public static var sydney: Place { placeTable[1] }

    private static let byID = Dictionary(uniqueKeysWithValues: placeTable.map { ($0.id, $0) })

    public static func byID(_ id: String) -> Place? { byID[id] }

    /// The place for a time zone: the first one listed for it, else a stand-in with id "here" whose longitude is
    /// guessed from the zone's standard offset.
    public static func forZone(_ zone: TimeZone) -> Place {
        let id = zoneAliases[zone.identifier] ?? zone.identifier
        if let known = all.first(where: { (zoneAliases[$0.zoneID] ?? $0.zoneID) == id }) { return known }
        let name = (id.split(separator: "/").last.map(String.init) ?? id).replacing("_", with: " ")
        let now = Date.now
        let standard = Double(zone.secondsFromGMT(for: now)) - zone.daylightSavingTimeOffset(for: now)
        return Place(standIn: name, zone: zone, longitude: standard / 240)
    }

    private static let zones = Mutex<[String: TimeZone]>([:])

    private static func zone(_ id: String) -> TimeZone {
        zones.withLock { zones in
            if let zone = zones[id] { return zone }
            guard let zone = TimeZone(identifier: id) else { preconditionFailure("No time zone \(id)") }
            zones[id] = zone
            return zone
        }
    }

    /// The shape of a row in PlaceTable.swift.
    init(
        _ id: String, _ ne: String, _ en: String, _ countryNe: String, _ countryEn: String, _ zone: String,
        _ latitude: Double, _ longitude: Double, _ skyline: Skyline, _ also: String, _ countryAlso: String
    ) {
        (self.id, self.ne, self.en, self.countryNe, self.countryEn) = (id, ne, en, countryNe, countryEn)
        (zoneID, givenZone) = (zone, nil)
        (self.latitude, self.longitude, self.skyline) = (latitude, longitude, skyline)
        (self.also, self.countryAlso) = (also, countryAlso)
    }

    private init(standIn name: String, zone: TimeZone, longitude: Double) {
        (id, ne, en, countryNe, countryEn) = ("here", name, name, "यो ठाउँ", "This place")
        (zoneID, givenZone) = (zone.identifier, zone)
        (latitude, self.longitude, skyline) = (25, longitude, .city)
        (also, countryAlso) = ("", "")
    }
}
