import Foundation
import PatroCalendar

/// Keeps the changes made here since the last sync and takes everything else from the account.
///
/// `base` is what this Mac had when it last agreed with the account. Whatever differs from it was changed here.
public enum Merge {
    public typealias Settings = [String: Value]

    /// The first time, `base` is nil: what the account has wins, and only what it lacks stays.
    public static func settings(local: Settings, base: Settings?, remote: Settings) -> Settings {
        var merged = local
        for field in Set(local.keys).union(base?.keys ?? [:].keys).union(remote.keys) {
            if field == places {
                merged[field] = list(local[field]?.strings, base?[field]?.strings, remote[field]?.strings)
                    .map(Value.strings)
            } else if let base {
                if local[field] == base[field] { merged[field] = remote[field] }
            } else if let value = remote[field] {
                merged[field] = value
            }
        }
        return merged
    }

    public static let places = "places"
    /// The account refuses a longer list.
    public static let mostPlaces = 30

    /// What either side added stays, and what either side removed goes.
    static func list(_ local: [String]?, _ base: [String]?, _ remote: [String]?) -> [String]? {
        if local == base { return remote }
        if remote == base { return local }
        guard let local, let remote else { return local ?? remote }
        let base = base ?? []
        let kept = remote.filter { local.contains($0) || !base.contains($0) }
        return Array((kept + local.filter { !remote.contains($0) && !base.contains($0) }).prefix(mostPlaces))
    }

    /// Nil when only the whole list says it, such as a new order.
    public static func listChange(from base: [String]?, to local: [String]?) -> ListChange? {
        guard let base, let local else { return nil }
        if local.starts(with: base) { return .append(Array(local.dropFirst(base.count))) }
        if local == base.filter(local.contains) { return .remove(base.filter { !local.contains($0) }) }
        return nil
    }

    /// What to send so that the account agrees. A nil value removes the field.
    public static func changes(from base: Settings, to local: Settings) -> [String: Value?] {
        var changes: [String: Value?] = [:]
        for field in Set(base.keys).union(local.keys) where base[field] != local[field] {
            changes.updateValue(local[field], forKey: field)
        }
        return changes
    }

    /// The person's order, then the themes that are new here.
    public static func themes(local: [OwnTheme], base: [String: OwnTheme], remote: [OwnTheme]) -> [OwnTheme] {
        let found = Dictionary(remote.map { ($0.id, $0) }) { first, _ in first }
        let kept = local.compactMap { theme -> OwnTheme? in
            switch (base[theme.id], found[theme.id]) {
            case (let base?, let remote?): self.theme(local: theme, base: base, remote: remote)
            case (nil, let remote?): remote
            // Deleted on another device.
            case (_?, nil): nil
            case (nil, nil): theme
            }
        }
        let ids = Set(local.map(\.id))
        // One the account still has and this Mac once had was deleted here.
        return kept + remote.filter { !ids.contains($0.id) && base[$0.id] == nil }
    }

    static func theme(local: OwnTheme, base: OwnTheme, remote: OwnTheme) -> OwnTheme {
        func pick<T: Equatable>(_ field: (OwnTheme) -> T) -> T {
            field(local) == field(base) ? field(remote) : field(local)
        }
        var merged = remote
        merged.name = pick(\.name)
        merged.hue = pick(\.hue)
        merged.showsSkyline = pick(\.showsSkyline)
        // A picture changed here brings its place along. A picture only moved here keeps the account's file.
        if local.art?.picture != base.art?.picture {
            merged.art = local.art
        } else if local.art != base.art, let art = local.art, let file = remote.art {
            merged.art = art
            merged.art?.picture = file.picture
            merged.art?.aspect = file.aspect
            merged.art?.settle()
        }
        return merged
    }
}

/// Themes as the account stores them.
extension OwnTheme {
    public static func path(_ id: String) -> String { "themes/" + id }
    public static func picturePath(_ id: String) -> String { "pictures/" + id }

    /// Nil when the document is not a theme. The picture's shape is not known until its file is here.
    public init?(_ document: Document) {
        guard let name = document.fields["name"]?.string, let hue = document.fields["hue"]?.number,
            let skyline = document.fields["skyline"]?.bool
        else { return nil }
        self.init(id: document.id, name: name, hue: hue, showsSkyline: skyline)
        guard let version = document.fields["pictureVersion"]?.string, Self.isFileName(version),
            let place = document.fields["placement"]?.map, let x = place["x"]?.number, let y = place["y"]?.number,
            let width = place["width"]?.number
        else { return }
        art = ThemeArt(
            picture: version, aspect: 1, x: x, y: y, width: width, isInFront: place["inFront"]?.bool ?? true,
            isSoft: place["softEdges"]?.bool ?? false)
    }

    /// The version becomes the name of a file, so it must not lead anywhere else.
    static func isFileName(_ text: String) -> Bool { text.wholeMatch(of: /[A-Za-z0-9_-]{8,40}/) != nil }

    var fields: [String: Value] {
        var fields: [String: Value] = [
            "name": .string(name), "hue": .int(Int(hue.rounded()) % 360), "skyline": .bool(showsSkyline),
        ]
        if let art {
            fields["pictureVersion"] = .string(art.picture)
            fields["placement"] = .map([
                "x": .double(art.x), "y": .double(art.y), "width": .double(art.width), "inFront": .bool(art.isInFront),
                "softEdges": .bool(art.isSoft),
            ])
        }
        return fields
    }

    /// Whether the account would hold the same for both.
    public func isStoredLike(_ other: OwnTheme) -> Bool { fields == other.fields }

    /// The writes that bring the account from `base` to this theme. `picture` is sent only when it is new.
    public func writes(from base: OwnTheme?, picture: PictureFile?) -> [Write] {
        var writes: [Write] = []
        if let base {
            let changes = Merge.changes(from: base.fields, to: fields)
            if !changes.isEmpty { writes.append(.update(Self.path(id), changes)) }
            if art == nil, base.art != nil { writes.append(.delete(Self.picturePath(id))) }
        } else {
            var fields = fields
            fields["visibility"] = .string("private")
            writes.append(.create(Self.path(id), fields, stamps: ["createdAt", "updatedAt"]))
        }
        if let art, art.picture != base?.art?.picture, let picture {
            writes.append(.replace(Self.picturePath(id), picture.fields(version: art.picture)))
        }
        return writes
    }
}

/// A picture as it is stored.
public struct PictureFile: Sendable {
    public let data: Data
    public let width: Int
    public let height: Int

    public init(data: Data, width: Int, height: Int) {
        self.data = data
        self.width = width
        self.height = height
    }

    func fields(version: String) -> [String: Value] {
        [
            "version": .string(version), "type": .string(data.first == 0x89 ? "image/png" : "image/jpeg"),
            "width": .int(width), "height": .int(height), "data": .bytes(data),
        ]
    }
}
