import Foundation

/// Everything the account holds at one moment, but for the pictures.
public struct Snapshot: Sendable {
    /// False once the account was deleted.
    public internal(set) var isAccount = false
    public internal(set) var settings: [String: Value] = [:]
    public internal(set) var themes: [String: Document] = [:]
    public internal(set) var time: ServerTime?
    /// Where to go on after a break, so that nothing is read twice.
    var token: String?

    public init() {}
}

/// The server's clock. Only it says which of two states is newer.
public struct ServerTime: Comparable, Sendable {
    private let text: String

    /// Such as 2026-12-22T12:29:32.9Z, with any number of digits after the point.
    public init(_ text: String) {
        let parts = text.dropLast(text.hasSuffix("Z") ? 1 : 0).split(separator: ".")
        let fraction = parts.count > 1 ? String(parts[1]) : ""
        self.text = (parts.first ?? "") + "." + fraction.padding(toLength: 9, withPad: "0", startingAt: 0)
    }

    public static func < (a: ServerTime, b: ServerTime) -> Bool { a.text < b.text }
}

/// Firestore's live connection, the way browsers use it: one request opens a channel, and the answer to a second one
/// never ends. The other way, gRPC, would need a package.
struct Listener {
    /// The settings and the account itself, then the themes.
    private enum Target { static let documents = 2, themes = 4 }
    /// The copy here no longer matches the server's.
    private struct Stale: Error {}

    let web: URLSession
    let channel: String
    let database: String
    let root: String
    let token: String

    private var snapshot = Snapshot()
    private var current: Set<Int> = []

    init(web: URLSession, channel: String, database: String, root: String, token: String, from last: Snapshot?) {
        (self.web, self.channel, self.database, self.root, self.token) = (web, channel, database, root, token)
        if let last { snapshot = last }
    }

    /// Ends only with an error.
    mutating func run(_ heard: (Snapshot) -> Void) async throws {
        while true {
            do {
                try await connect(heard)
            } catch is Stale {
                snapshot = Snapshot()
            }
        }
    }

    // MARK: The channel

    private struct Channel {
        let id: String
        let session: String
        var last = 0
    }

    private mutating func connect(_ heard: (Snapshot) -> Void) async throws {
        current = []
        var channel = try await open()
        defer { close(channel) }
        while true {
            // The server ends an answer now and then. The next one goes on from the last message.
            let before = channel.last
            var request = request(
                channel, ["RID": "rpc", "AID": String(channel.last), "CI": "0", "TYPE": "xmlhttp"])
            // The server says something every half minute or so. Longer silence means that the line is dead.
            request.timeoutInterval = 90
            let (bytes, response) = try await web.bytes(for: request)
            try Self.check(response)
            var chunks = Chunks()
            for try await byte in bytes {
                guard let chunk = chunks.add(byte) else { continue }
                for message in try JSONDecoder().decode([Message].self, from: chunk) {
                    channel.last = message.number
                    try take(message, heard)
                }
            }
            if channel.last == before { throw CloudError.unavailable }
        }
    }

    private func request(_ channel: Channel?, _ items: [String: String]) -> URLRequest {
        var items = items
        items["VER"] = "8"
        items["database"] = database
        items["zx"] = UUID().uuidString
        items["t"] = "1"
        if let channel { (items["SID"], items["gsessionid"]) = (channel.id, channel.session) }
        var request = URLRequest(url: URL(string: self.channel + "?" + Google.form(items))!)
        // Packed answers would wait until there is enough to pack.
        request.setValue("identity", forHTTPHeaderField: "Accept-Encoding")
        return request
    }

    private func open() async throws -> Channel {
        var body = [
            "headers": "Authorization:Bearer \(token)\r\nContent-Type:text/plain\r\n", "ofs": "0",
        ]
        let asks = try targets()
        body["count"] = String(asks.count)
        for (index, ask) in asks.enumerated() { body["req\(index)___data__"] = ask }
        var request = request(
            nil, ["RID": String(Int.random(in: 1...99_999)), "CVER": "22", "X-HTTP-Session-Id": "gsessionid"])
        request.httpMethod = "POST"
        request.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        request.httpBody = Data(Google.form(body).utf8)
        let (data, response) = try await web.data(for: request)
        let session = try Self.check(response).value(forHTTPHeaderField: "X-HTTP-Session-Id") ?? ""
        var chunks = Chunks()
        for byte in data {
            guard let chunk = chunks.add(byte) else { continue }
            for message in try JSONDecoder().decode([Message].self, from: chunk) {
                if case .opened(let id) = message.content { return Channel(id: id, session: session) }
            }
        }
        throw CloudError.unavailable
    }

    private func close(_ channel: Channel) {
        let (web, request) = (web, request(channel, ["RID": "0", "TYPE": "terminate"]))
        Task.detached { _ = try? await web.data(for: request) }
    }

    @discardableResult private static func check(_ response: URLResponse) throws -> HTTPURLResponse {
        guard let http = response as? HTTPURLResponse else { throw CloudError.unavailable }
        if http.statusCode == 401 { throw CloudError.tokenExpired }
        guard http.statusCode == 200 else { throw CloudError.unavailable }
        return http
    }

    // MARK: What to listen to

