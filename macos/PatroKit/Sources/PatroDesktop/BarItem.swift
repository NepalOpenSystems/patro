import AppKit
import PatroCalendar
import PatroUI
import SwiftUI

/// What the menu bar item shows at one moment.
struct BarContent: Equatable {
    let text: String
    let day: String
    let elongation: Double
    /// When any of it next changes.
    let next: Date

    @MainActor
    init(_ preferences: Preferences, at date: Date) {
        let language = preferences.language
        let instant = date.timeIntervalSince1970 / 60
        let here = preferences.home.local(at: instant)
        let nepal = Place.kathmandu.local(at: instant)
        let tithi = Astronomy.tithi(nepal.serial, minute: nepal.minute)
        let today = PatroCalendar.day(here.serial)
        let number = today.map { Names.number($0.day, language) } ?? ""
        let label = today.map { number + " " + Names.month($0.month, language) } ?? ""
        day = number
        text =
            switch preferences.barText {
            case .date: label
            case .tithi: label + ", " + Names.tithi(tithi.index, language)
            case .time: preferences.other.map { Self.time($0, instant, language) } ?? label
            case .none: ""
            }
        elongation = tithi.elongation

        var minutes = 1440 - here.minute
        switch preferences.barText {
        case .time: minutes = min(minutes, 1 - instant.truncatingRemainder(dividingBy: 1))
        case .tithi: minutes = min(minutes, tithi.end - nepal.minute)
        case .date, .none: break
        }
        // The moon's shape moves too slowly to need more than this.
        if preferences.shownIcon == .moon { minutes = min(minutes, 180) }
        next = date.addingTimeInterval(max(minutes * 60, 0.5))
    }

    static func time(_ place: Place, _ instant: Double, _ language: Language) -> String {
        place.clockName(language) + " " + Names.clock(place.local(at: instant).minute, language)
    }
}

/// Icons for the menu bar. They are templates, so the system colours them for light, dark and tinted bars.
enum BarImage {
    static func moon(elongation: Double) -> NSImage {
        template(width: 16) { context in
            context.translateBy(x: 8, y: 8)
            let disc = CGRect(x: -7.2, y: -7.2, width: 14.4, height: 14.4)
            context.setFillColor(gray: 0, alpha: 0.25)
            context.fillEllipse(in: disc)
            context.setStrokeColor(gray: 0, alpha: 0.8)
            context.strokeEllipse(in: disc)
            context.addPath(
                MoonShape(elongation: elongation).path(in: CGRect(x: -7, y: -7, width: 14, height: 14)).cgPath)
            context.setFillColor(gray: 0, alpha: 1)
            context.fillPath()
        }
    }

    /// The day cut out of a solid tile.
    @MainActor
    static func day(_ day: String, typeface: Typeface) -> NSImage {
        let text = NSAttributedString(string: day, attributes: [.font: typeface.nsFont(13.5, .bold, condensed: false)])
        let ink = text.boundingRect(with: .zero, options: .usesDeviceMetrics)
        return template(width: max(18, ink.width.rounded(.up) + 7)) { context in
            let box = context.boundingBoxOfClipPath
            context.addPath(CGPath(roundedRect: box, cornerWidth: 4.5, cornerHeight: 4.5, transform: nil))
            context.fillPath()
            context.setBlendMode(.destinationOut)
            // The context is flipped; text is drawn from its baseline the right way up.
            context.translateBy(x: box.midX - ink.midX, y: box.midY + ink.midY)
            context.scaleBy(x: 1, y: -1)
            context.textMatrix = .identity
            CTLineDraw(CTLineCreateWithAttributedString(text), context)
        }
    }

    private static func template(width: Double, _ draw: @escaping (CGContext) -> Void) -> NSImage {
        let image = NSImage(size: NSSize(width: width, height: 16), flipped: true) { _ in
            guard let context = NSGraphicsContext.current?.cgContext else { return false }
            draw(context)
            return true
        }
        image.isTemplate = true
        return image
    }
}
