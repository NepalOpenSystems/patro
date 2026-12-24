import AppKit
import PatroCalendar
import SwiftUI
import Testing

@testable import PatroUI
@testable import PatroWidgetViews

@MainActor
struct WidgetTests {
    /// 22 December 2026, 9:41:15 in the morning in Kathmandu.
    private let morning = Date(timeIntervalSince1970: (20809 * 1440 + 581 - 345) * 60 + 15)

    private static let sizes: [WidgetKind: [WidgetSize]] = [
        .today: [.small, .medium, .large], .week: [.medium], .month: [.large], .moon: [.small], .clocks: [.small],
        .world: [.medium], .countdown: [.small],
    ]

    @Test(arguments: WidgetKind.allCases) func schedulesOnlyMoveForward(kind: WidgetKind) {
        for home in [Place.kathmandu, .sydney] {
            let dates = WidgetSchedule.dates(for: kind, from: morning, home: home)
            #expect(dates.first == morning && dates == dates.sorted() && Set(dates).count == dates.count)
            // At most a dozen reloads a day, well inside what the system allows.
            #expect(dates[dates.count - 1].timeIntervalSince(morning) >= 7100)
        }
    }

    @Test func daysTurnAtMidnightEvenWhenTheClocksChange() throws {
        // Sydney's clocks go back on 4 April 2027.
        let start = Date(timeIntervalSince1970: 20_911 * 86400)
        for date in WidgetSchedule.dates(for: .month, from: start, home: .sydney).dropFirst() {
            #expect(Place.sydney.local(date).minute == 0)
        }
    }

    @Test func clocksTickOnTheMinute() {
        let dates = WidgetSchedule.dates(for: .clocks, from: morning, home: .sydney)
        #expect(dates.dropFirst().allSatisfy { $0.timeIntervalSince1970.truncatingRemainder(dividingBy: 60) == 0 })
        #expect(dates[1].timeIntervalSince(morning) == 45)
    }

    @Test func eachFestivalIsListedOnce() {
        let next = Upcoming.after(20809, count: 6)
        #expect(next.count == 6)
        #expect(zip(next, next.dropFirst()).allSatisfy { $0.holiday != $1.holiday && $0.daysAway < $1.daysAway })
    }

    @Test func pictures() throws {
        let fonts = URL(filePath: #filePath).appending(path: "../../../../../fonts/res/font")
            .standardized
        Typeface.anek.register(from: try #require(Bundle(url: fonts)))
        let nyc = try #require(Place.byID("nyc"))
        for look in ["light", "dark", "flat"] {
            for kind in WidgetKind.allCases {
                for size in Self.sizes[kind] ?? [] {
                    let moment = WidgetMoment(
                        date: morning, language: look == "dark" ? .english : .nepali, home: .kathmandu,
                        places: kind == .clocks ? [.sydney, .kathmandu] : [.kathmandu, .sydney, nyc])
                    let widget = PatroWidgetView(kind: kind, size: size, moment: moment, isFlat: look == "flat")
                    let view = widget.frame(width: size.width * 1.08, height: size == .large ? 382 : 170)
                        .background {
                            if look == "flat" { Color(hex: 0x57294A) } else { PatroWidgetBackground(kind: kind) }
                        }
                        .clipShape(.rect(cornerRadius: 20))
                        .environment(\.colorScheme, look == "dark" ? .dark : .light)
                    let renderer = ImageRenderer(content: view)
                    renderer.scale = 2
                    let image = NSBitmapImageRep(cgImage: try #require(renderer.cgImage))
                    if let folder = ProcessInfo.processInfo.environment["PATRO_SNAPSHOTS"] {
                        let png = try #require(image.representation(using: .png, properties: [:]))
                        try png.write(to: URL(filePath: folder).appending(path: "widget-\(look)-\(kind)-\(size).png"))
                    }
                }
            }
        }
    }

    @Test func longNamePictures() throws {
        let fonts = URL(filePath: #filePath).appending(path: "../../../../../fonts/res/font")
            .standardized
        Typeface.anek.register(from: try #require(Bundle(url: fonts)))
        let places = try ["bandar-seri-begawan", "ho-chi-minh-city", "thiruvananthapuram"].map {
            try #require(Place.byID($0))
        }
        for language in Language.allCases {
            for (kind, size) in [(WidgetKind.world, WidgetSize.medium), (.clocks, .small)] {
                let moment = WidgetMoment(date: morning, language: language, home: places[0], places: places)
                let renderer = ImageRenderer(
                    content: PatroWidgetView(kind: kind, size: size, moment: moment, isFlat: false)
                        .frame(width: size.width * 1.08, height: 170)
                        .background { PatroWidgetBackground(kind: kind) })
                renderer.scale = 2
                let image = NSBitmapImageRep(cgImage: try #require(renderer.cgImage))
                if let folder = ProcessInfo.processInfo.environment["PATRO_SNAPSHOTS"] {
                    let png = try #require(image.representation(using: .png, properties: [:]))
                    try png.write(to: URL(filePath: folder).appending(path: "long-\(kind)-\(language.rawValue).png"))
                }
            }
        }
    }

    /// The narrowest day in the month and week widgets is just under 45 points wide.
    @Test func namesFitTheirDay() throws {
        let fonts = URL(filePath: #filePath).appending(path: "../../../../../fonts/res/font")
            .standardized
        Typeface.anek.register(from: try #require(Bundle(url: fonts)))
        for language in Language.allCases {
            for index in 0..<30 {
                let font = Typeface.anek.nsFont(11, Names.isKeyTithi(index) ? .semibold : .regular, condensed: true)
                let name = NSAttributedString(string: Names.tithi(index, language), attributes: [.font: font])
                #expect(name.size().width <= 42, "\(name.string)")
            }
        }
    }
}
