import Foundation

/// Minutes `start` and `end` are Nepal time, relative to the midnight of the day asked about.
public struct Tithi: Hashable, Sendable {
    public let index: Int
    public let elongation: Double
    public let start: Double
    public let end: Double
}

/// Angles in degrees; `noon`, `rise` and `set` in minutes after local midnight.
public struct SunDay: Hashable, Sendable {
    public let latitude: Double
    public let declination: Double
    public let noon: Double
    public let rise: Double
    public let set: Double
}

/// Angles in degrees; `lit` is the lit share, 0 to 1.
public struct MoonPosition: Hashable, Sendable {
    public let altitude: Double
    public let hourAngle: Double
    public let elongation: Double
    public let lit: Double
    public let tilt: Double
    public let face: Double
}

/// Nil when the moon does not rise or set that day.
public struct MoonTimes: Hashable, Sendable {
    public let rise: Double?
    public let set: Double?
}

/// Nepal time is UTC+5:45.
private let nepalOffset = 345
private let rad = Double.pi / 180

private func sind(_ degrees: Double) -> Double { sin(degrees * rad) }
private func cosd(_ degrees: Double) -> Double { cos(degrees * rad) }
private func tand(_ degrees: Double) -> Double { tan(degrees * rad) }

private func mod(_ x: Double, _ n: Double) -> Double {
    (x.truncatingRemainder(dividingBy: n) + n).truncatingRemainder(dividingBy: n)
}

/// Julian centuries from J2000 for a civil date and minute in Nepal time.
private func centuries(_ serial: Int, _ minute: Double) -> Double {
    (Double(serial) + (minute - Double(nepalOffset)) / 1440 + 2440587.5 + 69.0 / 86400 - 2_451_545) / 36525
}

private func sunLongitude(_ t: Double) -> Double {
    let m = 357.52911 + 35999.05029 * t
    let mean = 280.46646 + 36000.76983 * t
    let centre = (1.914602 - 0.004817 * t) * sind(m) + 0.019993 * sind(2 * m) + 0.000289 * sind(3 * m)
    return mean + centre - 0.00569
}

private func moonLongitude(_ t: Double) -> Double {
    let l = 218.3164477 + 481267.88123421 * t
    let d = 297.8501921 + 445267.1114034 * t
    let s = 357.5291092 + 35999.0502909 * t
    let m = 134.9633964 + 477198.8675055 * t
    let f = 93.272095 + 483202.0175233 * t
    var sum = l
    sum += 6.288774 * sind(m)
    sum += 1.274027 * sind(2 * d - m)
    sum += 0.658314 * sind(2 * d)
    sum += 0.213618 * sind(2 * m)
    sum -= 0.185116 * sind(s)
    sum -= 0.114332 * sind(2 * f)
    sum += 0.058793 * sind(2 * d - 2 * m)
    sum += 0.057066 * sind(2 * d - s - m)
    sum += 0.053322 * sind(2 * d + m)
    sum += 0.045758 * sind(2 * d - s)
    sum -= 0.040923 * sind(s - m)
    sum -= 0.03472 * sind(d)
    sum -= 0.030383 * sind(s + m)
    sum += 0.015327 * sind(2 * d - 2 * f)
    sum -= 0.012528 * sind(m + 2 * f)
    sum += 0.01098 * sind(m - 2 * f)
    sum += 0.010675 * sind(4 * d - m)
    sum += 0.010034 * sind(3 * m)
    sum += 0.008548 * sind(4 * d - 2 * m)
    sum -= 0.007888 * sind(2 * d + s - m)
    sum -= 0.006766 * sind(2 * d + s)
    sum -= 0.005163 * sind(d - m)
    return sum
}

/// The moon's ecliptic longitude ahead of the sun's, 0 to 360.
private func elongation(_ serial: Int, _ minute: Double) -> Double {
    let t = centuries(serial, minute)
    return mod(moonLongitude(t) - sunLongitude(t), 360)
}

public enum Astronomy {
    private static let bisections = 24
    private static let tithiSpan = 1700.0

    public static func sun(_ serial: Int, at place: Place = .kathmandu) -> SunDay {
        let offset: Int
        if place == .kathmandu {
            offset = nepalOffset
        } else {
            let midnight = Double(serial) * 1440
            offset = place.offsetMinutes(at: midnight + 720 - Double(place.offsetMinutes(at: midnight)))
        }
        let t = centuries(serial, Double(720 + nepalOffset - offset))
        let longitude = sunLongitude(t)
        let obliquity = 23.4373
        let declination = asin(sind(obliquity) * sind(longitude)) / rad
        let rightAscension = atan2(cosd(obliquity) * sind(longitude), cosd(longitude)) / rad
        let meanLongitude = 280.46646 + 36000.76983 * t
        let equationOfTime = mod(meanLongitude - 0.0057 - rightAscension + 180, 360) - 180
        let noon = Double(720 + offset) - 4 * place.longitude - 4 * equationOfTime
        let cosHour =
            (sind(-0.833) - sind(place.latitude) * sind(declination)) / (cosd(place.latitude) * cosd(declination))
        let hour = acos(min(max(cosHour, -1), 1)) / rad
        return SunDay(
            latitude: place.latitude, declination: declination, noon: noon, rise: noon - 4 * hour, set: noon + 4 * hour)
    }

    /// The sun's height in degrees at a local minute.
    public static func altitude(_ sun: SunDay, _ minute: Double) -> Double {
        let up = sind(sun.latitude) * sind(sun.declination)
        return asin(up + cosd(sun.latitude) * cosd(sun.declination) * cosd((minute - sun.noon) / 4)) / rad
    }

