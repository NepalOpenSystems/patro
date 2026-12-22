import Foundation

/// An opaque colour, 0xRRGGBB.
public struct RGB: Hashable, Sendable {
    public let value: UInt32

    public init(_ value: UInt32) { self.value = value }

    /// Blends channel by channel; `t` is 0 for this colour and 1 for the other.
    public func mix(_ other: RGB, _ t: Double) -> RGB {
        func channel(_ shift: UInt32) -> UInt32 {
            let x = Double((value >> shift) & 0xFF)
            let y = Double((other.value >> shift) & 0xFF)
            return UInt32(min(max(floor(x + (y - x) * t + 0.5), 0), 255)) << shift
        }
        return RGB(channel(16) | channel(8) | channel(0))
    }
}

/// `stars` is how visible the stars are, 0 to 1.
public struct SkyColors: Hashable, Sendable {
    public let top: RGB
    public let low: RGB
    public let land: RGB
    public let stars: Double
}

// Minutes from sunrise (first half of the day) or to sunset (second half): night, first light, sunrise, morning, day.
private let minutes = [-95.0, -35, 4, 70, 200]

/// The colours of the sky and the land at the five moments that the rest of the day blends between.
public struct SkyTones: Hashable, Sendable {
    struct Moment: Hashable {
        let top: RGB
        let low: RGB
        let land: RGB
    }

    let moments: [Moment]

    /// The sky in the middle of the day.
    public var day: (top: RGB, low: RGB) { (moments[4].top, moments[4].low) }

    init(_ moments: [(RGB, RGB, RGB)]) {
        self.moments = moments.map { Moment(top: $0.0, low: $0.1, land: $0.2) }
    }

    init(_ moments: [(UInt32, UInt32, UInt32)]) {
        self.init(moments.map { (RGB($0.0), RGB($0.1), RGB($0.2)) })
    }
}

private let dawn = SkyTones([
    (0x0A1436, 0x1C2C5E, 0x101B40), (0x1B2C66, 0x8E6A8C, 0x1A2450), (0x22559A, 0xFFC08A, 0x1F3562),
    (0x1A65AE, 0xBFE0F0, 0x1F4A72), (0x1762B0, 0xA9D8F2, 0x1D4F78),
])
private let dusk = SkyTones([
    (0x0A1436, 0x1C2C5E, 0x101B40), (0x1D2558, 0xA05C7C, 0x191F48), (0x2A4488, 0xFF9C66, 0x22305E),
    (0x1D5CA4, 0xFFDDA6, 0x24476C), (0x1762B0, 0xA9D8F2, 0x1D4F78),
])

extension SkyColors {
    /// Without `tones` the sky has its natural colours, which differ between dawn and dusk.
    public init(_ sun: SunDay, minute: Double, tones: SkyTones? = nil) {
        let morning = minute < sun.noon
        let moments = (tones ?? (morning ? dawn : dusk)).moments
        let x = min(max(morning ? minute - sun.rise : sun.set - minute, -95), 200)
        var i = 0
        while i < 3, x > minutes[i + 1] { i += 1 }
        let (from, to) = (moments[i], moments[i + 1])
        let t = (x - minutes[i]) / (minutes[i + 1] - minutes[i])
        self.init(
            top: from.top.mix(to.top, t),
            low: from.low.mix(to.low, t),
            land: from.land.mix(to.land, t),
            stars: min(max((-20 - x) / 60, 0), 1))
    }

    /// Blends towards another sky, for a change of theme.
    public func mix(_ other: SkyColors, _ t: Double) -> SkyColors {
        SkyColors(
            top: top.mix(other.top, t), low: low.mix(other.low, t), land: land.mix(other.land, t),
            stars: stars + (other.stars - stars) * t)
    }
}

extension RGB {
    public static let white = RGB(0xFFFFFF)

    /// Hue in degrees, the others 0 to 1.
    public init(hue: Double, saturation: Double, lightness: Double) {
        let turn = (hue.truncatingRemainder(dividingBy: 360) + 360).truncatingRemainder(dividingBy: 360) / 30
        let a = saturation * min(lightness, 1 - lightness)
        func channel(_ n: Double) -> UInt32 {
            let k = (n + turn).truncatingRemainder(dividingBy: 12)
            return UInt32((255 * (lightness - a * max(-1, min(k - 3, 9 - k, 1)))).rounded())
        }
        self.init(channel(0) << 16 | channel(8) << 8 | channel(4))
    }

    /// The WCAG contrast ratio between white and this colour.
    public var contrastWithWhite: Double {
        func linear(_ shift: UInt32) -> Double {
            let x = Double((value >> shift) & 0xFF) / 255
            return x <= 0.04045 ? x / 12.92 : pow((x + 0.055) / 1.055, 2.4)
        }
        return 1.05 / (0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0) + 0.05)
    }
}
