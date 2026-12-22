import Foundation
import Security

/// Where the session is kept.
public protocol SessionStore: Sendable {
    func load() -> Session?
    func save(_ session: Session) throws
    func remove()
}

/// The person's login keychain. The newer keychain needs a team to sign the app.
public struct Keychain: SessionStore {
    private let service: String

    public init(service: String = "io.github.nepalopensystems.patro.account") { self.service = service }

    private var query: [CFString: Any] {
        [kSecClass: kSecClassGenericPassword, kSecAttrService: service, kSecAttrAccount: "session"]
    }

    public func load() -> Session? {
        var found: CFTypeRef?
        let query = query.merging([kSecReturnData: true, kSecMatchLimit: kSecMatchLimitOne]) { $1 }
        guard SecItemCopyMatching(query as CFDictionary, &found) == errSecSuccess, let data = found as? Data else {
            return nil
        }
        return try? JSONDecoder().decode(Session.self, from: data)
    }

    public func save(_ session: Session) throws {
        let value: [CFString: Any] = [kSecValueData: try JSONEncoder().encode(session)]
        var status = SecItemUpdate(query as CFDictionary, value as CFDictionary)
        if status == errSecItemNotFound {
            let item = query.merging(value) { $1 }.merging([kSecAttrLabel: "Patro"]) { $1 }
            status = SecItemAdd(item as CFDictionary, nil)
        }
        guard status == errSecSuccess else { throw NSError(domain: NSOSStatusErrorDomain, code: Int(status)) }
    }

    public func remove() { SecItemDelete(query as CFDictionary) }
}
