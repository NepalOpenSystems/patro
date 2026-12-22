import Foundation

/// A theme's colours for buttons and backgrounds, in light or dark.
public struct ThemeTones: Hashable, Sendable {
    /// White text reads well on it.
    public let accent: RGB
    public let background: RGB
    /// Rows and cards on the background.
    public let bar: RGB
    public let selected: RGB
    public let ink: RGB
    public let isDark: Bool

    public var mute: RGB { ink.mix(background, isDark ? 0.32 : 0.3) }
    public var line: RGB { bar.mix(ink, 0.09) }
    public var grab: RGB { selected.mix(ink, isDark ? 0.18 : 0.14) }
    public var thumb: RGB { isDark ? selected.mix(.white, 0.08) : .white }
    public var off: RGB { selected.mix(ink, isDark ? 0.2 : 0.32) }

    fileprivate init(_ accent: RGB, _ background: RGB, _ bar: RGB, _ selected: RGB, _ ink: RGB, isDark: Bool) {
        self.accent = accent
        self.background = background
        self.bar = bar
        self.selected = selected
        self.ink = ink
        self.isDark = isDark
    }

    fileprivate init(
        _ accent: UInt32, _ background: UInt32, _ bar: UInt32, _ selected: UInt32, _ ink: UInt32, isDark: Bool
    ) {
        self.init(RGB(accent), RGB(background), RGB(bar), RGB(selected), RGB(ink), isDark: isDark)
    }
}

/// Every colour of a theme.
public struct ThemeColors: Hashable, Sendable {
    public let sky: SkyTones
    public let light: ThemeTones
    public let dark: ThemeTones

    /// A whole theme from one hue, 0 to 360. The tones that carry white text are as light as they can be and still
    /// read well.
    public init(hue: Double) {
        let (h, s) = (hue.rounded(), 0.6)
        func tone(_ saturation: Double, _ lightness: Double, turn: Double = 0) -> RGB {
            RGB(hue: h + turn, saturation: saturation, lightness: lightness)
        }
        func deep(_ saturation: Double, _ lightness: Double, contrast: Double) -> RGB {
            var lightness = lightness
            var color = tone(saturation, lightness)
            while lightness > 0.05, color.contrastWithWhite < contrast {
                lightness -= 0.01
                color = tone(saturation, lightness)
            }
            return color
        }
        sky = SkyTones([
            (tone(s * 0.8, 0.11), tone(s * 0.7, 0.27), tone(s * 0.75, 0.12)),
            (tone(s * 0.75, 0.22), tone(s * 0.5, 0.52, turn: 18), tone(s * 0.7, 0.16)),
            (
                deep(s * 0.85, 0.36, contrast: 6.5), RGB(hue: 28, saturation: 0.95, lightness: 0.8),
                tone(s * 0.7, 0.21)
            ),
            (deep(s, 0.4, contrast: 6), tone(s * 0.9, 0.85), tone(s * 0.75, 0.24)),
            (deep(s, 0.4, contrast: 6.4), tone(s * 0.9, 0.78), tone(s * 0.75, 0.21)),
        ])
        light = ThemeTones(
            deep(0.72, 0.45, contrast: 5.4), .white, tone(s * 0.8, 0.96), tone(s * 0.8, 0.9), tone(s * 0.75, 0.13),
            isDark: false)
        dark = ThemeTones(
            deep(s, 0.52, contrast: 4.6), tone(s * 0.65, 0.12), tone(s * 0.6, 0.18), tone(s * 0.6, 0.27),
            tone(s * 0.6, 0.96), isDark: true)
    }

    fileprivate init(sky: SkyTones, light: ThemeTones, dark: ThemeTones) {
        self.sky = sky
        self.light = light
        self.dark = dark
    }

    public func tones(dark isDark: Bool) -> ThemeTones { isDark ? dark : light }
}

/// The themes that come with the app.
public enum DrawnTheme: String, CaseIterable, Codable, Sendable {
    case himal, lali, phewa, saya, dhaka

    public func name(_ language: Language) -> String {
        let nepali = language == .nepali
        return switch self {
        case .himal: nepali ? "हिमाल" : "Himal"
        case .lali: nepali ? "लालीगुराँस" : "Laliguras"
        case .phewa: nepali ? "फेवा" : "Phewa"
        case .saya: nepali ? "सयपत्री" : "Sayapatri"
        case .dhaka: nepali ? "ढाका" : "Dhaka"
        }
    }

    public func note(_ language: Language) -> String {
        let nepali = language == .nepali
        return switch self {
        case .himal: nepali ? "तपाईंको ठाउँको आकाश" : "The sky where you are"
        case .lali: nepali ? "फुलेको गुराँसको वन" : "Rhododendrons in bloom"
        case .phewa: nepali ? "ताल र माछापुच्छ्रे" : "The lake and Machhapuchhre"
        case .saya: nepali ? "तिहारको फूल र दियो" : "Tihar marigolds and lamps"
        case .dhaka: nepali ? "ढाका कपडाको बुट्टा" : "The woven Dhaka pattern"
        }
    }

    /// Nil for Himal, which keeps the natural sky and the app's own colours.
    public var colors: ThemeColors? {
        switch self {
        case .himal: nil
        case .lali: Self.laliColors
        case .phewa: Self.phewaColors
        case .saya: Self.sayaColors
        case .dhaka: Self.dhakaColors
        }
    }

