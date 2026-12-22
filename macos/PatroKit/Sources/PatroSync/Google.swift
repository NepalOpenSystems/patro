import CryptoKit
import Foundation

/// One try at signing in with Google in the browser, as RFC 8252 and RFC 7636 (PKCE) describe. Apps have no secret, so
/// the verifier proves that the app which asked is the one that gets the answer.
public struct Google: Sendable {
    /// Google names the app's own address after its client, back to front.
    public static let scheme = "com.googleusercontent.apps.579830819815-jiuvlbl4oqdqfj2nf3fc85lv20jo7eli"
    private static let client = "579830819815-jiuvlbl4oqdqfj2nf3fc85lv20jo7eli.apps.googleusercontent.com"
    private static let redirect = scheme + ":/oauth2redirect"

    let verifier = Self.random()
    let state = Self.random()

    public init() {}

    private static func random() -> String {
        // A new key is random bytes from the system.
        SymmetricKey(size: .bits256).withUnsafeBytes { base64url(Data($0)) }
    }

    private static func base64url(_ data: Data) -> String {
        data.base64EncodedString().replacing("+", with: "-").replacing("/", with: "_").replacing("=", with: "")
    }

    var challenge: String { Self.base64url(Data(SHA256.hash(data: Data(verifier.utf8)))) }

    /// The page to open. `email` picks the account when it has to be a certain one.
    public func page(language: String, email: String? = nil) -> URL {
        var items = [
            "client_id": Self.client, "redirect_uri": Self.redirect, "response_type": "code",
            "scope": "openid email", "state": state, "code_challenge": challenge, "code_challenge_method": "S256",
            "hl": language,
        ]
        if let email { items["login_hint"] = email } else { items["prompt"] = "select_account" }
        return URL(string: "https://accounts.google.com/o/oauth2/v2/auth?" + Self.form(items))!
    }

    /// The code in the address that the browser came back with. Nil if the person said no.
    func code(in answer: URL) throws(CloudError) -> String? {
        let items = URLComponents(url: answer, resolvingAgainstBaseURL: false)?.queryItems ?? []
        func value(_ name: String) -> String? { items.first { $0.name == name }?.value }
        guard value("state") == state else { throw .refused }
        if value("error") == "access_denied" { return nil }
        guard let code = value("code") else { throw .refused }
        return code
    }

    /// Trades the answer for a token that says who signed in. Nil if the person said no.
    public func token(from answer: URL) async throws(CloudError) -> GoogleToken? {
        guard let code = try code(in: answer) else { return nil }
        var request = URLRequest(url: URL(string: "https://oauth2.googleapis.com/token")!)
        request.httpMethod = "POST"
        request.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        request.httpBody = Data(
            Self.form([
                "client_id": Self.client, "code": code, "code_verifier": verifier, "grant_type": "authorization_code",
                "redirect_uri": Self.redirect,
            ]).utf8)
        let web = URLSession(configuration: .ephemeral)
        defer { web.finishTasksAndInvalidate() }
        guard let (data, response) = try? await web.data(for: request), let http = response as? HTTPURLResponse else {
            throw .unavailable
        }
        struct Answer: Decodable {
            let token: String
            private enum CodingKeys: String, CodingKey { case token = "id_token" }
        }
        guard http.statusCode == 200, let answer = try? JSONDecoder().decode(Answer.self, from: data) else {
            throw http.statusCode >= 500 ? .unavailable : .refused
        }
        return GoogleToken(answer.token)
    }

    static func form(_ items: [String: String]) -> String {
        let plain = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-._~")
        return items.sorted { $0.key < $1.key }
            .map { $0.key + "=" + ($0.value.addingPercentEncoding(withAllowedCharacters: plain) ?? "") }
            .joined(separator: "&")
    }
}

/// Says who signed in with Google. Firebase checks its signature.
public struct GoogleToken: Hashable, Sendable {
    let text: String

    public init(_ text: String) { self.text = text }

    /// Only for telling the person something: nobody has checked it here.
    public var email: String? {
        struct Claims: Decodable { let email: String? }
        let parts = text.split(separator: ".")
        guard parts.count == 3 else { return nil }
        var body = parts[1].replacing("-", with: "+").replacing("_", with: "/")
        while body.count % 4 != 0 { body += "=" }
        return Data(base64Encoded: String(body))
            .flatMap { try? JSONDecoder().decode(Claims.self, from: $0) }?.email
    }
}
