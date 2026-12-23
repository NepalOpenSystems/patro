import PatroCalendar
import SwiftUI
import Testing

@testable import PatroDesktop
@testable import PatroUI

@MainActor
struct OpenSourcePageTests {
    /// Tall enough to show the whole page.
    private let tall = 1340.0

    private func draw(
        _ preferences: Preferences, threads: [OpenSourcePage.Way] = [], note: String? = nil, height: Double,
        dark: Bool = false, to name: String
    ) throws {
        let page = OpenSourcePage(preferences: preferences, threads: threads, isWoven: true, note: note)
            .frame(height: height)
            .environment(\.typeface, preferences.typeface)
            .environment(\.colorScheme, dark ? .dark : .light)
        try render(page, dark: dark, to: name)
    }

    @Test func pictures() throws {
        let preferences = try preferences()
        preferences.language = .nepali
        try draw(preferences, height: 844, to: "open-ne")
        try draw(preferences, height: tall, to: "open-ne-tall")
        try draw(preferences, threads: [.fix, .translate], note: "तपाईंको धागो बुनिँदैछ", height: 844, to: "open-ne-some")
        preferences.language = .english
        try draw(preferences, height: tall, dark: true, to: "open-en-dark")
        try draw(preferences, threads: OpenSourcePage.Way.allCases, height: 844, dark: true, to: "open-en-dark-all")
        preferences.themes.use(.drawn(.phewa))
        try draw(
            preferences, threads: [.theme, .code, .tell], note: "Weaving your thread", height: 844, to: "open-en-phewa")
        try draw(preferences, threads: [.tell], height: tall, dark: true, to: "open-en-phewa-dark")
    }

    @Test(arguments: Typeface.allCases, [Language.nepali, .english])
    func picturesInEveryFont(face: Typeface, language: Language) throws {
        let preferences = try preferences()
        preferences.typeface = face
        preferences.language = language
        try draw(preferences, height: tall, to: "open-font-\(face.rawValue)-\(language.rawValue)")
    }
}
