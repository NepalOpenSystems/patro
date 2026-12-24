import PatroCalendar
import SwiftUI
import Testing

@testable import PatroDesktop
@testable import PatroUI

@MainActor
struct DatesPageTests {
    /// The height of the window the page opens in.
    private let window = 720.0

    @Test func pictures() throws {
        let preferences = try preferences()
        let model = SettingsModel(preferences: preferences)
        model.pane = .about
        for (language, dark) in [(Language.nepali, false), (.english, false), (.nepali, true)] {
            preferences.language = language
            let name = "\(language.rawValue)\(dark ? "-dark" : "")"
            try render(
                SettingsView(model: model).frame(width: SettingsPane.width, height: model.height), dark: dark,
                to: "mac-about-\(name)")
            let page = DatesPage(preferences: preferences).frame(height: window)
                .environment(\.typeface, preferences.typeface)
                .environment(\.colorScheme, dark ? .dark : .light)
            try render(page, dark: dark, to: "mac-dates-\(name)")
        }
    }

    @Test(arguments: Typeface.allCases, [Language.nepali, .english])
    func allTheTextFitsTheWindow(face: Typeface, language: Language) throws {
        let preferences = try preferences()
        preferences.typeface = face
        preferences.language = language
        let content = DatesPage(preferences: preferences).content.frame(width: 390)
            .environment(\.typeface, face)
        #expect(NSHostingView(rootView: content).fittingSize.height + PageTitle.height <= window)
    }
}