    public static func tithi(_ serial: Int, minute: Double) -> Tithi {
        let now = elongation(serial, minute)
        let index = Int(floor(now / 12))
        let from = Double(index * 12)

        var low = minute
        var high = minute + tithiSpan
        for _ in 0..<bisections {
            let mid = (low + high) / 2
            if mod(elongation(serial, mid) - from, 360) < 12 { low = mid } else { high = mid }
        }
        let end = low

        low = minute - tithiSpan
        high = minute
        for _ in 0..<bisections {
            let mid = (low + high) / 2
            if mod(elongation(serial, mid) - from + 180, 360) >= 180 { high = mid } else { low = mid }
        }
        return Tithi(index: index, elongation: now, start: high, end: end)
    }

    /// 0...29 at a minute in Nepal time, without searching for the start and end.
    public static func tithiIndex(_ serial: Int, minute: Double) -> Int { Int(floor(elongation(serial, minute) / 12)) }

    public static func moon(_ serial: Int, minute: Double, at place: Place) -> MoonPosition {
        let midnight = Double(serial) * 1440
        let offset = Double(place.offsetMinutes(at: midnight + minute - Double(place.offsetMinutes(at: midnight))))
        let t = centuries(serial, minute + Double(nepalOffset) - offset)
        let d = 297.8501921 + 445267.1114034 * t
        let m = 134.9633964 + 477198.8675055 * t
        let f = 93.272095 + 483202.0175233 * t
        let l = moonLongitude(t)
        let obliquity = 23.4393 - 0.013 * t
        var b = 5.128122 * sind(f)
        b += 0.280602 * sind(m + f)
        b += 0.277693 * sind(m - f)
        b += 0.173237 * sind(2 * d - f)
        b += 0.055413 * sind(2 * d - m + f)
        b += 0.046271 * sind(2 * d - m - f)
        b += 0.032573 * sind(2 * d + f)
        let dec = asin(sind(b) * cosd(obliquity) + cosd(b) * sind(obliquity) * sind(l)) / rad
        let ra = atan2(sind(l) * cosd(obliquity) - tand(b) * sind(obliquity), cosd(l)) / rad
        let sunL = sunLongitude(t)
        let sunDec = asin(sind(obliquity) * sind(sunL)) / rad
        let sunRa = atan2(cosd(obliquity) * sind(sunL), cosd(sunL)) / rad
        let days = Double(serial) + (minute - offset) / 1440 + 2440587.5 - 2_451_545
        let sidereal = 280.46061837 + 360.98564736629 * days
        let hourAngle = mod(sidereal + place.longitude - ra + 180, 360) - 180
        let lat = place.latitude
        let altitude = asin(sind(lat) * sind(dec) + cosd(lat) * cosd(dec) * cosd(hourAngle)) / rad
        let elongation = mod(l - sunL, 360)
        let tilt = atan2(sind(hourAngle), tand(lat) * cosd(dec) - sind(dec) * cosd(hourAngle)) / rad
        let limb =
            atan2(
                cosd(sunDec) * sind(sunRa - ra),
                sind(sunDec) * cosd(dec) - cosd(sunDec) * sind(dec) * cosd(sunRa - ra)) / rad
        return MoonPosition(
            // Parallax: the moon looks lower from the surface than from the Earth's centre.
            altitude: altitude - 0.95 * cosd(altitude),
            hourAngle: hourAngle,
            elongation: elongation,
            lit: (1 - cosd(elongation)) / 2,
            tilt: tilt,
            face: tilt - limb - 90)
    }

    public static func moonTimes(_ serial: Int, at place: Place) -> MoonTimes {
        var rise: Double?
        var set: Double?
        func isBelow(_ minute: Double) -> Bool { moon(serial, minute: minute, at: place).altitude + 0.83 < 0 }

        var below = isBelow(0)
        for m in stride(from: 10, through: 1440, by: 10) {
            let nowBelow = isBelow(Double(m))
            if below != nowBelow {
                var low = Double(m - 10)
                var high = Double(m)
                for _ in 0..<8 {
                    let mid = (low + high) / 2
                    if isBelow(mid) == below { low = mid } else { high = mid }
                }
                if below { rise = (low + high) / 2 } else { set = (low + high) / 2 }
            }
            below = nowBelow
        }
        return MoonTimes(rise: rise, set: set)
    }

    /// The best minute of the day to see the moon in a dark sky: evening first, then before dawn.
    /// Nil around the new moon.
    public static func bestMoonMinute(_ serial: Int, at place: Place) -> Double? {
        let sun = sun(serial, at: place)
        guard moon(serial, minute: sun.set, at: place).lit >= 0.015 else { return nil }

        /// The highest moon among some minutes, stopping early once it stands well clear of the hills.
        func highest(_ minutes: some Sequence<Double>, above floor: Double, enough: Double) -> Double? {
            var best: Double?
            var height = floor
            for minute in minutes {
                let altitude = moon(serial, minute: minute, at: place).altitude
                guard altitude > height else { continue }
                height = altitude
                best = minute
                if altitude > enough { break }
            }
            return best
        }
        return highest(stride(from: ceil(sun.set + 45), to: 1440, by: 10), above: 12, enough: 40)
            ?? highest(stride(from: floor(sun.rise - 45), to: 0, by: -10), above: 12, enough: 40)
            ?? highest(stride(from: ceil(sun.set + 25), to: sun.set + 60, by: 5), above: 3, enough: .infinity)
    }
}