    private func targets() throws -> [String] {
        struct Ask: Encodable {
            struct Documents: Encodable { let documents: [String] }
            struct Query: Encodable {
                struct From: Encodable { let collectionId: String }
                struct Structured: Encodable { let from: [From] }
                let parent: String
                let structuredQuery: Structured
            }
            struct Target: Encodable {
                let targetId: Int
                var documents: Documents?
                var query: Query?
                var resumeToken: String?
            }
            let database: String
            let addTarget: Target
        }
        let from = snapshot.token
        let themes = Ask.Query(parent: root, structuredQuery: .init(from: [.init(collectionId: "themes")]))
        return try [
            Ask.Target(
                targetId: Target.documents, documents: .init(documents: [root, root + "/settings/shared"]),
                resumeToken: from),
            Ask.Target(targetId: Target.themes, query: themes, resumeToken: from),
        ].map { String(decoding: try JSONEncoder().encode(Ask(database: database, addTarget: $0)), as: UTF8.self) }
    }

    // MARK: What it says

    private mutating func take(_ message: Message, _ heard: (Snapshot) -> Void) throws {
        guard case .answers(let answers) = message.content else {
            if case .closed = message.content { throw CloudError.unavailable }
            return
        }
        for answer in answers {
            if let code = answer.error?.code { throw Self.problem(code) }
            if let document = answer.documentChange?.document { set(document.name, document.fields ?? [:]) }
            if let gone = answer.documentDelete ?? answer.documentRemove { set(gone.document, nil) }
            if let filter = answer.filter {
                let count =
                    filter.targetId == Target.themes
                    ? snapshot.themes.count : (snapshot.isAccount ? 1 : 0) + (snapshot.settings.isEmpty ? 0 : 1)
                if filter.count ?? 0 != count { throw Stale() }
            }
            if let change = answer.targetChange { try take(change, heard) }
        }
    }

    private mutating func take(_ change: Answer.TargetChange, _ heard: (Snapshot) -> Void) throws {
        switch change.targetChangeType {
        case "REMOVE": throw Self.problem(change.cause?.code ?? 14)
        case "RESET": throw Stale()
        case "CURRENT": current.formUnion(change.targetIds ?? [])
        default: break
        }
        // A time for all targets at once closes a set of changes that belong together.
        guard change.targetIds?.isEmpty ?? true, let time = change.readTime, current.count == 2 else { return }
        snapshot.time = ServerTime(time)
        if let token = change.resumeToken { snapshot.token = token }
        heard(snapshot)
    }

    private mutating func set(_ name: String, _ fields: [String: Value]?) {
        guard name.hasPrefix(root) else { return }
        let path = name.dropFirst(root.count)
        if path.isEmpty {
            snapshot.isAccount = fields != nil
        } else if path == "/settings/shared" {
            snapshot.settings = fields ?? [:]
        } else if path.hasPrefix("/themes/") {
            let id = String(path.dropFirst("/themes/".count))
            snapshot.themes[id] = fields.map { Document(id: id, fields: $0) }
        }
    }

    /// From the codes of gRPC or HTTP.
    private static func problem(_ code: Int) -> CloudError {
        switch code {
        case 16, 401: .tokenExpired
        case 7, 403: .refused
        default: .unavailable
        }
    }
}

/// Cuts the stream into its parts. Each is led by its length, counted the way JavaScript counts letters.
struct Chunks {
    private var length = 0
    private var left = 0
    private var bytes = Data()

    mutating func add(_ byte: UInt8) -> Data? {
        guard left > 0 else {
            if (0x30...0x39).contains(byte) {
                length = min(length * 10 + Int(byte - 0x30), 100_000_000)
            } else if byte == 0x0A {
                (left, length) = (length, 0)
            }
            return nil
        }
        bytes.append(byte)
        // Every part ends with a bracket or a new line, so the last letter is always one byte.
        if byte & 0xC0 != 0x80 { left -= byte >= 0xF0 ? 2 : 1 }
        guard left <= 0 else { return nil }
        left = 0
        defer { bytes = Data() }
        return bytes
    }
}

/// `[3, [{…}]]`, `[4, ["noop"]]` or `[0, ["c", "the channel's id", …]]`
struct Message: Decodable {
    enum Content {
        case answers([Answer])
        case opened(String)
        case closed
        case nothing
    }

    let number: Int
    let content: Content

    init(from decoder: any Decoder) throws {
        var box = try decoder.unkeyedContainer()
        number = try box.decode(Int.self)
        var inner = try box.nestedUnkeyedContainer()
        guard let word = try? inner.decode(String.self) else {
            var answers: [Answer] = []
            while !inner.isAtEnd { answers.append(try inner.decode(Answer.self)) }
            content = .answers(answers)
            return
        }
        content =
            switch word {
            case "c": .opened(try inner.decode(String.self))
            case "stop", "close": .closed
            default: .nothing
            }
    }
}

struct Answer: Decodable {
    struct Problem: Decodable { let code: Int? }
    struct TargetChange: Decodable {
        let targetChangeType: String?
        let targetIds: [Int]?
        let cause: Problem?
        let resumeToken: String?
        let readTime: String?
    }
    struct Changed: Decodable {
        struct Stored: Decodable {
            let name: String
            let fields: [String: Value]?
        }
        let document: Stored?
    }
    struct Gone: Decodable { let document: String }
    struct Filter: Decodable {
        let targetId: Int
        let count: Int?
    }

    let targetChange: TargetChange?
    let documentChange: Changed?
    let documentDelete: Gone?
    let documentRemove: Gone?
    let filter: Filter?
    let error: Problem?
}
