import Foundation
import Observation
import PatroCalendar
import PatroSync

/// The person's account. What is on this Mac is what the app shows; the account holds a copy of it for their other
/// devices. `firebase/CONTRACT.md` says how.
@MainActor @Observable
public final class Account {
    /// What this Mac and the account last agreed on. Whatever differs from it still has to be sent.
    private struct Agreed: Codable, Equatable {
        let uid: String
        /// Nil until the first merge is done.
        var settings: Merge.Settings?
        var themes: [String: OwnTheme] = [:]
        /// Themes the server would not take. They wait here until they change.
        var refused: [String: OwnTheme] = [:]
    }

    private(set) var email: String?
    /// The last try did not get through. It is tried again by itself.
    private(set) var isWaiting = false
    /// The session ended by itself, such as after a new password.
    private(set) var mustSignInAgain = false

    /// How the person signed in, which is how they confirm a deletion.
    private(set) var usesGoogle = false

    var isSignedIn: Bool { email != nil }

    @ObservationIgnored private let preferences: Preferences
    @ObservationIgnored private let cloud: any Cloud
    @ObservationIgnored private let sessions: any SessionStore
    @ObservationIgnored private let defaults: UserDefaults
    /// Waits for the password of the account it belongs to.
    @ObservationIgnored private var unlinked: (email: String, token: GoogleToken)?
    @ObservationIgnored private var session: Session?
    @ObservationIgnored private var agreed: Agreed? {
        didSet { defaults.set(try? JSONEncoder().encode(agreed), forKey: "accountAgreed") }
    }
    @ObservationIgnored private var watch: Task<Void, Never>?
    @ObservationIgnored private var next: Task<Void, Never>?
    @ObservationIgnored private var running: Task<Void, Never>?
    @ObservationIgnored private var keychainWork: Task<Void, Never>?
    @ObservationIgnored private var listening: Task<Void, Never>?
    @ObservationIgnored private var isLive = false
    /// What was heard last could not be taken in, such as when its picture did not arrive.
    @ObservationIgnored private var mustRead = false
    /// Where the last connection stopped.
    @ObservationIgnored private var heard: Snapshot?
    /// When the server last took a change from here. Anything older does not have it yet.
    @ObservationIgnored private var lastSent: ServerTime?
    @ObservationIgnored private var lastRead = Date.distantPast
    @ObservationIgnored private var failures = 0

    private var themes: Themes { preferences.themes }

    init(
        preferences: Preferences, cloud: any Cloud = Firebase.patro, sessions: any SessionStore = Keychain(),
        store: UserDefaults = .standard
    ) {
        self.preferences = preferences
        self.cloud = cloud
        self.sessions = sessions
        defaults = store
        agreed = store.data(forKey: "accountAgreed").flatMap { try? JSONDecoder().decode(Agreed.self, from: $0) }
        // Known without the keychain, so that Settings never shows the wrong card first.
        email = store.string(forKey: "accountEmail")
        usesGoogle = store.bool(forKey: "accountGoogle")
        mustSignInAgain = store.bool(forKey: "accountEnded")
    }

    /// Takes up the session of the last run.
    func resume() async {
        guard email != nil, session == nil else { return }
        let sessions = sessions
        // The keychain may wait for the person.
        guard let kept = await Task.detached(operation: { sessions.load() }).value else { return endSession() }
        session = kept
        if defaults.bool(forKey: "accountDeleting") {
            try? await finishDeleting()
        } else {
            follow()
        }
    }

    // MARK: Signing in and out

    func signUp(email: String, password: String) async throws(CloudError) {
        let session: Session
        do {
            session = try await cloud.signUp(email: email, password: password)
        } catch .emailTaken {
            // They may have an account already, or the last try was cut short after making one.
            do {
                session = try await cloud.signIn(email: email, password: password)
            } catch .wrongPassword {
                throw .emailTaken
            }
            return try await enter(session)
        }
        try await enter(session)
        // Asked for once. Nobody is locked out for not confirming.
        try? await cloud.sendConfirmation(session, locale: preferences.language.rawValue)
    }

    func signIn(email: String, password: String) async throws(CloudError) {
        let session = try await cloud.signIn(email: email, password: password)
        if let unlinked, unlinked.email.lowercased() == session.email.lowercased() {
            // If this fails, the password still works.
            _ = try? await cloud.signIn(google: unlinked.token, linking: session)
        }
        try await enter(session)
    }

    /// The first time, this makes the account.
    func signIn(google token: GoogleToken) async throws(CloudError) {
        do {
            try await enter(cloud.signIn(google: token, linking: nil), usesGoogle: true)
        } catch .needsPassword(let email) {
            unlinked = (email, token)
            throw .needsPassword(email: email)
        }
    }

