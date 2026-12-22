import AppKit
import PatroCalendar
import PatroUI
import SwiftUI
import Testing

@testable import PatroDesktop

@MainActor
struct SettingsTests {
    /// 22 December 2026, 9:41:15 in the morning in Kathmandu.
    private let morning = Date(timeIntervalSince1970: (20809 * 1440 + 581 - 345) * 60 + 15)

    @Test func choicesAreKept() throws {
        let store = try #require(UserDefaults(suiteName: "patro-tests-\(UUID().uuidString)"))
        let first = Preferences(store: store, home: .sydney)
        #expect(first.language == .nepali && first.barText == .date && first.showsTithi && first.other == .kathmandu)
        first.language = .english
        first.look = .dark
        first.barText = .time
        first.showsTithi = false
        first.shortcut = Shortcut(keyCode: 8, modifiers: [.control, .shift], key: "C")
        first.other = try #require(Place.byID("doh"))
        let second = Preferences(store: store, home: .sydney)
        #expect(second.language == .english && second.look == .dark && second.barText == .time && !second.showsTithi)
        #expect(second.shortcut.label == "⌃ ⇧ C" && second.other.id == "doh")
    }

    @Test func theOtherPlaceIsNeverHome() throws {
        let preferences = try preferences(home: .sydney)
        preferences.other = .kathmandu
        preferences.home = .kathmandu
        #expect(preferences.other == .sydney)
    }

    @Test func shortcutsNeedAModifierAndOneKey() {
        #expect(Shortcut.standard.label == "⌥ ⌘ P")
        #expect(Shortcut(keyCode: 35, modifiers: [.shift], characters: "P") == nil)
        #expect(Shortcut(keyCode: 122, modifiers: [.command], characters: "\u{F704}") == nil)
        #expect(Shortcut(keyCode: 35, modifiers: [.command, .capsLock], characters: "p")?.label == "⌘ P")
        #expect(Shortcut(stored: Shortcut.standard.stored) == .standard)
        #expect(Shortcut(stored: "nonsense") == nil)
    }

    @Test func aRefusedShortcutLeavesTheOldOne() throws {
        let model = SettingsModel(preferences: try preferences())
        var active: Shortcut?
        let taken = Shortcut(keyCode: 8, modifiers: [.command], key: "C")
        model.setShortcut = { shortcut in
            guard shortcut != taken else { return false }
            active = shortcut
            return true
        }
        model.startRecording()
        #expect(model.isRecording && active == nil)
        model.finishRecording(taken)
        #expect(!model.isRecording && model.isShortcutTaken)
        #expect(active == .standard && model.preferences.shortcut == .standard)
    }

    @Test func barTextAndItsNextChange() throws {
        let preferences = try preferences()
        func content() -> BarContent { BarContent(preferences, at: morning) }
        #expect(content().text == "७ पुस")
        // The moon's shape comes first.
        #expect(content().next.timeIntervalSince(morning) == 180 * 60)
        preferences.barIcon = .day
        #expect(abs(content().next.timeIntervalSince(morning) - ((1440 - 581) * 60 - 15)) < 0.01)
        preferences.barText = .tithi
        #expect(content().text == "७ पुस, त्रयोदशी")
        #expect(content().next < morning.addingTimeInterval(5.1 * 3600))
        preferences.language = .english
        preferences.barText = .time
        #expect(content().text == "Sydney 2:56 PM")
        #expect(abs(content().next.timeIntervalSince(morning) - 45) < 0.01)
        preferences.barText = .none
        preferences.barIcon = .none
        #expect(content().text.isEmpty && preferences.shownIcon == .day)
    }

    @Test func icons() throws {
        let face = try preferences().typeface
        let icons = ["७", "२८", "22"].map { BarImage.day($0, typeface: face) } + [BarImage.moon(elongation: 60)]
        #expect(icons.allSatisfy { $0.isTemplate && $0.size.height == 16 })
        let row = HStack {
            ForEach(0..<icons.count, id: \.self) { Image(nsImage: icons[$0]) }
        }
        try render(row.scaleEffect(4).frame(width: 440, height: 80).background(.white), to: "icons")
    }

    @Test func pictures() throws {
        let preferences = try preferences()
        for face in Typeface.allCases { _ = face.font(14) }
        let model = SettingsModel(preferences: preferences, now: morning)
        for pane in SettingsPane.allCases {
            model.pane = pane
            for language in Language.allCases {
                preferences.language = language
                preferences.barText = language == .nepali ? .tithi : .none
                let view = SettingsView(model: model).frame(width: SettingsPane.width, height: pane.height)
                try render(view, dark: language == .english, to: "settings-\(pane)-\(language.rawValue)")
            }
        }
        for face in Typeface.allCases {
            preferences.typeface = face
            for pane in SettingsPane.allCases {
                model.pane = pane
                let view = SettingsView(model: model).frame(width: SettingsPane.width, height: pane.height)
                try render(view, to: "face-\(face)-\(pane)")
            }
        }
    }
}
