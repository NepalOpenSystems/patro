import AppKit
import CoreText
import PatroCalendar
import SwiftUI
import Synchronization

/// The fonts a person can choose. All ship with the app.
public enum Typeface: String, CaseIterable, Sendable {
    case anek, mukta, noto, baloo

    public var label: String {
        switch self {
        case .anek: "Anek"
        case .mukta: "Mukta"
        case .noto: "Noto Sans"
        case .baloo: "Baloo 2"
        }
    }

    private var family: String {
        switch self {
        case .anek: "Anek Devanagari"
        case .mukta: "Mukta"
        case .noto: "Noto Sans Devanagari"
        case .baloo: "Baloo 2"
        }
    }

    private var files: [String] {
        switch self {
        case .anek: ["anek_devanagari"]
        case .mukta: ["mukta_regular", "mukta_medium", "mukta_semibold", "mukta_bold"]
        case .noto: ["noto_sans_devanagari"]
        case .baloo: ["baloo_2"]
        }
    }

    public enum Weight: Double, Sendable {
        case regular = 400
        case medium = 500
        case semibold = 600
        case bold = 700
    }

    private struct Key: Hashable {
        let face: Typeface
        let size: Double
        let weight: Weight
        let condensed: Bool
    }

    private static let fonts = Mutex<[Key: Font]>([:])
    private static let registered = Mutex<Set<Typeface>>([])

    /// The font for the small tithi names in a month. English ones only fit a day in Anek's narrow letters:
    /// Mukta and Baloo have none, and Noto's are too wide.
    public func forTithi(in language: Language) -> Typeface { language == .english ? .anek : self }

    /// Loads the font's files the first time they are needed.
    public func register(from bundle: Bundle = .main) {
        guard Self.registered.withLock({ $0.insert(self).inserted }) else { return }
        if self != .anek { Self.anek.register(from: bundle) }
        for file in files {
            guard let url = bundle.url(forResource: file, withExtension: "ttf") else { continue }
            CTFontManagerRegisterFontsForURL(url as CFURL, .process, nil)
        }
    }

    public func font(_ size: Double, _ weight: Weight = .regular, condensed: Bool = false) -> Font {
        let key = Key(face: self, size: size, weight: weight, condensed: condensed)
        return Self.fonts.withLock { fonts in
            if let font = fonts[key] { return font }
            let font = Font(nsFont(size, weight, condensed: condensed) as CTFont)
            fonts[key] = font
            return font
        }
    }

    package func nsFont(_ size: Double, _ weight: Weight, condensed: Bool) -> NSFont {
        var attributes: [NSFontDescriptor.AttributeName: Any] = [.family: family]
        if self == .mukta {
            let suffix =
                switch weight {
                case .regular: "Regular"
                case .medium: "Medium"
                case .semibold: "SemiBold"
                case .bold: "Bold"
                }
            attributes = [.name: "Mukta-\(suffix)"]
        } else {
            // The variation axes 'wght' and 'wdth'.
            var axes: [Int: Double] = [0x7767_6874: weight.rawValue]
            if condensed, self != .baloo { axes[0x7764_7468] = 78 }
            // The system finds Baloo's weights by its font name, not by its family.
            if self == .baloo { attributes = [.name: "Baloo2-Regular"] }
            attributes[.variation] = axes
        }
        return NSFont(descriptor: NSFontDescriptor(fontAttributes: attributes), size: size) ?? .systemFont(ofSize: size)
    }
}

extension EnvironmentValues {
    @Entry public var typeface = Typeface.anek
}

private struct TypeStyle: ViewModifier {
    @Environment(\.typeface) private var typeface
    let size: Double
    let weight: Typeface.Weight
    let line: Double?
    let condensed: Bool

    func body(content: Content) -> some View {
        content.font(typeface.font(size, weight, condensed: condensed)).lineLimit(1).frame(
            height: line.map { CGFloat($0) })
    }
}

extension View {
    /// The design's type: size, weight and line height in points.
    public func type(
        _ size: Double, _ weight: Typeface.Weight = .regular, line: Double? = nil, condensed: Bool = false
    ) -> some View {
        modifier(TypeStyle(size: size, weight: weight, line: line, condensed: condensed))
    }
}