    func sendReset(email: String) async throws(CloudError) {
        try await cloud.sendReset(email: email, locale: preferences.language.rawValue)
    }

    private func enter(_ session: Session, usesGoogle: Bool = false) async throws(CloudError) {
        // Only here, just after signing in, may the account's document be made.
        if try await cloud.read("", session) == nil {
            try await cloud.commit([.create("", [:], stamps: ["createdAt"])], session)
        }
        if agreed?.uid != session.uid { agreed = Agreed(uid: session.uid) }
        themes.keep { $0.owner == nil || $0.owner == session.uid }
        unlinked = nil
        self.usesGoogle = usesGoogle
        defaults.set(usesGoogle, forKey: "accountGoogle")
        remember(session)
        await sync(reading: true)
        follow()
    }

    private func remember(_ session: Session) {
        self.session = session
        email = session.email
        mustSignInAgain = false
        defaults.set(session.email, forKey: "accountEmail")
        defaults.removeObject(forKey: "accountEnded")
        // Without the keychain the session lasts until Patro quits.
        store { try? $0.save(session) }
    }

    /// Whether something here has not reached the account yet.
    var hasUnsent: Bool { session != nil && !pending().isEmpty }

    /// Sends what is waiting. False if some of it is still here: signing out would lose it.
    func sendBeforeSigningOut() async -> Bool {
        await sync(reading: false)
        return !hasUnsent
    }

    /// The account's themes leave this Mac. Everything else stays.
    func signOut() {
        let uid = agreed?.uid
        forget()
        agreed = nil
        themes.keep { $0.owner == nil || $0.owner != uid }
    }

    /// Keeps everything in place for when the person signs in again.
    private func endSession() {
        forget()
        mustSignInAgain = true
        defaults.set(true, forKey: "accountEnded")
    }

    private func forget() {
        stop()
        (heard, lastSent, mustRead) = (nil, nil, false)
        session = nil
        email = nil
        isWaiting = false
        usesGoogle = false
        mustSignInAgain = false
        for key in ["accountEmail", "accountEnded", "accountDeleting", "accountGoogle"] {
            defaults.removeObject(forKey: key)
        }
        store { $0.remove() }
    }

    /// Off the main thread, because the keychain may ask the person, and in order.
    private func store(_ work: @escaping @Sendable (any SessionStore) -> Void) {
        let (last, sessions) = (keychainWork, sessions)
        keychainWork = Task.detached {
            await last?.value
            work(sessions)
        }
    }

    // MARK: Deleting the account

    func delete(password: String) async throws(CloudError) {
        guard let email else { return }
        // The server only deletes an account just after signing in.
        try await delete(cloud.signIn(email: email, password: password))
    }

    func delete(google token: GoogleToken) async throws(CloudError) {
        // Asked before signing in, which would make an account for a new address.
        guard let email, token.email?.lowercased() == email.lowercased() else { throw .otherAccount }
        let fresh = try await cloud.signIn(google: token, linking: nil)
        guard fresh.uid == agreed?.uid else { throw .otherAccount }
        try await delete(fresh)
    }

    private func delete(_ fresh: Session) async throws(CloudError) {
        stop()
        remember(fresh)
        defaults.set(true, forKey: "accountDeleting")
        try await finishDeleting()
    }

    /// Goes on after being cut short: every step can be done twice.
    private func finishDeleting() async throws(CloudError) {
        await running?.value
        do {
            // From here on no device can save anything.
            try await call { cloud, session throws(CloudError) in
                try await cloud.commit([.delete("settings/shared"), .delete("")], session)
            }
            let ids = try await call { cloud, session throws(CloudError) in
                try await cloud.list("themes", session).map(\.id)
            }
            for start in stride(from: 0, to: ids.count, by: 8) {
                let writes = ids[start..<min(start + 8, ids.count)].flatMap { id -> [Write] in
                    [.delete(OwnTheme.path(id)), .delete(OwnTheme.picturePath(id))]
                }
                try await call { cloud, session throws(CloudError) in try await cloud.commit(writes, session) }
            }
            try await call { cloud, session throws(CloudError) in try await cloud.deleteUser(session) }
        } catch .accountGone {
            // Another try got this far.
        } catch .sessionEnded {
            // Some of it may still be there, so the person has to sign in and ask again. Their themes stay here.
            agreed = nil
            themes.disown()
            endSession()
            throw .sessionEnded
        }
        forget()
        agreed = nil
        themes.disown()
    }

    // MARK: Keeping up

    /// Makes sure of what is here when a window opens. With a live connection there is nothing to do. Without one it
    /// tries again, and also reads the account, at most once a minute.
    func refresh() {
        guard session != nil, !isLive, !defaults.bool(forKey: "accountDeleting") else { return }
        listen()
        guard lastRead.timeIntervalSinceNow < -60 else { return }
        Task { await sync(reading: true) }
    }

