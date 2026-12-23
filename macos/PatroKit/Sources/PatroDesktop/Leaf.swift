import AppKit
import PatroCalendar
import PatroUI
import SwiftUI

/// The words on today's page. The language's own calendar leads, and the other one follows on the paper.
struct LeafWords: Equatable {
    let weekday: String
    let day: String
    let month: String
    let other: String
    let tithi: String
    let name: String

    init(_ day: PatroDay, _ language: Language) {
        let bikram = Names.month(day.month, language) + " " + Names.number(day.year, language)
        let gregorian = "\(Names.adMonth(day.adMonth)) \(day.adYear)"
        weekday = Names.weekday(day.weekday, language)
        tithi = Names.tithi(day.tithiIndex, language)
        name = language("पात्रो", "Patro")
        self.day = language == .nepali ? Names.number(day.day, language) : "\(day.adDay)"
        month = language == .nepali ? bikram : gregorian
        other = language == .nepali ? "\(day.adDay) \(gregorian)" : "\(day.day) \(bikram)"
    }
}

/// Today's page of the calendar. What is on the screen is exactly what a friend gets, code and all, because some apps
/// keep a picture and drop the words sent with it.
struct Leaf: View {
    static let size = CGSize(width: 300, height: 392)
    private static let skyHeight = 244.0
    private static let code = QRCode.draw(Links.invite).path
    private static let ink = Color(hex: 0x16213E)

    let theme: SkyTheme
    let place: Place
    let minute: Double
    let day: PatroDay
    let language: Language
    var icon: NSImage = NSApplication.shared.applicationIconImage
    @Environment(\.typeface) private var typeface

    var words: LeafWords { LeafWords(day, language) }

    var body: some View {
        VStack(spacing: 0) {
            SkyView(
                serial: day.serial, minute: minute, place: place, theme: theme, language: language,
                style: .plain(crop: CGRect(x: 20, y: 85, width: 350, height: 285))
            )
            .frame(height: Self.skyHeight)
            Color.white
        }
        .overlay { Canvas { context, _ in draw(context) } }
        .frame(width: Self.size.width, height: Self.size.height)
    }

    private func draw(_ context: GraphicsContext) {
        let words = words
        let (middle, sky) = (Self.size.width / 2, Self.skyHeight)
        var shaded = context
        shaded.addFilter(.shadow(color: Color(hex: 0x0A1024, opacity: 0.45), radius: 8, y: 2))
        write(shaded, words.weekday, 19, .semibold, .white, at: CGPoint(x: middle, y: 60))
        write(shaded, words.day, 108, .bold, .white, at: CGPoint(x: middle, y: 152))
        write(shaded, words.month, 23, .semibold, .white, at: CGPoint(x: middle, y: 184), room: 260)

        let mute = Color(hex: 0x56617F)
        write(context, words.other, 18, .bold, Self.ink, at: CGPoint(x: 20, y: sky + 38), anchor: 0, room: 154)
        write(context, words.tithi, 16, .medium, mute, at: CGPoint(x: 20, y: sky + 62), anchor: 0, room: 154)
        // A Mac icon keeps a tenth of its box clear on each side.
        context.draw(Image(nsImage: icon), in: CGRect(x: 16, y: sky + 87, width: 40, height: 40))
        write(context, words.name, 20, .bold, Self.ink, at: CGPoint(x: 60, y: sky + 114), anchor: 0, room: 114)

        // The code without the generator's margin. The white paper round it is the margin.
        let box = Self.code.boundingRect
        var paper = context
        paper.translateBy(x: Self.size.width - 122, y: sky + 22)
        paper.scaleBy(x: 104 / box.width, y: 104 / box.height)
        paper.translateBy(x: -box.minX, y: -box.minY)
        paper.fill(Self.code, with: .color(Self.ink))
    }

    /// Writes on a baseline, smaller if it would not fit in `room`.
    private func write(
        _ context: GraphicsContext, _ text: String, _ size: Double, _ weight: Typeface.Weight, _ color: Color,
        at point: CGPoint, anchor: Double = 0.5, room: Double = 300
    ) {
        let text = context.resolve(Text(text).font(typeface.font(size, weight)).foregroundStyle(color))
        let box = text.measure(in: CGSize(width: 1000, height: 300))
        var context = context
        context.translateBy(x: point.x, y: point.y)
        let fit = min(1, room / box.width)
        context.scaleBy(x: fit, y: fit)
        let origin = CGPoint(x: -box.width * anchor, y: -text.firstBaseline(in: box))
        context.draw(text, in: CGRect(origin: origin, size: box))
    }

    /// The page as a PNG picture, three pixels to a unit.
    /// The typeface is passed in, as a leaf outside a view has no environment of its own.
    func png(_ typeface: Typeface) -> Data? {
        let renderer = ImageRenderer(content: environment(\.typeface, typeface))
        renderer.scale = 3
        return renderer.cgImage.flatMap { NSBitmapImageRep(cgImage: $0).representation(using: .png, properties: [:]) }
    }
}
