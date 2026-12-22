import PatroCalendar
import SwiftUI

/// A theme ready to be drawn, with its picture loaded.
public struct SkyTheme: Equatable, Sendable {
    public let theme: Theme
    public let colors: ThemeColors?
    let picture: Image?

    public static let himal = SkyTheme(.drawn(.himal))

    public init(_ theme: Theme, picture: CGImage? = nil) {
        self.theme = theme
        colors =
            switch theme {
            case .drawn(let drawn): drawn.colors
            case .own(let own): ThemeColors(hue: own.hue)
            }
        self.picture = picture.map { Image(decorative: $0, scale: 1) }
    }

    /// Pictures never change under the same name, so the theme tells them apart.
    public static func == (a: SkyTheme, b: SkyTheme) -> Bool {
        a.theme == b.theme && (a.picture == nil) == (b.picture == nil)
    }

    var art: ThemeArt? {
        guard case .own(let own) = theme else { return nil }
        return own.art
    }
}

/// What stands on the ground.
enum Landscape: Hashable {
    case town(Skyline)
    case plain
    case drawn(DrawnTheme)

    /// The mountains reach higher than any hills, so the moon comes down behind them.
    var hasMountains: Bool { self == .town(.kathmandu) }

    /// Drawn themes bring their own hills.
    var hasHill: Bool {
        if case .drawn = self { false } else { true }
    }

    /// How low the moon can go over this scene's highest hill.
    var clearSky: Double {
        switch self {
        case .drawn(.phewa): 226
        case .drawn(.dhaka): 240
        default: 276
        }
    }
}

/// A theme over a place.
struct SkyLook: Equatable {
    let theme: SkyTheme
    let skyline: Skyline

    var scene: Landscape {
        switch theme.theme {
        case .drawn(.himal): .town(skyline)
        case .drawn(let drawn): .drawn(drawn)
        case .own(let own): own.showsSkyline ? .town(skyline) : .plain
        }
    }
}
