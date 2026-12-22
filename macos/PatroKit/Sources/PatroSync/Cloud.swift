import Foundation

/// Someone signed in. Only this is kept, and only in the keychain.
public struct Session: Codable, Hashable, Sendable {
    public let uid: String
    public let email: String
    public var refresh: String
    /// Lasts an hour, so it is never kept.
    public var token = ""
    public var expires = Date.distantPast

    private enum CodingKeys: CodingKey { case uid, email, refresh }

    public init(uid: String, email: String, refresh: String) {
        self.uid = uid
        self.email = email
        self.refresh = refresh
    }
}

public enum CloudError: Error, Hashable, Sendable {
    /// No answer, or the server is busy. The same call may work later.
    case unavailable
    /// The server will never take this.
    case refused
    case missing
    case tokenExpired
    /// The person has to sign in again.
    case sessionEnded
    /// The account was deleted.
    case accountGone

    case wrongPassword
    case emailTaken
    /// The address has an account with a password. Signing in with that links Google to it.
    case needsPassword(email: String)
    /// Another Google account than the one that is signed in.
    case otherAccount
    case badEmail
    case weakPassword
    case tooManyTries
}

/// The account server, and nothing about the app. The Firebase SDK can take this place once the app has a team to
/// sign it.
public protocol Cloud: Sendable {
    func signUp(email: String, password: String) async throws(CloudError) -> Session
    func signIn(email: String, password: String) async throws(CloudError) -> Session
    /// `linking` adds Google to the account that is signed in.
    func signIn(google: GoogleToken, linking session: Session?) async throws(CloudError) -> Session
    func renew(_ session: Session) async throws(CloudError) -> Session
    func sendReset(email: String, locale: String) async throws(CloudError)
    func sendConfirmation(_ session: Session, locale: String) async throws(CloudError)
    func deleteUser(_ session: Session) async throws(CloudError)

    /// Paths are below the person's own document. Nil when there is no such document.
    func read(_ path: String, _ session: Session) async throws(CloudError) -> Document?
    func list(_ path: String, _ session: Session) async throws(CloudError) -> [Document]
    /// Says when the server took them.
    @discardableResult func commit(_ writes: [Write], _ session: Session) async throws(CloudError) -> ServerTime?
    /// What the account holds now, and again after every change, until it ends with an error. `last` is where an
    /// earlier one stopped.
    func listen(_ session: Session, from last: Snapshot?) -> AsyncThrowingStream<Snapshot, any Error>
}
