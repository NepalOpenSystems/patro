import PatroCalendar
import PatroUI
import SwiftUI

/// A still picture of a theme.
struct ThemeSample: View {
    let theme: SkyTheme
    let crop: CGRect
    var minute = 545.0

    /// Any day will do: neither the sun nor the moon shows.
    private static let day = 20809

    var body: some View {
        SkyView(
            serial: Self.day, minute: minute, place: .kathmandu, theme: theme, language: .english,
            style: .plain(crop: crop)
        )
        .accessibilityHidden(true)
    }
}

/// The theme choices in General: the five that come with Patro, then a way to the page for one's own.
struct ThemePicker: View {
    let preferences: Preferences
    let makeOwn: () -> Void
    @Environment(\.settingsPalette) private var palette

    var body: some View {
        let language = preferences.language
        let themes = preferences.themes
        VStack(spacing: 0) {
            HStack(alignment: .firstTextBaseline, spacing: 8) {
                Text(language("थिम", "Theme")).type(16, .medium, line: 24)
                Text(note(language)).type(14, line: 24).foregroundStyle(palette.mute)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 4)
            HStack(spacing: 4) {
                ForEach(DrawnTheme.allCases, id: \.self) { tile($0, language) }
            }
            .padding(.top, 4)
            ownRow(language, themes.current).padding(.top, 8)
        }
        .padding(EdgeInsets(top: 9, leading: 10, bottom: 10, trailing: 10))
        .animation(.easeInOut(duration: 0.2), value: themes.current)
    }

    private func note(_ language: Language) -> String {
        switch preferences.themes.current.theme {
        case .drawn(let theme): theme.note(language)
        case .own(let theme): theme.name
        }
    }

    private func tile(_ theme: DrawnTheme, _ language: Language) -> some View {
        let isOn = preferences.themes.current.theme == .drawn(theme)
        return Button {
            preferences.themes.use(.drawn(theme))
        } label: {
            VStack(spacing: 0) {
                ThemeSample(theme: SkyTheme(.drawn(theme)), crop: Self.crop(theme)).frame(height: 58)
                    .clipShape(.rect(cornerRadius: 9))
                Text(theme.name(language)).type(14, isOn ? .bold : .regular, line: 18).minimumScaleFactor(0.8)
                    .padding(.top, 4).padding(.bottom, 1)
            }
            .padding(EdgeInsets(top: 3, leading: 3, bottom: 0, trailing: 3))
            .frame(maxWidth: .infinity)
            .overlay { RoundedRectangle(cornerRadius: 12).strokeBorder(isOn ? palette.hot : .clear, lineWidth: 2) }
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(theme.name(language) + ", " + theme.note(language))
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }

    private static func crop(_ theme: DrawnTheme) -> CGRect {
        switch theme {
        case .himal: CGRect(x: 215, y: 206, width: 175, height: 118)
        case .lali: CGRect(x: 225, y: 222, width: 165, height: 112)
        case .phewa: CGRect(x: 190, y: 214, width: 190, height: 118)
        case .saya, .dhaka: CGRect(x: 222, y: 220, width: 165, height: 112)
        }
    }

    private func ownRow(_ language: Language, _ current: SkyTheme) -> some View {
        let shown = preferences.themes.own.first { $0.id == current.theme.id }
        let sample = shown == nil ? preferences.themes.own.first.map { preferences.themes.sky(.own($0)) } : current
        return Button(action: makeOwn) {
            HStack(spacing: 11) {
                Group {
                    if let sample {
                        ThemeSample(theme: sample, crop: CGRect(x: 84, y: 170, width: 150, height: 96))
                    } else {
                        LinearGradient(
                            colors: [Color(hex: 0x7A5BD0), Color(hex: 0xE4405A), Color(hex: 0xFFC542)],
                            startPoint: .topLeading, endPoint: .bottomTrailing
                        )
                        .overlay {
                            LineIcon("M8 3v10M3 8h10", box: 16, width: 2.2).frame(width: 16, height: 16)
                                .foregroundStyle(.white)
                        }
                    }
                }
                .frame(width: 50, height: 32)
                .clipShape(.rect(cornerRadius: 8))
                Text(
                    preferences.themes.own.isEmpty
                        ? language("आफ्नै थिम बनाउनुहोस्", "Make your own theme")
                        : language("आफ्नै थिम", "Your own themes")
                )
                .type(15.5, .medium).padding(.top, 3)
                Spacer(minLength: 0)
                LineIcon("M6 3l5 5-5 5", box: 16, width: 1.9).foregroundStyle(palette.mute)
            }
            .padding(.leading, 6)
            .padding(.trailing, 10)
            .frame(height: 44)
            .background(palette.pick, in: .rect(cornerRadius: 11))
            .overlay {
                RoundedRectangle(cornerRadius: 11).strokeBorder(shown == nil ? .clear : palette.hot, lineWidth: 2)
            }
        }
        .buttonStyle(PressStyle())
    }
}
