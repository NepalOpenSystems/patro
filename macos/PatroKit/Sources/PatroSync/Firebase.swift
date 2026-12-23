import Foundation

/// Firebase over plain HTTPS. `firebase/CONTRACT.md` describes the data.
public struct Firebase: Cloud {
    private let project: String
    private let key: String
    private let accounts: String
    private let tokens: String
    private let store: String
    private let channel: String
    private let web: URLSession

    /// The key only names the project. The rules on the server guard the data.
    public static let patro = Firebase(project: "patro-7481f", key: "AIzaSyCqw8Oqw8hXIWaltWYvT6tlXFmq0_vTy60")

    /// `emulator` is a computer that runs the Firebase emulators, such as 127.0.0.1.
    public init(project: String, key: String, emulator: String? = nil) {
        self.project = project
        self.key = key
        let auth = emulator.map { "http://\($0):9099/" } ?? "https://"
        accounts = auth + "identitytoolkit.googleapis.com/v1/accounts:"
        tokens = auth + "securetoken.googleapis.com/v1/token"
        let documents = emulator.map { "http://\($0):8080" } ?? "https://firestore.googleapis.com"
        store = documents + "/v1/"
        channel = documents + "/google.firestore.v1.Firestore/Listen/channel"
        // Leaves no cookies or answers on the disk.
        let configuration = URLSessionConfiguration.ephemeral
        configuration.timeoutIntervalForRequest = 30
        configuration.httpCookieStorage = nil
        configuration.urlCache = nil
        web = URLSession(configuration: configuration)
    }

    // MARK: Signing in

    private struct SignedIn: Decodable {
        let localId: String
        let email: String?
        let idToken: String
        let refreshToken: String
        let expiresIn: String
    }

    public func signUp(email: String, password: String) async throws(CloudError) -> Session {
        try await enter("signUp", email, password)
    }

    public func signIn(email: String, password: String) async throws(CloudError) -> Session {
        try await enter("signInWithPassword", email, password)
    }

    public func signIn(google: GoogleToken, linking session: Session?) async throws(CloudError) -> Session {
        struct Body: Encodable {
            let postBody: String
            let idToken: String?
            // Asked for, but unused without a web page.
            var requestUri = "http://localhost"
            var returnSecureToken = true
        }
        struct Answer: Decodable {
            let localId: String?
            let email: String?
            let idToken: String?
            let refreshToken: String?
            let expiresIn: String?
            let needConfirmation: Bool?
        }
        let body = Body(
            postBody: Google.form(["id_token": google.text, "providerId": "google.com"]), idToken: session?.token)
        let answer: Answer = try await account("signInWithIdp", body)
        if answer.needConfirmation == true { throw .needsPassword(email: answer.email ?? google.email ?? "") }
        guard let uid = answer.localId, let token = answer.idToken, let refresh = answer.refreshToken else {
            throw .refused
        }
        var session = Session(uid: uid, email: answer.email ?? google.email ?? "", refresh: refresh)
        session.token = token
        session.expires = Self.expiry(answer.expiresIn ?? "")
        return session
    }

    private func enter(_ call: String, _ email: String, _ password: String) async throws(CloudError) -> Session {
        struct Body: Encodable {
            let email: String
            let password: String
            var returnSecureToken = true
        }
        let answer: SignedIn = try await account(call, Body(email: email, password: password))
        var session = Session(uid: answer.localId, email: answer.email ?? email, refresh: answer.refreshToken)
        session.token = answer.idToken
        session.expires = Self.expiry(answer.expiresIn)
        return session
    }

    /// A little early, so that a token never runs out on its way.
    private static func expiry(_ seconds: String) -> Date {
        Date(timeIntervalSinceNow: (Double(seconds) ?? 3600) - 120)
    }

    public func renew(_ session: Session) async throws(CloudError) -> Session {
        struct Renewed: Decodable {
            let token: String
            let refresh: String
            let seconds: String

            private enum CodingKeys: String, CodingKey {
                case token = "id_token"
                case refresh = "refresh_token"
                case seconds = "expires_in"
            }
        }
        let body = ["grant_type": "refresh_token", "refresh_token": session.refresh]
        let answer: Renewed = try await send(tokens, query: key, body: body)
        var session = session
        session.refresh = answer.refresh
        session.token = answer.token
        session.expires = Self.expiry(answer.seconds)
        return session
    }