    /// A connection does not outlive a sleeping Mac, and nothing says so.
    func wake() {
        guard isLive else { return refresh() }
        isLive = false
        listen()
    }

    private func stop() {
        for task in [watch, next, listening] { task?.cancel() }
        isLive = false
    }

    private func listen() {
        listening?.cancel()
        listening = Task { [weak self] in
            var pause = 1.0
            while !Task.isCancelled {
                guard let isHeard = await self?.listenOnce() else { return }
                pause = isHeard ? 1 : min(pause * 2, 60)
                try? await Task.sleep(for: .seconds(pause), tolerance: .seconds(pause / 5))
            }
        }
    }

    /// Lasts as long as the connection. False if it never came about, nil when there is no more account to listen to.
    private func listenOnce() async -> Bool? {
        var isHeard = false
        do {
            let session = try await call { _, session throws(CloudError) in session }
            for try await snapshot in cloud.listen(session, from: heard) {
                if Task.isCancelled { return nil }
                (heard, isLive, isHeard) = (snapshot, true, true)
                lastRead = .now
                await sync(snapshot: snapshot)
            }
        } catch CloudError.tokenExpired {
            session?.expires = .distantPast
        } catch CloudError.sessionEnded {
            if !Task.isCancelled { endSession() }
            return nil
        } catch CloudError.accountGone {
            if !Task.isCancelled { signOut() }
            return nil
        } catch {
            // Tried again soon.
        }
        if Task.isCancelled { return nil }
        isLive = false
        return isHeard
    }

    private func follow() {
        watch?.cancel()
        let preferences = preferences
        watch = Task { [weak self] in
            for await _ in Observations({ (preferences.shared, preferences.themes.own) }) {
                // Settings that change together go together.
                self?.schedule(after: .milliseconds(200))
            }
        }
        listen()
    }

    private func schedule(after delay: Duration) {
        next?.cancel()
        next = Task { [weak self] in
            guard (try? await Task.sleep(for: delay, tolerance: delay / 5)) != nil else { return }
            await self?.sync(reading: false)
        }
    }

    /// One at a time. A call during another waits for it and then looks again.
    func sync(reading: Bool = false, snapshot: Snapshot? = nil) async {
        while let running { await running.value }
        // While the account is being deleted, its missing documents mean nothing.
        guard session != nil, !defaults.bool(forKey: "accountDeleting") else { return }
        let task = Task { await run(reading: reading, snapshot: snapshot) }
        running = task
        await task.value
        if running == task { running = nil }
    }

    private func run(reading: Bool, snapshot: Snapshot?) async {
        defer { running = nil }
        do {
            if let snapshot {
                mustRead = true
                try await take(snapshot)
            } else if reading || mustRead || agreed?.settings == nil {
                try await read()
            }
            mustRead = false
            try await send()
            failures = 0
            isWaiting = false
        } catch .sessionEnded {
            endSession()
        } catch .accountGone {
            signOut()
        } catch {
            isWaiting = true
            failures += 1
            // Soon at first, for a hiccup, and at most an hour later.
            schedule(after: .seconds(min(2 * pow(2, Double(failures - 1)), 3600)))
        }
    }

    /// Calls the server with a token that works.
    @discardableResult private func call<Answer: Sendable>(
        _ work: (any Cloud, Session) async throws(CloudError) -> Answer
    ) async throws(CloudError) -> Answer {
        guard var session else { throw .sessionEnded }
        for attempt in 0...1 {
            if attempt == 1 || session.expires < .now {
                let old = session
                session = try await cloud.renew(old)
                // Signed out or in again in the meantime.
                guard self.session?.uid == old.uid else { throw .sessionEnded }
                if session.refresh == old.refresh { self.session = session } else { remember(session) }
            }
            do {
                return try await work(cloud, session)
            } catch .tokenExpired {
                continue
            }
        }
        throw .sessionEnded
    }

    // MARK: From the account

    private func read() async throws(CloudError) {
        let settings = try await call { cloud, session throws(CloudError) in
            try await cloud.read("settings/shared", session)?.fields ?? [:]
        }
        let documents = try await call { cloud, session throws(CloudError) in try await cloud.list("themes", session) }
        try await take(settings, documents)
    }

    private func take(_ snapshot: Snapshot) async throws(CloudError) {
        // Without the last change from here, it would undo that for a moment. A newer one follows.
        if let lastSent, let time = snapshot.time, time < lastSent { return }
        if !snapshot.isAccount { throw .accountGone }
        try await take(snapshot.settings, snapshot.themes.values.sorted { $0.id < $1.id })
    }

