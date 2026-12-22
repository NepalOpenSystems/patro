import AppKit
import PatroCalendar
import PatroUI
import SwiftUI
import Testing

@testable import PatroDesktop

@MainActor
struct ThemeMakerTests {
    private func maker(_ preferences: Preferences) throws -> ThemeMaker {
        let samples = URL(filePath: #filePath).appending(path: "../../../../Patro/Samples").standardized
        return ThemeMaker(preferences: preferences, bundle: try #require(Bundle(url: samples)))
    }

    private func photo(_ width: Int, _ height: Int) throws -> Data {
        let image = NSImage(size: CGSize(width: width, height: height), flipped: false) { box in
            NSGradient(starting: .systemOrange, ending: .systemGreen)?.draw(in: box, angle: 90)
            return true
        }
        return try #require(image.tiffRepresentation)
    }

    @Test func makesSavesAndDeletesATheme() throws {
        let preferences = try preferences()
        let maker = try maker(preferences)
        maker.make()
        maker.use(.kite)
        #expect(maker.draft.art?.isSoft == false)
        #expect(!maker.canSave)
        maker.draft.name = "  Dashain "
        maker.save()
        let theme = try #require(preferences.themes.own.first)
        #expect(theme.name == "Dashain")
        #expect(maker.screen == .card(theme.id))
        maker.use(theme)
        #expect(preferences.themes.current.theme.id == theme.id)
        maker.delete(theme)
        #expect(preferences.themes.own.isEmpty)
        #expect(preferences.themes.current == .himal)
        maker.undo()
        #expect(preferences.themes.current.theme.id == theme.id)
        #expect(preferences.themes.picture(of: theme) != nil)
        preferences.themes.remove(theme)
        preferences.themes.tidy()
        #expect(preferences.themes.picture(of: theme) == nil)
    }

    @Test func aPhotoFillsTheSkyAndAFileThatIsNoPictureIsRefused() async throws {
        let maker = try maker(try preferences())
        maker.make()
        await maker.use(try photo(1600, 1200))
        let art = try #require(maker.draft.art)
        #expect(art.isSoft && art.width >= 390)
        #expect(!maker.draft.showsSkyline)
        await maker.use(Data("<svg/>".utf8))
        #expect(maker.toast != nil)
        #expect(maker.draft.art == art)
    }

    @Test func dragsCatchTheMiddleAndNeverLoseThePicture() throws {
        let maker = try maker(try preferences())
        maker.make()
        maker.use(.stupa)
        let start = try #require(maker.draft.art)
        maker.drag(from: start, by: CGSize(width: 192 - start.x, height: 0))
        #expect(maker.draft.art?.x == 195 && maker.isCentred)
        maker.drag(from: start, by: CGSize(width: 5000, height: -5000))
        let far = try #require(maker.draft.art)
        #expect(far.x - far.width / 2 <= 360 && far.y + far.height / 2 >= 40)
        maker.resize(from: start, pull: CGPoint(x: start.x + 50, y: start.y), to: CGPoint(x: start.x + 100, y: start.y))
        #expect(maker.draft.art?.width == start.width * 2)
    }

    @Test func picturesAreMadeSmall() throws {
        let picture = try #require(ThemePicture(try photo(3000, 2000)))
        #expect(max(picture.image.width, picture.image.height) <= ThemePicture.maxSide)
        #expect(picture.data.count <= ThemePicture.maxBytes)
        #expect(!picture.isCutOut)
    }

    @Test func drawsEveryScreen() throws {
        for face in Typeface.allCases {
            for language in Language.allCases {
                let preferences = try preferences()
                preferences.language = language
                preferences.typeface = face
                let maker = try maker(preferences)
                let dark = language == .english
                let name = "\(language.rawValue)-\(face.rawValue)"
                func draw(_ part: String) throws {
                    let page = ThemesPage(maker: maker).environment(\.typeface, face).frame(height: 780)
                    try render(page, dark: dark, to: "maker-\(part)-\(name)")
                }
                try draw("empty")
                maker.make()
                try draw("start")
                maker.use(dark ? .village : .stupa)
                try draw("picture")
                maker.step = .colors
                try draw("colors")
                maker.step = .name
                maker.draft.name = language("बौद्धको साँझ", "My village evening")
                try draw("name")
                maker.save()
                try draw("card")
                maker.make()
                maker.use(.kite)
                maker.draft.name = language("चङ्गा", "Kite")
                maker.save()
                maker.screen = .list
                try draw("list")
            }
        }
    }
}
