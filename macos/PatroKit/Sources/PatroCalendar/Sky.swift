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

private struct Key {
    let minute: Double
    let top: RGB
    let low: RGB
    let land: RGB

    init(_ minute: Double, _ top: UInt32, _ low: UInt32, _ land: UInt32) {
        self.minute = minute
        self.top = RGB(top)
        self.low = RGB(low)
        self.land = RGB(land)
    }
}

// Minutes from sunrise (first half of the day) or to sunset (second half).
private let dawn = [
    Key(-95, 0x0A1436, 0x1C2C5E, 0x101B40),
    Key(-35, 0x1B2C66, 0x8E6A8C, 0x1A2450),
    Key(4, 0x22559A, 0xFFC08A, 0x1F3562),
    Key(70, 0x1A65AE, 0xBFE0F0, 0x1F4A72),
    Key(200, 0x1762B0, 0xA9D8F2, 0x1D4F78),
]
private let dusk = [
    Key(-95, 0x0A1436, 0x1C2C5E, 0x101B40),
    Key(-35, 0x1D2558, 0xA05C7C, 0x191F48),
    Key(4, 0x2A4488, 0xFF9C66, 0x22305E),
    Key(70, 0x1D5CA4, 0xFFDDA6, 0x24476C),
    Key(200, 0x1762B0, 0xA9D8F2, 0x1D4F78),
]

extension SkyColors {
    public init(_ sun: SunDay, minute: Double) {
        let morning = minute < sun.noon
        let keys = morning ? dawn : dusk
        let x = min(max(morning ? minute - sun.rise : sun.set - minute, -95), 200)
        var i = 0
        while i < keys.count - 2, x > keys[i + 1].minute { i += 1 }
        let from = keys[i]
        let to = keys[i + 1]
        let t = (x - from.minute) / (to.minute - from.minute)
        self.init(
            top: from.top.mix(to.top, t),
            low: from.low.mix(to.low, t),
            land: from.land.mix(to.land, t),
            stars: min(max((-20 - x) / 60, 0), 1))
    }
}