    private func take(_ stored: Merge.Settings, _ documents: [Document]) async throws(CloudError) {
        let settings = stored.filter { Preferences.sharedFields.contains($0.key) }
        var remote: [OwnTheme] = []
        for document in documents {
            guard var theme = OwnTheme(document) else { continue }
            if let art = theme.art { theme.art?.aspect = try await aspect(of: art.picture, theme.id) }
            theme.owner = session?.uid
            remote.append(theme)
        }
        guard var agreed, session?.uid == agreed.uid else { return }
        lastRead = .now

        // Nothing waits from here on, so nothing can change in between.
        let merged = Merge.settings(local: preferences.shared, base: agreed.settings, remote: settings)
        let kept = Merge.themes(local: themes.own, base: agreed.themes, remote: remote)
        themes.replace(with: kept)
        preferences.take(merged)
        // A value this version does not know stays as it is, here and there.
        let now = preferences.shared
        agreed.settings = settings.merging(now.filter { merged[$0.key] == settings[$0.key] }) { $1 }
        for (field, value) in merged where settings[field] == value && now[field] == nil {
            agreed.settings?[field] = nil
        }
        agreed.themes = Dictionary(uniqueKeysWithValues: remote.map { ($0.id, $0) })
        // The server also says when nothing changed, which is not worth a write to the disk.
        if agreed != self.agreed { self.agreed = agreed }
    }

    /// Fetches a picture that is not here yet.
    private func aspect(of version: String, _ id: String) async throws(CloudError) -> Double {
        if let aspect = themes.aspect(of: version) { return aspect }
        let document = try await call { cloud, session throws(CloudError) in
            try await cloud.read(OwnTheme.picturePath(id), session)
        }
        guard document?.fields["version"]?.string == version, let data = document?.fields["data"]?.bytes else {
            return 1
        }
        await themes.store(data, as: version)
        return themes.aspect(of: version) ?? 1
    }

    // MARK: To the account

    private struct Pending {
        var settings: [String: Value?] = [:]
        var themes: [OwnTheme] = []
        var deleted: [String] = []

        var isEmpty: Bool { settings.isEmpty && themes.isEmpty && deleted.isEmpty }
    }

    private func pending() -> Pending {
        guard let agreed else { return Pending() }
        let own = themes.own.filter { $0.owner == nil || $0.owner == agreed.uid }
        let ids = Set(own.map(\.id))
        return Pending(
            settings: agreed.settings.map { Merge.changes(from: $0, to: preferences.shared) } ?? [:],
            themes: own.filter { theme in
                func isSame(_ other: OwnTheme?) -> Bool { other.map(theme.isStoredLike) ?? false }
                return !isSame(agreed.themes[theme.id]) && !isSame(agreed.refused[theme.id])
            },
            deleted: agreed.themes.keys.filter { !ids.contains($0) }.sorted())
    }

    private func send() async throws(CloudError) {
        let pending = pending()
        guard !pending.isEmpty, let uid = agreed?.uid else { return }
        if !pending.settings.isEmpty {
            // Refused changes are dropped. The next read brings back what the account has.
            var changes = pending.settings
            var lists: [String: ListChange] = [:]
            let places = Merge.listChange(
                from: agreed?.settings?[Merge.places]?.strings, to: changes[Merge.places]??.strings)
            if let places {
                changes[Merge.places] = nil
                lists[Merge.places] = places
            }
            _ = try await commit([.merge("settings/shared", changes, lists: lists)])
            for (field, value) in pending.settings { agreed?.settings?[field] = value }
        }
        for id in pending.deleted {
            _ = try await commit([.delete(OwnTheme.path(id)), .delete(OwnTheme.picturePath(id))])
            agreed?.themes[id] = nil
        }
        for theme in pending.themes {
            // Marked first: from here on it belongs to this account, whatever happens.
            themes.own(theme.id, by: uid)
            let base = agreed?.themes[theme.id]
            var picture: PictureFile?
            if let version = theme.art?.picture, version != base?.art?.picture {
                picture = await themes.file(version)
            }
            // Without its file the server would refuse it.
            let isWhole = picture != nil || theme.art?.picture == base?.art?.picture || theme.art == nil
            if isWhole, try await commit(theme.writes(from: base, picture: picture)) {
                agreed?.themes[theme.id] = theme
                agreed?.refused[theme.id] = nil
            } else {
                agreed?.refused[theme.id] = theme
            }
        }
    }

    /// False when the server will never take it.
    private func commit(_ writes: [Write]) async throws(CloudError) -> Bool {
        guard !writes.isEmpty else { return true }
        do {
            let time = try await call { cloud, session throws(CloudError) in try await cloud.commit(writes, session) }
            if let time { lastSent = time }
            return true
        } catch .refused {
        } catch .missing {
        }
        // Everything is refused once the account was deleted on another device.
        let account = try await call { cloud, session throws(CloudError) in try await cloud.read("", session) }
        if account == nil { throw .accountGone }
        return false
    }
}
