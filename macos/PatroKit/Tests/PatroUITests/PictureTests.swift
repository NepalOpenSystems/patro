import AppKit
import PatroCalendar
import SwiftUI
import Testing

@testable import PatroUI

private let fonts = URL(filePath: #filePath)
    .appending(path: "../../../../../fonts/res/font").standardized

@MainActor
func render(_ view: some View, to name: String) throws -> NSBitmapImageRep {
    let renderer = ImageRenderer(content: view)
    renderer.scale = 2
    let image = try #require(renderer.cgImage)
    let bitmap = NSBitmapImageRep(cgImage: image)
    // Set PATRO_SNAPSHOTS to a folder to look at the pictures.
    if let folder = ProcessInfo.processInfo.environment["PATRO_SNAPSHOTS"] {
        let png = try #require(bitmap.representation(using: .png, properties: [:]))
        try png.write(to: URL(filePath: folder).appending(path: name + ".png"))
    }
    return bitmap
}

@MainActor
struct PictureTests {
    init() throws {
        let bundle = try #require(Bundle(url: fonts))
        for face in Typeface.allCases { face.register(from: bundle) }
    }

    @Test func paths() {
        #expect(Path(svg: "M10 20h5v-5l-5 5z").boundingRect == CGRect(x: 10, y: 15, width: 5, height: 5))
        let line = Path(svg: "M0-5.5 1.3-1.3").boundingRect
        #expect(line.minY == -5.5 && abs(line.maxY + 1.3) < 1e-6 && abs(line.maxX - 1.3) < 1e-6)
        #expect(Scenery.mountains.boundingRect.minY == 202)
        #expect(Scenery.hill.boundingRect.maxX >= 790)
    }

    @Test func aLoweredMoonStaysUnderTheText() {
        var style = SkyStyle(crop: CGRect(x: 0, y: 59, width: 390, height: 326))
        style.moonTop = 212
        for serial in stride(from: 20450, to: 20820, by: 3) {
            let day = SkyDay(serial: serial, place: .kathmandu)
            for minute in stride(from: 0.0, to: 1440, by: 20) {
                #expect(day.moon(minute, over: .town(.kathmandu), style: style).y >= 212)
            }
        }
    }

    @Test func moonGrowsAndShrinks() {
        func holds(_ e: Double, _ x: Double) -> Bool { Path(moon: e, radius: 10).contains(CGPoint(x: x, y: 0)) }
        #expect(holds(45, 9) && !holds(45, 0))
        #expect(holds(135, 0) && !holds(135, -9))
        #expect(holds(180, 9) && holds(180, -9))
        #expect(holds(225, 0) && !holds(225, 9))
        #expect(holds(315, -9) && !holds(315, 0))
    }

    @Test(arguments: Typeface.allCases) func fontsLoad(face: Typeface) {
        let family = face.nsFont(20, .semibold, condensed: false).familyName
        #expect(family?.hasPrefix(face.label) == true)
    }

    @Test func condensedIsNarrower() {
        let text = "त्रयोदशी" as NSString
        let widths = [false, true].map {
            text.size(withAttributes: [.font: Typeface.anek.nsFont(20, .regular, condensed: $0)]).width
        }
        #expect(widths[1] < widths[0] * 0.92)
    }

    @Test(arguments: [("ktm", 581.0), ("ktm", 1010), ("ktm", 1260), ("syd", 1180), ("doh", 380), ("nyc", 720)])
    func sky(place: String, minute: Double) throws {
        let place = try #require(Place.byID(place))
        let view = SkyView(
            serial: 20809, minute: minute, now: 700, place: place, language: .nepali,
            style: SkyStyle(crop: CGRect(x: 0, y: 59, width: 390, height: 326)))
        let bitmap = try render(view.frame(width: 340, height: 284), to: "sky-\(place.id)-\(Int(minute))")
        #expect(bitmap.pixelsWide == 680)
    }
}

@MainActor
struct ThemeTests {
    init() throws {
        let bundle = try #require(Bundle(url: fonts))
        Typeface.anek.register(from: bundle)
    }

    @Test(arguments: DrawnTheme.allCases) func themes(theme: DrawnTheme) throws {
        for minute in [330.0, 700, 1018, 1260] {
            let view = SkyView(
                serial: 20809, minute: minute, now: 700, place: .kathmandu, theme: SkyTheme(.drawn(theme)),
                language: .english, style: SkyStyle(crop: CGRect(x: 0, y: 59, width: 390, height: 326)))
            _ = try render(view.frame(width: 340, height: 284), to: "theme-\(theme.rawValue)-\(Int(minute))")
        }
    }

    @Test func themeCoversWideWidgets() throws {
        let style = SkyStyle(crop: CGRect(x: -330, y: 200, width: 1050, height: 180))
        for theme in DrawnTheme.allCases {
            let view = SkyView(
                serial: 20809, minute: 700, place: .kathmandu, theme: SkyTheme(.drawn(theme)), language: .english,
                style: style)
            _ = try render(view.frame(width: 700, height: 120), to: "theme-wide-\(theme.rawValue)")
        }
    }

    @Test func arcs() {
        let circle = Path(svg: "M10 0a10 10 0 1 1 0 20 10 10 0 1 1 0-20z").boundingRect
        #expect(abs(circle.minX) < 0.01 && abs(circle.maxX - 20) < 0.01 && abs(circle.maxY - 20) < 0.01)
        // A radius too small for the distance grows to fit.
        let small = Path(svg: "M0 0a1 1 0 0 1 20 0").boundingRect
        #expect(abs(small.minY + 10) < 0.01 && abs(small.maxX - 20) < 0.01)
        // A quarter turn stays inside its corner.
        let corner = Path(svg: "M0 0a10 10 0 0 1 10 10").boundingRect
        #expect(abs(corner.width - 10) < 0.01 && abs(corner.height - 10) < 0.01)
    }
}
