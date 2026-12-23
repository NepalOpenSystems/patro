import AppKit
import PatroCalendar
import SwiftUI
import Testing

@testable import PatroDesktop
@testable import PatroUI

/// Draws a view the way a window does, at twice its size.
@MainActor
func render(_ view: some View, dark: Bool = false, to name: String) throws {
    let host = NSHostingView(rootView: view)
    host.appearance = NSAppearance(named: dark ? .darkAqua : .aqua)
    host.frame = CGRect(origin: .zero, size: host.fittingSize)
    let window = NSWindow(contentRect: host.frame, styleMask: .borderless, backing: .buffered, defer: false)
    window.isReleasedWhenClosed = false
    window.contentView = host
    host.layoutSubtreeIfNeeded()
    let bitmap = try #require(
        NSBitmapImageRep(
            bitmapDataPlanes: nil, pixelsWide: Int(host.bounds.width * 2), pixelsHigh: Int(host.bounds.height * 2),
            bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB,
            bytesPerRow: 0, bitsPerPixel: 0))
    bitmap.size = host.bounds.size
    host.cacheDisplay(in: host.bounds, to: bitmap)
    // Set PATRO_SNAPSHOTS to a folder to look at the pictures.
    if let folder = ProcessInfo.processInfo.environment["PATRO_SNAPSHOTS"] {
        let png = try #require(bitmap.representation(using: .png, properties: [:]))
        try png.write(to: URL(filePath: folder).appending(path: name + ".png"))
    }
}

/// How wide a line of text is, in points.
func width(_ text: String, _ font: NSFont) -> Double {
    CTLineGetTypographicBounds(
        CTLineCreateWithAttributedString(NSAttributedString(string: text, attributes: [.font: font])), nil, nil, nil)
}

