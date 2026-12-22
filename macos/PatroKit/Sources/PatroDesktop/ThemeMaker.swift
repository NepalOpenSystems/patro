import AppKit
import Observation
import PatroCalendar
import PatroUI

/// The four drawings to start from.
enum SampleArt: String, CaseIterable {
    case stupa, kite, swing, village

    func name(_ language: Language) -> String {
        switch self {
        case .stupa: language("स्तुप", "Stupa")
        case .kite: language("चङ्गा", "Kite")
        case .swing: language("पिङ", "Swing")
        case .village: language("गाउँको तस्बिर", "Village")
        }
    }

    /// Where it stands to begin with.
    func art(_ picture: String, aspect: Double) -> ThemeArt {
        let (x, y, width) =
            switch self {
            case .stupa: (206.0, 262.0, 224.0)
            case .kite: (128, 232, 104)
            case .swing: (196, 264, 168)
            case .village: (195, 284, 400)
            }
        return ThemeArt(picture: picture, aspect: aspect, x: x, y: y, width: width, isSoft: self == .village)
    }
}

/// The page where people make their own themes: what is on it and what they have done so far.
@MainActor @Observable
final class ThemeMaker {
    enum Screen: Equatable {
        case list, edit
        case card(String)
    }

    enum Step: CaseIterable { case picture, colors, name }

    struct Toast: Equatable {
        let id = UUID()
        let text: String
        var undo: OwnTheme?
        var index = 0
        var wasInUse = false
    }

    static let limit = 50
    static let nameLength = 24
    static let readyHues: [Double] = [212, 268, 330, 12, 34, 150, 184]

    let preferences: Preferences
    @ObservationIgnored private let bundle: Bundle
    @ObservationIgnored private var drawings: [SampleArt: NSImage] = [:]

    var screen = Screen.list
    var step = Step.picture
    var minute = 545.0
    /// The theme on the canvas.
    var draft = OwnTheme(id: "")
    private(set) var image: CGImage?
    private(set) var hues: [Double] = []
    /// Set while the picture is new and not saved yet.
    @ObservationIgnored private var newPicture: ThemePicture?
    private(set) var hasMoved = false
    /// The picture sits in the middle, so a line shows there.
    private(set) var isCentred = false
    var toast: Toast?

    init(preferences: Preferences, bundle: Bundle = .main) {
        self.preferences = preferences
        self.bundle = bundle
    }

    var themes: Themes { preferences.themes }
    var sky: SkyTheme { SkyTheme(.own(draft), picture: image) }
    var name: String { draft.name.trimmingCharacters(in: .whitespacesAndNewlines) }

    // MARK: Starting

    func make() {
        guard themes.own.count < Self.limit else {
            say(
                preferences.language(
                    "\(Names.digits("\(Self.limit)")) थिम भइसके। पहिले एउटा मेटाउनुहोस्।",
                    "You have \(Self.limit) themes. Delete one first."))
            return
        }
        begin(OwnTheme(id: Self.newID()), image: nil, hues: [])
    }

    func edit(_ theme: OwnTheme) {
        let image = themes.picture(of: theme)
        begin(theme, image: image, hues: image.map(ThemePicture.hues) ?? [])
        hasMoved = true
    }

    private func begin(_ theme: OwnTheme, image: CGImage?, hues: [Double]) {
        draft = theme
        self.image = image
        self.hues = hues
        newPicture = nil
        hasMoved = false
        step = .picture
        minute = 545
        toast = nil
        screen = .edit
    }

    /// Letters and digits only, which every app and the server take.
    static func newID() -> String { UUID().uuidString.replacing("-", with: "").lowercased() }

    // MARK: The picture

    func drawing(_ sample: SampleArt) -> NSImage? {
        if let image = drawings[sample] { return image }
        let image = bundle.url(forResource: "sample-" + sample.rawValue, withExtension: "svg").flatMap(NSImage.init)
        drawings[sample] = image
        return image
    }

    func use(_ sample: SampleArt) {
        guard let picture = drawing(sample).flatMap(ThemePicture.init(drawing:)) else { return }
        put(picture) { sample.art($0, aspect: picture.aspect) }
    }

    func use(file: URL) async {
        let isOpen = file.startAccessingSecurityScopedResource()
        defer { if isOpen { file.stopAccessingSecurityScopedResource() } }
        // Read here, while the sandbox lets us.
        await use(try? Data(contentsOf: file, options: .mappedIfSafe))
    }

    func use(_ data: Data?) async {
        let picture = await Task.detached { data.flatMap(ThemePicture.init) }.value
        guard let picture else {
            say(preferences.language("यो तस्बिर खुलेन। अर्को छान्नुहोस्।", "That picture did not open. Try another."))
            return
        }
        // The page may have been left while the picture was being read.
        guard screen == .edit else { return }
        put(picture) { ThemeArt(picture: $0, aspect: picture.aspect, isCutOut: picture.isCutOut) }
    }

    private func put(_ picture: ThemePicture, _ place: (String) -> ThemeArt) {
        let art = place(Self.newID())
        newPicture = picture
        image = picture.image
        hues = picture.hues
        draft.art = art
        draft.showsSkyline = !art.isSoft
        if let hue = hues.first { draft.hue = hue }
        hasMoved = false
        step = .picture
    }

    func removePicture() {
        draft.art = nil
        draft.showsSkyline = true
        image = nil
        newPicture = nil
        hues = []
    }

    func change(_ change: (inout ThemeArt) -> Void) {
        guard var art = draft.art else { return }
        change(&art)
        art.settle()
        draft.art = art
        hasMoved = true
    }

    /// Follows a drag, and catches the middle when it is close.
    func drag(from start: ThemeArt, by offset: CGSize) {
        let x = start.x + offset.width
        isCentred = abs(x - 195) < 6
        change {
            $0.x = isCentred ? 195 : x
            $0.y = start.y + offset.height
        }
    }

    /// A corner pulled from one point to another. The middle stays.
    func resize(from start: ThemeArt, pull: CGPoint, to end: CGPoint) {
        func reach(_ p: CGPoint) -> Double { hypot(p.x - start.x, p.y - start.y) }
        change { $0.width = start.width * reach(end) / max(reach(pull), 12) }
    }

    func endDrag() { isCentred = false }

    // MARK: Finishing

    var canSave: Bool { !name.isEmpty }

    func save() {
        guard canSave else { return }
        var theme = draft
        theme.name = name
        do {
            try themes.save(theme, picture: newPicture)
        } catch {
            say(preferences.language("थिम राख्न सकिएन। फेरि प्रयास गर्नुहोस्।", "The theme was not saved. Try again."))
            return
        }
        newPicture = nil
        screen = .card(theme.id)
    }

    func use(_ theme: OwnTheme) {
        themes.use(.own(theme))
        say(preferences.language("थिम लाग्यो", "Theme is on"))
    }

    func delete(_ theme: OwnTheme) {
        guard let index = themes.own.firstIndex(where: { $0.id == theme.id }) else { return }
        let wasInUse = themes.current.theme.id == theme.id
        themes.remove(theme)
        screen = .list
        toast = Toast(
            text: preferences.language("थिम हट्यो", "Theme deleted"), undo: theme, index: index, wasInUse: wasInUse)
    }

    func undo() {
        guard let toast, let theme = toast.undo else { return }
        themes.restore(theme, at: toast.index)
        if toast.wasInUse { themes.use(.own(theme)) }
        self.toast = nil
    }

    private func say(_ text: String) { toast = Toast(text: text) }
}