    private static let laliColors = ThemeColors(
        sky: SkyTones([
            (0x1E0E2C, 0x4A2347, 0x16242E), (0x3B1C4A, 0xA3557A, 0x1F2C38), (0x7A2A5C, 0xFFB79A, 0x2A3C3C),
            (0x96305F, 0xFBCBC2, 0x255243), (0x9C2F5B, 0xF4B9C4, 0x1F5B46),
        ]),
        light: ThemeTones(0xB5245F, 0xFFFFFF, 0xFBEFF3, 0xF7DBE5, 0x331426, isDark: false),
        dark: ThemeTones(0xCC3D74, 0x2A1226, 0x3B1C36, 0x55294A, 0xFBEEF4, isDark: true))
    private static let phewaColors = ThemeColors(
        sky: SkyTones([
            (0x05202C, 0x164A5C, 0x06303E), (0x0E3B50, 0x6E8F9E, 0x0C3F50), (0x176075, 0xFFCF9E, 0x14505E),
            (0x0E6675, 0xB4E6D9, 0x10606C), (0x0B6472, 0x95D9CD, 0x0E5C68),
        ]),
        light: ThemeTones(0x0B6E75, 0xFFFFFF, 0xE9F5F3, 0xCFEAE6, 0x0F2E36, isDark: false),
        dark: ThemeTones(0x11797F, 0x0A2630, 0x12363F, 0x1D4E5A, 0xEAF7F6, isDark: true))
    private static let sayaColors = ThemeColors(
        sky: SkyTones([
            (0x23101F, 0x5E2A2C, 0x2E1218), (0x47192E, 0xB4583C, 0x3C161C), (0x8A3218, 0xFFBE6E, 0x5A2217),
            (0x98400F, 0xFFCF85, 0x6E2C14), (0xA64A0C, 0xFFC868, 0x722F12),
        ]),
        light: ThemeTones(0xB4470A, 0xFFFFFF, 0xFDF2E3, 0xFBE1BE, 0x3A1B0D, isDark: false),
        dark: ThemeTones(0xBE5009, 0x2B1612, 0x3E231B, 0x5A3426, 0xFDF1E4, isDark: true))
    private static let dhakaColors = ThemeColors(
        sky: SkyTones([
            (0x120D33, 0x3A2F78, 0x1A1140), (0x2A1C5C, 0x8A5AA0, 0x251550), (0x4A3090, 0xF7B2A8, 0x321C60),
            (0x4E3CA0, 0xD3C2F5, 0x38206A), (0x4B3A9C, 0xBDA9EE, 0x351F66),
        ]),
        light: ThemeTones(0x5B3CA8, 0xFFFFFF, 0xF2EFFB, 0xE1D9F7, 0x211645, isDark: false),
        dark: ThemeTones(0x7A5BD0, 0x1A133D, 0x292056, 0x3C3076, 0xF1EDFD, isDark: true))
}

/// A picture placed on the 390 by 430 sky. `x` and `y` are its middle.
public struct ThemeArt: Hashable, Codable, Sendable {
    /// Names the picture's file. A new picture gets a new name.
    public var picture: String
    /// Width over height.
    public var aspect: Double
    public var x: Double
    public var y: Double
    public var width: Double
    /// In front of the hills, or behind them.
    public var isInFront = true
    /// The edges melt into the sky, for photos.
    public var isSoft: Bool

    public var height: Double { width / aspect }

    public init(
        picture: String, aspect: Double, x: Double, y: Double, width: Double, isInFront: Bool = true, isSoft: Bool
    ) {
        self.picture = picture
        self.aspect = aspect
        self.x = x
        self.y = y
        self.width = width
        self.isInFront = isInFront
        self.isSoft = isSoft
    }

    /// A photo fills the width; a cut-out stands on the ground.
    public init(picture: String, aspect: Double, isCutOut: Bool) {
        let width = isCutOut ? min(220, 200 * aspect) : max(390, 230 * aspect)
        let half = width / aspect / 2
        self.init(
            picture: picture, aspect: aspect, x: 195, y: isCutOut ? 336 - half : max(408 - half, 200), width: width,
            isSoft: !isCutOut)
    }

    /// Keeps some of the picture in sight, whatever a drag or a pinch asked for.
    public mutating func settle() {
        width = min(max(width, 40), 620)
        x = min(max(x, 30 - width / 2), 360 + width / 2)
        y = min(max(y, 40 - height / 2), 380 + height / 2)
    }
}

/// A theme someone made: a picture, a colour and a name. The rest is worked out from the colour.
public struct OwnTheme: Identifiable, Hashable, Codable, Sendable {
    public var id: String
    public var name: String
    public var hue: Double
    public var showsSkyline: Bool
    public var art: ThemeArt?
    /// The account it belongs to. It is never sent to another.
    public var owner: String?

    public init(id: String, name: String = "", hue: Double = 212, showsSkyline: Bool = true, art: ThemeArt? = nil) {
        self.id = id
        self.name = name
        self.hue = hue
        self.showsSkyline = showsSkyline
        self.art = art
    }
}

public enum Theme: Hashable, Sendable {
    case drawn(DrawnTheme)
    case own(OwnTheme)

    public var id: String {
        switch self {
        case .drawn(let theme): theme.rawValue
        case .own(let theme): theme.id
        }
    }
}