    private struct Ignored: Decodable {}

    public func sendReset(email: String, locale: String) async throws(CloudError) {
        let body = ["requestType": "PASSWORD_RESET", "email": email]
        do {
            let _: Ignored = try await account("sendOobCode", body, locale: locale)
        } catch .wrongPassword {
            // Does not tell whether someone has an account.
        }
    }

    public func sendConfirmation(_ session: Session, locale: String) async throws(CloudError) {
        let body = ["requestType": "VERIFY_EMAIL", "idToken": session.token]
        let _: Ignored = try await account("sendOobCode", body, locale: locale)
    }

    public func deleteUser(_ session: Session) async throws(CloudError) {
        let _: Ignored = try await account("delete", ["idToken": session.token])
    }

    private func account<Answer: Decodable>(
        _ call: String, _ body: some Encodable, locale: String? = nil
    ) async throws(CloudError) -> Answer {
        try await send(
            accounts + call, query: key, body: body, headers: locale.map { ["X-Firebase-Locale": $0] } ?? [:])
    }

    // MARK: Documents

    private func root(_ session: Session) -> String {
        "projects/\(project)/databases/(default)/documents/users/\(session.uid)"
    }

    private func name(_ path: String, _ session: Session) -> String {
        root(session) + (path.isEmpty ? "" : "/" + path)
    }

    private struct Stored: Decodable {
        let name: String
        let fields: [String: Value]?

        var document: Document {
            Document(id: String(name.split(separator: "/").last ?? ""), fields: fields ?? [:])
        }
    }

    public func read(_ path: String, _ session: Session) async throws(CloudError) -> Document? {
        do {
            let stored: Stored = try await send(
                store + name(path, session), headers: ["Authorization": "Bearer " + session.token])
            return stored.document
        } catch .missing {
            return nil
        }
    }

    public func list(_ path: String, _ session: Session) async throws(CloudError) -> [Document] {
        struct Page: Decodable {
            let documents: [Stored]?
            let nextPageToken: String?
        }
        var found: [Document] = []
        var next: String?
        repeat {
            let page: Page = try await send(
                store + name(path, session), items: ["pageSize": "100", "pageToken": next],
                headers: ["Authorization": "Bearer " + session.token])
            found += page.documents?.map(\.document) ?? []
            next = page.nextPageToken
        } while next != nil
        return found
    }

    public func commit(_ writes: [Write], _ session: Session) async throws(CloudError) -> ServerTime? {
        struct Body: Encodable { let writes: [WireWrite] }
        struct Done: Decodable { let commitTime: String? }
        let body = Body(writes: writes.map { WireWrite($0, name: name($0.path, session)) })
        let done: Done = try await send(
            store + "projects/\(project)/databases/(default)/documents:commit", body: body,
            headers: ["Authorization": "Bearer " + session.token])
        return done.commitTime.map(ServerTime.init)
    }

    public func listen(_ session: Session, from last: Snapshot?) -> AsyncThrowingStream<Snapshot, any Error> {
        let listener = Listener(
            web: web, channel: channel, database: "projects/\(project)/databases/(default)", root: root(session),
            token: session.token, from: last)
        // Each holds everything, so only the newest counts.
        return AsyncThrowingStream(bufferingPolicy: .bufferingNewest(1)) { heard in
            let task = Task {
                var listener = listener
                do {
                    try await listener.run { heard.yield($0) }
                } catch {
                    heard.finish(throwing: error as? CloudError ?? .unavailable)
                }
            }
            heard.onTermination = { _ in task.cancel() }
        }
    }

    // MARK: The wire

    private struct NoBody: Encodable {}

    private func send<Answer: Decodable>(
        _ address: String, query key: String? = nil, items: [String: String?] = [:], headers: [String: String] = [:]
    ) async throws(CloudError) -> Answer {
        try await send(address, query: key, items: items, body: NoBody?.none, headers: headers)
    }

    private func answer(to request: URLRequest) async throws(CloudError) -> (Data, HTTPURLResponse) {
        // A connection kept from before may close just as it is used again. Everything sent to the store can be sent
        // twice. A sign-up cannot.
        let tries = request.url?.absoluteString.hasPrefix(store) == true ? 2 : 1
        for attempt in 1...tries {
            do {
                let (data, response) = try await web.data(for: request)
                if let http = response as? HTTPURLResponse { return (data, http) }
            } catch {
                if attempt < tries, (error as? URLError)?.code == .networkConnectionLost { continue }
            }
            break
        }
        throw .unavailable
    }

