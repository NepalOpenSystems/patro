import AppKit
import CoreImage
import PatroCalendar
import SwiftUI
import Testing

@testable import PatroDesktop
@testable import PatroUI

@MainActor struct SharePageTests {
    /// 23 December 2026, 9:41 in the morning in Kathmandu.
    private let morning = Date(timeIntervalSince1970: (20810 * 1440 + 581 - 345) * 60)

    /// The app's own icon. A test runner has only a blank one.
    private func icon() throws -> NSImage {
        let file = URL(filePath: #filePath)
            .appending(path: "../../../../Patro/Assets.xcassets/AppIcon.appiconset/icon_128x128@2x.png").standardized
        return try #require(NSImage(contentsOf: file))
    }

    private func leaf(_ preferences: Preferences, _ language: Language) throws -> Leaf {
        Leaf(
            theme: preferences.themes.current, place: .kathmandu, minute: 581,
            day: try #require(PatroCalendar.day(20810)), language: language, icon: try icon())
    }

    private func draw(
        _ preferences: Preferences, tear: Double = 0, note: String? = nil, dark: Bool = false, to name: String
    ) throws {
        let page = SharePage(preferences: preferences, now: morning, tear: tear, note: note, icon: try icon())
            .frame(height: 870)
            .environment(\.typeface, preferences.typeface)
            .environment(\.colorScheme, dark ? .dark : .light)
        try render(page, dark: dark, to: "share-" + name)
    }

    @Test func pictures() throws {
        let preferences = try preferences()
        preferences.language = .english
        try draw(preferences, to: "en")
        try draw(preferences, tear: 0.62, note: "Link copied", to: "en-tear")
        preferences.themes.use(.drawn(.saya))
        preferences.language = .nepali
        try draw(preferences, to: "ne-saya")
        preferences.themes.use(.drawn(.lali))
        preferences.language = .english
        try draw(preferences, dark: true, to: "en-dark")
        preferences.themes.use(.drawn(.himal))
        preferences.typeface = .baloo
        try draw(preferences, to: "en-baloo")
        preferences.language = .nepali
        try draw(preferences, to: "ne-baloo")
    }

    @Test func theLeafSaysTheDayInBothLanguages() throws {
        let day = try #require(PatroCalendar.day(20810))
        let english = LeafWords(day, .english)
        #expect(
            [english.weekday, english.day, english.month, english.other, english.tithi, english.name]
                == ["Wednesday", "23", "December 2026", "8 Poush 2083", "Chaturdashi", "Patro"])
        let nepali = LeafWords(day, .nepali)
        #expect(
            [nepali.weekday, nepali.day, nepali.month, nepali.other, nepali.tithi, nepali.name]
                == ["बुधबार", "८", "पुस २०८३", "23 December 2026", "चतुर्दशी", "पात्रो"])
    }

    @Test func theLinkIsTheSharedOne() throws {
        let file = URL(filePath: #filePath).appending(path: "../../../../../core/invite.json").standardized
        let json = try JSONSerialization.jsonObject(with: Data(contentsOf: file))
        let link = try #require((json as? [String: Any])?["link"] as? String)
        #expect(Links.invite.absoluteString == link)
    }

    @Test(arguments: Language.allCases)
    func thePictureSentHasACodeThatReadsAsTheLink(language: Language) throws {
        let png = try #require(try leaf(try preferences(), language).png(.anek))
        let image = try #require(NSBitmapImageRep(data: png)?.cgImage)
        #expect(image.width == 900 && image.height == 1176)
        if let folder = ProcessInfo.processInfo.environment["PATRO_SNAPSHOTS"] {
            try png.write(to: URL(filePath: folder).appending(path: "share-picture-\(language.rawValue).png"))
        }
        let detector = try #require(CIDetector(ofType: CIDetectorTypeQRCode, context: nil, options: nil))
        let found = detector.features(in: CIImage(cgImage: image)).compactMap {
            ($0 as? CIQRCodeFeature)?.messageString
        }
        #expect(found == [Links.invite.absoluteString])
    }

    @Test func theWordsCarryTheLinkWithOrWithoutThePicture() {
        let alone = SharePage.items(.english, picture: nil)
        #expect(
            alone as? [String] == [
                "I use Patro for Nepali dates, tithi and holidays. Have a look: " + Links.invite.absoluteString
            ])
        #expect(SharePage.items(.nepali, picture: URL.temporaryDirectory).count == 2)
    }

    @Test func tellingAFriendStaysInTheApp() {
        #expect(OpenSourcePage.Way.tell.destination == nil)
        #expect(OpenSourcePage.Way.tell.detail(.english) == "Send them today’s page")
    }
}
