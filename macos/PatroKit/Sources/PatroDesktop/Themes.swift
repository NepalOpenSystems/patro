import AppKit
import ImageIO
import Observation
import PatroCalendar
import PatroSync
import PatroUI

/// The theme in use and the ones made here, kept on this Mac.
@MainActor @Observable
public final class Themes {
    @ObservationIgnored private let store: UserDefaults
    @ObservationIgnored private let folder: URL
    @ObservationIgnored private var loaded: [String: CGImage] = [:]

    private(set) var own: [OwnTheme] {
        didSet { store.set(try? JSONEncoder().encode(own), forKey: "ownThemes") }
    }
    /// Ready to draw.
    private(set) var current: SkyTheme
    /// The theme that was picked, nil if none ever was. It may be one that has not come from the account yet, and
    /// then Himal shows.
    private(set) var chosen: String? { didSet { store.set(chosen, forKey: "theme") } }

    public init(store: UserDefaults, folder: URL? = nil) {
        self.store = store
        self.folder =
            folder ?? URL.applicationSupportDirectory.appending(path: "Patro/Themes", directoryHint: .isDirectory)
        own =
            store.data(forKey: "ownThemes").flatMap { try? JSONDecoder().decode([OwnTheme].self, from: $0) } ?? []
        current = .himal
        chosen = store.string(forKey: "theme")
        if let theme = chosen.flatMap(theme) { current = sky(theme) }
    }

    private func theme(_ id: String) -> Theme? {
        DrawnTheme(rawValue: id).map(Theme.drawn) ?? own.first { $0.id == id }.map(Theme.own)
    }

    func use(_ theme: Theme) {
        current = sky(theme)
        chosen = theme.id
    }

    func sky(_ theme: Theme) -> SkyTheme {
        guard case .own(let own) = theme, let art = own.art else { return SkyTheme(theme) }
        return SkyTheme(theme, picture: picture(art.picture))
    }

    func picture(of theme: OwnTheme) -> CGImage? { theme.art.flatMap { picture($0.picture) } }

    // MARK: Own themes

    /// Adds a theme or replaces the one with its id. A picture is given only when it is new.
    func save(_ theme: OwnTheme, picture: ThemePicture? = nil) throws {
        if let picture, let name = theme.art?.picture {
            try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            try picture.data.write(to: file(name), options: .atomic)
            loaded[name] = picture.image
        }
        if let index = own.firstIndex(where: { $0.id == theme.id }) {
            own[index] = theme
        } else {
            own.append(theme)
        }
        if current.theme.id == theme.id { current = sky(.own(theme)) }
    }

    /// Takes a theme off the list. Its picture stays until `tidy`, so that this can be undone.
    func remove(_ theme: OwnTheme) {
        own.removeAll { $0.id == theme.id }
        if current.theme.id == theme.id { use(.drawn(.himal)) }
    }

    func restore(_ theme: OwnTheme, at index: Int) { own.insert(theme, at: min(index, own.count)) }

    // MARK: Following the account

    func take(chosen id: String?) {
        chosen = id
        current = id.flatMap(theme).map(sky) ?? .himal
    }

    func replace(with themes: [OwnTheme]) {
        guard themes != own else { return }
        own = themes
        take(chosen: chosen)
    }

    /// Drops the rest. If one of them is in use, Himal takes its place.
    func keep(where isKept: (OwnTheme) -> Bool) {
        for theme in own where !isKept(theme) { remove(theme) }
    }

    func own(_ id: String, by owner: String) {
        guard let index = own.firstIndex(where: { $0.id == id }), own[index].owner != owner else { return }
        own[index].owner = owner
    }

    func disown() {
        own = own.map {
            var theme = $0
            theme.owner = nil
            return theme
        }
    }

    /// Width over height, if the picture is here.
    func aspect(of picture: String) -> Double? { self.picture(picture).map { Double($0.width) / Double($0.height) } }

    /// Keeps a picture from the account. Anything that is not a small picture is left out.
    func store(_ data: Data, as name: String) async {
        guard await Task.detached(operation: { ThemePicture.isAcceptable(data) }).value else { return }
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try? data.write(to: file(name), options: .atomic)
    }

    func file(_ name: String) async -> PictureFile? {
        guard let image = picture(name), let data = try? Data(contentsOf: file(name)) else { return nil }
        return PictureFile(data: data, width: image.width, height: image.height)
    }

    // MARK: Files

    /// Throws away the pictures that no theme uses.
    func tidy() {
        let used = Set(own.compactMap(\.art?.picture))
        loaded = loaded.filter { used.contains($0.key) }
        let files = (try? FileManager.default.contentsOfDirectory(at: folder, includingPropertiesForKeys: nil)) ?? []
        for file in files where !used.contains(file.lastPathComponent) { try? FileManager.default.removeItem(at: file) }
    }

    private func file(_ name: String) -> URL { folder.appending(path: name) }

    private func picture(_ name: String) -> CGImage? {
        if let image = loaded[name] { return image }
        guard let source = CGImageSourceCreateWithURL(file(name) as CFURL, nil) else { return nil }
        // Decoded once here, not again for every frame.
        let options = [kCGImageSourceShouldCacheImmediately: true] as CFDictionary
        let image = CGImageSourceCreateImageAtIndex(source, 0, options)
        loaded[name] = image
        return image
    }
}