    private func send<Answer: Decodable>(
        _ address: String, query key: String? = nil, items: [String: String?] = [:], body: (some Encodable)?,
        headers: [String: String] = [:]
    ) async throws(CloudError) -> Answer {
        guard var url = URL(string: address) else { throw .refused }
        var query = items.compactMap { name, value in value.map { URLQueryItem(name: name, value: $0) } }
        if let key { query.append(URLQueryItem(name: "key", value: key)) }
        if !query.isEmpty { url.append(queryItems: query) }
        var request = URLRequest(url: url)
        for (name, value) in headers { request.setValue(value, forHTTPHeaderField: name) }
        if let body {
            request.httpMethod = "POST"
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            guard let data = try? JSONEncoder().encode(body) else { throw .refused }
            request.httpBody = data
        }
        let (data, http) = try await answer(to: request)
        guard http.statusCode == 200 else { throw Self.problem(http.statusCode, data) }
        guard let answer = try? JSONDecoder().decode(Answer.self, from: data) else { throw .unavailable }
        return answer
    }

    static func problem(_ status: Int, _ data: Data) -> CloudError {
        struct Failure: Decodable {
            struct Detail: Decodable { let message: String? }
            let error: Detail
        }
        let message = (try? JSONDecoder().decode(Failure.self, from: data))?.error.message ?? ""
        // Some messages go on after the code, as in "WEAK_PASSWORD : Password should be…".
        switch message.prefix(while: { $0.isUppercase || $0 == "_" }) {
        case "INVALID_LOGIN_CREDENTIALS", "INVALID_PASSWORD", "EMAIL_NOT_FOUND", "MISSING_PASSWORD":
            return .wrongPassword
        case "EMAIL_EXISTS", "FEDERATED_USER_ID_ALREADY_LINKED": return .emailTaken
        case "INVALID_EMAIL", "MISSING_EMAIL": return .badEmail
        case "WEAK_PASSWORD", "PASSWORD_DOES_NOT_MEET_REQUIREMENTS": return .weakPassword
        case "TOO_MANY_ATTEMPTS_TRY_LATER", "RESET_PASSWORD_EXCEED_LIMIT": return .tooManyTries
        case "USER_NOT_FOUND": return .accountGone
        case "TOKEN_EXPIRED", "INVALID_REFRESH_TOKEN", "INVALID_ID_TOKEN", "USER_DISABLED",
            "CREDENTIAL_TOO_OLD_LOGIN_AGAIN":
            return .sessionEnded
        default: break
        }
        return switch status {
        case 401: .tokenExpired
        case 404: .missing
        case 429, 500...: .unavailable
        default: .refused
        }
    }
}

/// A write as Firestore spells it.
private struct WireWrite: Encodable {
    struct Update: Encodable {
        let name: String
        let fields: [String: Value]
    }
    struct Mask: Encodable { let fieldPaths: [String] }
    struct Transform: Encodable {
        let fieldPath: String
        var setToServerValue: String?
        var appendMissingElements: Items?
        var removeAllFromArray: Items?
    }
    struct Items: Encodable { let values: [Value] }
    struct Condition: Encodable { let exists: Bool }

    var update: Update?
    var delete: String?
    var updateMask: Mask?
    var updateTransforms: [Transform]?
    var currentDocument: Condition?

    init(_ write: Write, name: String) {
        if write.kind == .delete {
            delete = name
            return
        }
        update = Update(name: name, fields: write.fields)
        updateMask = write.mask.map(Mask.init)
        updateTransforms =
            write.stamps.map { Transform(fieldPath: $0, setToServerValue: "REQUEST_TIME") }
            + write.lists.map { field, change in
                switch change {
                case .append(let ids):
                    Transform(fieldPath: field, appendMissingElements: Items(values: ids.map(Value.string)))
                case .remove(let ids):
                    Transform(fieldPath: field, removeAllFromArray: Items(values: ids.map(Value.string)))
                }
            }
        currentDocument =
            switch write.kind {
            case .create: Condition(exists: false)
            case .update: Condition(exists: true)
            case .set, .delete: nil
            }
    }
}
