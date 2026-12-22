import AppKit
import Observation
import PatroCalendar
import PatroUI

/// Patro in the menu bar. It sleeps until the text or the moon is due to change.
@MainActor
final class StatusItem {
    private let preferences: Preferences
    private let item = NSStatusBar.system.statusItem(withLength: NSStatusItem.variableLength)
    private let click: () -> Void
    private var timer: Timer?

    var button: NSStatusBarButton? { item.button }

    init(preferences: Preferences, click: @escaping () -> Void) {
        self.preferences = preferences
        self.click = click
        item.autosaveName = "Patro"
        button?.target = self
        button?.action = #selector(clicked)
        button?.sendAction(on: [.leftMouseDown, .rightMouseDown])
        button?.imagePosition = .imageLeading
        button?.imageHugsTitle = true
        update()
    }

    @objc private func clicked() { click() }

    /// Draws the item, and again whenever a setting it uses changes.
    func update() {
        let content = withObservationTracking {
            show()
        } onChange: { [weak self] in
            Task { @MainActor in self?.update() }
        }
        timer?.invalidate()
        let timer = Timer(fire: content.next, interval: 0, repeats: false) { [weak self] _ in
            MainActor.assumeIsolated { self?.update() }
        }
        // Lets the system line this up with other work.
        timer.tolerance = preferences.barText == .time ? 0.5 : 20
        RunLoop.main.add(timer, forMode: .common)
        self.timer = timer
    }

    /// Centres the letters on the icon. The font leaves more room above them than below.
    private func title(_ text: String) -> NSAttributedString {
        let font = preferences.typeface.nsFont(14.5, .semibold, condensed: false)
        let middle = (font.ascender + font.descender) / 2
        return NSAttributedString(
            string: text, attributes: [.font: font, .baselineOffset: middle - font.capHeight / 2])
    }

    private func show() -> BarContent {
        let content = BarContent(preferences, at: .now)
        guard let button else { return content }
        preferences.typeface.register()
        button.font = preferences.typeface.nsFont(14.5, .semibold, condensed: false)
        button.attributedTitle = title(content.text)
        button.image =
            switch preferences.shownIcon {
            case .moon: BarImage.moon(elongation: content.elongation)
            case .day: BarImage.day(content.day, typeface: preferences.typeface)
            case .none: nil
            }
        button.setAccessibilityLabel(preferences.language("पात्रो ", "Patro ") + content.text)
        return content
    }
}
