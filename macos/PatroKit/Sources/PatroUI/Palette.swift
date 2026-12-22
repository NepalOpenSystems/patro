import PatroCalendar
import SwiftUI

extension Color {
    public init(_ rgb: RGB, opacity: Double = 1) {
        self.init(
            .sRGB, red: Double(rgb.value >> 16 & 0xFF) / 255, green: Double(rgb.value >> 8 & 0xFF) / 255,
            blue: Double(rgb.value & 0xFF) / 255, opacity: opacity)
    }

    public init(hex: UInt32, opacity: Double = 1) { self.init(RGB(hex), opacity: opacity) }

    /// Today, days off and main buttons, in both themes.
    public static let simrik = Color(hex: 0xC4203A)
}

/// The popover's colours. Names follow the design.
public struct Palette: Equatable, Sendable {
    public let background: Color
    public let ink: Color
    public let mute: Color
    public let line: Color
    public let red: Color
    public let selected: Color
    public let moonDark: Color
    public let moonLit: Color
    public let gold: Color
    public let menu: Color
    /// Today and main buttons. White text goes on it.
    public let accent: Color

    public static let light = Palette(
        background: .white, ink: Color(hex: 0x16213E), mute: Color(hex: 0x56617F), line: Color(hex: 0xDDE3EE),
        red: .simrik, selected: Color(hex: 0xDFE9F6), moonDark: Color(hex: 0x24305A), moonLit: Color(hex: 0xFFE9A8),
        gold: Color(hex: 0x8A5A00), menu: .white, accent: .simrik)

    public static let dark = Palette(
        background: Color(hex: 0x16203F), ink: Color(hex: 0xEEF2FB), mute: Color(hex: 0xA9B4D2),
        line: Color(hex: 0x2F3C66), red: Color(hex: 0xFF8A92), selected: Color(hex: 0x2F3D6E),
        moonDark: Color(hex: 0x0A1024), moonLit: Color(hex: 0xFFF1C9), gold: Color(hex: 0xFFD25E),
        menu: Color(hex: 0x22305C), accent: .simrik)

    /// Days off stay red in every theme.
    public static func of(_ scheme: ColorScheme, _ theme: SkyTheme = .himal) -> Palette {
        let base = scheme == .dark ? dark : light
        guard let tones = theme.colors?.tones(dark: scheme == .dark) else { return base }
        return Palette(
            background: Color(tones.background), ink: Color(tones.ink), mute: Color(tones.mute),
            line: Color(tones.line), red: base.red, selected: Color(tones.selected), moonDark: base.moonDark,
            moonLit: base.moonLit, gold: base.gold, menu: tones.isDark ? Color(tones.bar) : base.menu,
            accent: Color(tones.accent))
    }
}
