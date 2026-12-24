import AppKit
import PatroCalendar
import PatroUI
import SwiftUI

/// The colours of the pages that open in their own window. Names follow the design.
struct PagePalette {
    let background: Color
    /// Rows, fields and tracks on the background.
    let bar: Color
    let ink: Color
    let mute: Color
    let line: Color
    let selected: Color
    let thumb: Color
    /// A switch that is off.
    let off: Color
    let red: Color
    /// Filled buttons. White text goes on it.
    let accent: Color
    /// The accent as text.
    let link: Color
    let isDark: Bool

    /// Behind a list of cards, and the cards on it.
    var page: Color { isDark ? background : bar }
    var card: Color { isDark ? bar : background }

    private static let light = PagePalette(
        background: .white, bar: Color(hex: 0xEEF3FA), ink: Color(hex: 0x16213E), mute: Color(hex: 0x56617F),
        line: Color(hex: 0xDDE3EE), selected: Color(hex: 0xDFE9F6), thumb: .white, off: Color(hex: 0xA3AEC4),
        red: .simrik, accent: .simrik, link: .simrik, isDark: false)

    private static let dark = PagePalette(
        background: Color(hex: 0x111A35), bar: Color(hex: 0x1E2A4E), ink: Color(hex: 0xEEF2FB),
        mute: Color(hex: 0xA9B4D2), line: Color(hex: 0x2A365C), selected: Color(hex: 0x2A3866),
        thumb: Color(hex: 0x3A4A80), off: Color(hex: 0x56669A), red: Color(hex: 0xFF8A92),
        accent: Color(hex: 0xD8405A), link: Color(hex: 0xEFA9B5), isDark: true)

    static func of(_ scheme: ColorScheme, _ theme: SkyTheme) -> PagePalette {
        let base = scheme == .dark ? dark : light
        guard let tones = theme.colors?.tones(dark: scheme == .dark) else { return base }
        return PagePalette(
            background: Color(tones.background), bar: Color(tones.bar), ink: Color(tones.ink), mute: Color(tones.mute),
            line: Color(tones.line), selected: Color(tones.selected), thumb: Color(tones.thumb), off: Color(tones.off),
            red: base.red, accent: Color(tones.accent),
            link: Color(tones.isDark ? tones.accent.mix(.white, 0.55) : tones.accent), isDark: tones.isDark)
    }
}

/// The title every page has, level with the window's own buttons.
struct PageTitle: View {
    static let height = 52.0
    let title: String

    var body: some View {
        Text(title).type(17, .bold).padding(.top, 4).frame(maxWidth: .infinity).frame(height: Self.height)
            .accessibilityAddTraits(.isHeader)
    }
}

/// Sinks a little under the pointer.
struct PagePressStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .contentShape(.rect)
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.96 : 1)
            .opacity(configuration.isPressed && reduceMotion ? 0.7 : 1)
            .animation(.spring(duration: 0.25, bounce: 0.4), value: configuration.isPressed)
    }
}

/// Opens each page once, and brings it forward after that.
@MainActor
final class Pages {
    private let preferences: Preferences
    private let settings: SettingsModel
    private var windows: [Page: PageWindow] = [:]

    init(settings: SettingsModel) {
        self.settings = settings
        preferences = settings.preferences
    }

    func open(_ page: Page) {
        let window = windows[page] ?? make(page)
        windows[page] = window
        window.title = title(page)
        NSApp.activate()
        window.makeKeyAndOrderFront(nil)
    }

    private func title(_ page: Page) -> String {
        let language = preferences.language
        return switch page {
        case .themes: language("आफ्नै थिम", "Your own themes")
        case .devices: language("अरू उपकरणमा पात्रो", "Patro on your other devices")
        case .account: language("तपाईंको खाता", "Your account")
        case .openSource: language("पात्रो खुला स्रोत हो", "Patro is open source")
        case .share: language("साथीलाई पठाउनुहोस्", "Share with a friend")
        case .dates: language("मिति कत्तिको पक्का छ?", "How sure are the dates?")
        }
    }

    private func make(_ page: Page) -> PageWindow {
        // Closed pages are let go, with their pictures and animations.
        PageWindow(
            content: PageContent(page: page, settings: settings, close: { [weak self] in self?.windows[page]?.close() })
        ) { [weak self] in
            self?.windows[page] = nil
            if page == .themes { self?.preferences.themes.tidy() }
        }
    }
}

struct PageContent: View {
    let page: Page
    let settings: SettingsModel
    var close: () -> Void = {}

    var body: some View {
        Group {
            switch page {
            case .themes: ThemesPage(preferences: settings.preferences)
            case .devices: DevicesPage(settings: settings)
            case .openSource:
                OpenSourcePage(preferences: settings.preferences) { settings.openPage(.share) }
            case .share: SharePage(preferences: settings.preferences)
            case .dates: DatesPage(preferences: settings.preferences)
            case .account:
                if let account = settings.account {
                    AccountPage(account: account, preferences: settings.preferences, close: close)
                }
            }
        }
        .environment(\.typeface, settings.preferences.typeface)
    }
}

final class PageWindow: NSWindow, NSWindowDelegate {
    private let closed: () -> Void

    init(content: PageContent, closed: @escaping () -> Void) {
        self.closed = closed
        // Small screens get a shorter window. The pages scroll.
        let room = (NSScreen.main?.visibleFrame.height ?? 800) - 16
        super.init(
            contentRect: CGRect(
                origin: .zero, size: CGSize(width: 390, height: min(Self.height(content.page), room))),
            styleMask: [.titled, .closable, .miniaturizable, .fullSizeContentView], backing: .buffered, defer: true)
        titlebarAppearsTransparent = true
        titleVisibility = .hidden
        isMovableByWindowBackground = false
        isReleasedWhenClosed = false
        collectionBehavior = [.moveToActiveSpace, .fullScreenNone]
        delegate = self
        toolbar = NSToolbar()
        toolbarStyle = .unifiedCompact
        titlebarSeparatorStyle = .none
        let host = NSHostingView(rootView: content)
        host.sizingOptions = []
        host.safeAreaRegions = []
        contentView = host
        center()
    }

    private static func height(_ page: Page) -> Double {
        switch page {
        case .themes: 780
        case .devices, .openSource, .share: 844
        case .dates: 720
        case .account: 660
        }
    }

    func windowWillClose(_ notification: Notification) {
        contentView = nil
        closed()
    }
}
