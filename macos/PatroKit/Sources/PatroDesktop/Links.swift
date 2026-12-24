import Foundation

/// The project's pages on GitHub.
enum Links {
    static let source = page("")
    static let issues = page("issues")
    static let contributing = page("blob/main/CONTRIBUTING.md")

    /// Where an invited friend lands. It must match `core/invite.json`.
    // swift-format-ignore: NeverForceUnwrap
    static let invite = URL(string: "https://github.com/NepalOpenSystems/patro")!

    static let wrongDate = newIssue("A date, tithi or holiday is wrong")

    /// Opens a new issue with the place filled in. Nothing is sent until the person sends it.
    static func ask(forPlace name: String) -> URL? {
        let name = name.trimmingCharacters(in: .whitespacesAndNewlines).prefix(60)
        guard !name.isEmpty else { return nil }
        return newIssue("Add a place: \(name)")
    }

    private static func newIssue(_ title: String) -> URL {
        page("issues/new").appending(queryItems: [URLQueryItem(name: "title", value: title)])
    }

    private static func page(_ path: String) -> URL {
        // swift-format-ignore: NeverForceUnwrap
        URL(string: "https://github.com/NepalOpenSystems/patro/" + path)!
    }
}