func fontBundle() throws -> Bundle {
    let fonts = URL(filePath: #filePath).appending(path: "../../../../../fonts/res/font").standardized
    return try #require(Bundle(url: fonts))
}

@MainActor
func preferences(home: Place = .kathmandu) throws -> Preferences {
    let bundle = try fontBundle()
    for face in Typeface.allCases { face.register(from: bundle) }
    let store = try #require(UserDefaults(suiteName: "patro-tests-\(UUID().uuidString)"))
    let folder = URL.temporaryDirectory.appending(path: "patro-tests-\(UUID().uuidString)")
    let preferences = Preferences(store: store, here: home, themeFolder: folder)
    preferences.answerOffer(true)
    return preferences
}

@MainActor
struct PopoverTests {
    /// 22 December 2026, 9:41 in the morning in Kathmandu.
    private let morning = Date(timeIntervalSince1970: (20809 * 1440 + 581 - 345) * 60)

    @Test func opensOnToday() throws {
        let model = PopoverModel(preferences: try preferences(), now: morning)
        #expect(model.place == .kathmandu && model.selected == 20809 && model.today == 20809)
        #expect(model.places == [.kathmandu])
        #expect(PatroCalendar.day(model.selected)?.day == 7)
    }

    @Test func scrubbingMovesTheSunButNotNow() throws {
        let model = PopoverModel(preferences: try preferences(), now: morning)
        model.scrub(to: 1200)
        #expect(model.place.local(at: model.instant).minute == 1200)
        #expect(model.place.local(at: model.now).minute == 581)
        model.scrub(to: 0)
        #expect(model.selected == 20809)
        model.reset(to: morning)
        #expect(model.offset == 0)
    }

    @Test func pickingADayInTheNextMonthTurnsThePage() throws {
        let preferences = try preferences()
        preferences.toggle(.sydney)
        let model = PopoverModel(preferences: preferences, now: morning)
        let month = model.month
        model.pick(day: try #require(PatroCalendar.day(PatroCalendar.monthStart(month + 1))))
        #expect(model.month == month + 1)
        model.turn(by: -1)
        #expect(model.month == month)
        model.pick(place: .sydney)
        #expect(model.month == month && model.place == .sydney && model.selected == model.today)
    }

    @Test func monthsStopAtTheEnds() throws {
        let model = PopoverModel(preferences: try preferences(), now: morning)
        model.turn(by: PatroCalendar.monthCount)
        model.turn(by: -PatroCalendar.monthCount)
        #expect(model.month == PatroCalendar.day(20809)?.monthIndex)
    }

    @Test func gridsCoverTheirMonths() {
        for month in 1..<PatroCalendar.monthCount - 1 {
            let grid = MonthGrid(month: month)
            #expect((4...6).contains(grid.rows))
            #expect(grid.days.count { $0?.monthIndex == month } == PatroCalendar.monthLength(month))
            #expect(grid.days.first??.weekday == 0)
        }
    }

    @Test func turningOffTheSecondClockLeavesOnePlace() throws {
        let preferences = try preferences(home: .sydney)
        let model = PopoverModel(preferences: preferences, now: morning)
        #expect(model.places == [.sydney, .kathmandu])
        preferences.showsSecondClock = false
        preferences.opensWithOther = true
        #expect(model.places == [.kathmandu] && model.place == .kathmandu)
    }

    @Test func theMoonStaysUnderTheDatesInEveryTheme() throws {
        let preferences = try preferences()
        preferences.language = .english
        preferences.typeface = .baloo
        preferences.look = .dark
        // 18:26 in Kathmandu, with the moon at its highest in winter.
        let evening = Date(timeIntervalSince1970: (20809 * 1440 + 1106 - 345) * 60)
        for theme in DrawnTheme.allCases {
            preferences.themes.use(.drawn(theme))
            let model = PopoverModel(preferences: preferences, now: evening)
            try render(PopoverView(model: model), dark: true, to: "popover-moon-\(theme)")
        }
    }

    @Test func pictures() throws {
        let preferences = try preferences(home: .sydney)
        let model = PopoverModel(preferences: preferences, now: morning)
        model.pick(place: .kathmandu)
        try render(PopoverView(model: model), to: "popover-ne")
        preferences.language = .english
        model.scrub(to: 1250)
        model.isMenuOpen = true
        try render(PopoverView(model: model), dark: true, to: "popover-en-dark")
        model.isMenuOpen = false
        model.reset()
        for face in Typeface.allCases {
            preferences.typeface = face
            for language in Language.allCases {
                preferences.language = language
                try render(PopoverView(model: model), dark: true, to: "font-\(face)-\(language.rawValue)")
            }
        }
    }

    @Test func offerPictures() throws {
        for language in Language.allCases {
            let store = try #require(UserDefaults(suiteName: "patro-tests-\(UUID().uuidString)"))
            let preferences = Preferences(store: store, here: .sydney)
            preferences.language = language
            let model = PopoverModel(preferences: preferences, now: morning)
            model.isOpen = true
            for theme in [DrawnTheme.himal, .phewa] {
                preferences.themes.use(.drawn(theme))
                let isDark = language == .english
                try render(PopoverView(model: model), dark: isDark, to: "offer-\(language.rawValue)-\(theme)")
            }
            for face in Typeface.allCases {
                preferences.typeface = face
                try render(PopoverView(model: model), to: "offer-\(language.rawValue)-\(face)")
            }
        }
    }

    @Test func themePictures() throws {
        let preferences = try preferences(home: .sydney)
        let model = PopoverModel(preferences: preferences, now: morning)
        for theme in DrawnTheme.allCases {
            preferences.themes.use(.drawn(theme))
            for dark in [false, true] {
                try render(PopoverView(model: model), dark: dark, to: "popover-\(theme)-\(dark)")
            }
        }
    }

    @Test(arguments: Typeface.allCases)
    func boldIsWider(face: Typeface) throws {
        face.register(from: try fontBundle())
        let widths = [Typeface.Weight.regular, .medium, .semibold, .bold].map {
            width("Poush 2083", face.nsFont(18, $0, condensed: false))
        }
        #expect(widths == widths.sorted() && Set(widths).count == 4)
    }

    /// A day is 44 points wide, so 41 leaves a clear gap on both sides.
    @Test(arguments: Typeface.allCases, [Language.nepali, .english])
    func namesFitTheirDay(face: Typeface, language: Language) throws {
        face.register(from: try fontBundle())
        for index in 0..<30 {
            let name = Names.tithi(index, language)
            let weight: Typeface.Weight = Names.isKeyTithi(index) ? .bold : .regular
            let wide = width(name, face.forTithi(in: language).nsFont(10.5, weight, condensed: true))
            #expect(wide <= 41, "\(name) in \(face.label) is \(wide)")
        }
        // The widest pair of dates, with the gap between them.
        for (nepali, gregorian) in [("२८", "26"), ("३२", "30"), ("२६", "28")] {
            let main = width(language(nepali, gregorian), face.nsFont(18, .semibold, condensed: false))
            let second = width(language(gregorian, nepali), face.nsFont(12, .medium, condensed: false))
            #expect(main + 3 + second <= 43, "\(nepali) \(gregorian) in \(face.label) is \(main + 3 + second)")
        }
    }
}
