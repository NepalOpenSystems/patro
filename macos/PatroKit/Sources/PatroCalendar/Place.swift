import Foundation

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
    public let zone: TimeZone
    public let latitude: Double
    public let longitude: Double
    public let skyline: Skyline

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
    public static let kathmandu = known(
        "ktm", "काठमाडौं", "Kathmandu", "नेपाल", "Nepal", "Asia/Kathmandu", 27.7172, 85.324, .kathmandu)
    public static let sydney = known(
        "syd", "सिड्नी", "Sydney", "अस्ट्रेलिया", "Australia", "Australia/Sydney", -33.8688, 151.2093, .sydney)

    public static let all: [Place] = [
        kathmandu,
        sydney,
        known("mel", "मेलबर्न", "Melbourne", "अस्ट्रेलिया", "Australia", "Australia/Melbourne", -37.8136, 144.9631),
        known("doh", "दोहा", "Doha", "कतार", "Qatar", "Asia/Qatar", 25.2854, 51.531, .gulf),
        known("dxb", "दुबई", "Dubai", "यूएई", "UAE", "Asia/Dubai", 25.2048, 55.2708, .gulf),
        known("ruh", "रियाद", "Riyadh", "साउदी अरब", "Saudi Arabia", "Asia/Riyadh", 24.7136, 46.6753, .gulf),
        known("kul", "क्वालालम्पुर", "Kuala Lumpur", "मलेसिया", "Malaysia", "Asia/Kuala_Lumpur", 3.139, 101.6869),
        known("tyo", "टोकियो", "Tokyo", "जापान", "Japan", "Asia/Tokyo", 35.6762, 139.6503),
        known("sel", "सोल", "Seoul", "दक्षिण कोरिया", "South Korea", "Asia/Seoul", 37.5665, 126.978),
        known("del", "दिल्ली", "Delhi", "भारत", "India", "Asia/Kolkata", 28.6139, 77.209),
        known("lon", "लन्डन", "London", "बेलायत", "United Kingdom", "Europe/London", 51.5074, -0.1278),
        known("lis", "लिस्बन", "Lisbon", "पोर्चुगल", "Portugal", "Europe/Lisbon", 38.7223, -9.1393),
        known("nyc", "न्यूयोर्क", "New York", "अमेरिका", "United States", "America/New_York", 40.7128, -74.006),
        known("dfw", "डालस", "Dallas", "अमेरिका", "United States", "America/Chicago", 32.7767, -96.797),
        known("lax", "लस एन्जलस", "Los Angeles", "अमेरिका", "United States", "America/Los_Angeles", 34.0522, -118.2437),
        known("tor", "टोरन्टो", "Toronto", "क्यानडा", "Canada", "America/Toronto", 43.6532, -79.3832),
    ]

    private static let byID = Dictionary(uniqueKeysWithValues: all.map { ($0.id, $0) })

    public static func byID(_ id: String) -> Place? { byID[id] }

    /// The place for a time zone: a known one, else a stand-in with id "here" whose longitude is
    /// guessed from the zone's standard offset.
    public static func forZone(_ zone: TimeZone) -> Place {
        let id =
            switch zone.identifier {
            case "Asia/Katmandu": "Asia/Kathmandu"
            case "Asia/Calcutta": "Asia/Kolkata"
            default: zone.identifier
            }
        if let known = all.first(where: { $0.zone.identifier == id }) { return known }
        let name = (id.split(separator: "/").last.map(String.init) ?? id).replacing("_", with: " ")
        let now = Date.now
        let standard = Double(zone.secondsFromGMT(for: now)) - zone.daylightSavingTimeOffset(for: now)
        return Place(
            id: "here", ne: name, en: name, countryNe: "यो ठाउँ", countryEn: "This place", zone: zone, latitude: 25,
            longitude: standard / 240, skyline: .city)
    }

    private static func known(
        _ id: String, _ ne: String, _ en: String, _ countryNe: String, _ countryEn: String, _ zone: String,
        _ latitude: Double, _ longitude: Double, _ skyline: Skyline = .city
    ) -> Place {
        guard let zone = TimeZone(identifier: zone) else { preconditionFailure("No time zone \(zone)") }
        return Place(
            id: id, ne: ne, en: en, countryNe: countryNe, countryEn: countryEn, zone: zone, latitude: latitude,
            longitude: longitude, skyline: skyline)
    }
}
