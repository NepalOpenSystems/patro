import AppKit
import PatroCalendar
import PatroUI
import SwiftUI
import Synchronization
import Testing

@testable import PatroDesktop
@testable import PatroSync

/// A server in memory, as strict as the tests need. Set PATRO_EMULATOR to 127.0.0.1 to use the Firebase emulators
/// with the real rules instead.
private final class MemoryCloud: Cloud {
    struct State {
        var users: [String: (password: String, uid: String)] = [:]
        var documents: [String: [String: Value]] = [:]
        var google: Set<String> = []
        var isDown = false
        /// Counts the commits.
        var clock = 0
        var listeners: [(uid: String, heard: AsyncThrowingStream<Snapshot, any Error>.Continuation)] = []

        func snapshot(_ uid: String) -> Snapshot {
            var now = Snapshot()
            now.isAccount = documents[uid + "/"] != nil
            now.settings = documents[uid + "/settings/shared"] ?? [:]
            for (path, fields) in documents where path.hasPrefix(uid + "/themes/") {
                let id = String(path.dropFirst(uid.count + 8))
                now.themes[id] = PatroSync.Document(id: id, fields: fields)
            }
            now.time = ServerTime(String(format: "%09d", clock))
            return now
        }
        var stopsAfterCommit = false
    }

    let state = Mutex(State())

    func signUp(email: String, password: String) async throws(CloudError) -> Session {
        let uid = UUID().uuidString
        let isNew = state.withLock { state in
            guard state.users[email] == nil else { return false }
            state.users[email] = (password, uid)
            return true
        }
        guard isNew else { throw .emailTaken }
        return try await signIn(email: email, password: password)
    }

    func signIn(email: String, password: String) async throws(CloudError) -> Session {
        guard let user = state.withLock({ $0.users[email] }), user.password == password else { throw .wrongPassword }
        return try await renew(Session(uid: user.uid, email: email, refresh: "refresh"))
    }

    /// Like Firebase: an address with a confirmed Google account takes over, any other needs its password first.
    func signIn(google: GoogleToken, linking session: Session?) async throws(CloudError) -> Session {
        guard let email = google.email else { throw .refused }
        if let session { return session }
        if state.withLock({ $0.users[email] != nil && !$0.google.contains(email) }) {
            throw .needsPassword(email: email)
        }
        state.withLock { state in
            state.google.insert(email)
            if state.users[email] == nil { state.users[email] = (UUID().uuidString, UUID().uuidString) }
        }
        let uid = state.withLock { $0.users[email]?.uid } ?? ""
        return try await renew(Session(uid: uid, email: email, refresh: "refresh"))
    }

    func renew(_ session: Session) async throws(CloudError) -> Session {
        try check()
        guard state.withLock({ $0.users[session.email] != nil }) else { throw .accountGone }
        var session = session
        session.expires = .distantFuture
        return session
    }

    func sendReset(email: String, locale: String) async throws(CloudError) {}
    func sendConfirmation(_ session: Session, locale: String) async throws(CloudError) {}
    func deleteUser(_ session: Session) async throws(CloudError) {
        state.withLock { $0.users[session.email] = nil }
    }

    private func check() throws(CloudError) { if state.withLock({ $0.isDown }) { throw .unavailable } }
    private func path(_ path: String, _ session: Session) -> String { session.uid + "/" + path }

    func read(_ path: String, _ session: Session) async throws(CloudError) -> PatroSync.Document? {
        try check()
        return state.withLock { $0.documents[self.path(path, session)] }.map { PatroSync.Document(id: "", fields: $0) }
    }

    func list(_ path: String, _ session: Session) async throws(CloudError) -> [PatroSync.Document] {
        try check()
        let start = self.path(path, session) + "/"
        return state.withLock { state in
            state.documents.filter { $0.key.hasPrefix(start) }
                .map { PatroSync.Document(id: String($0.key.dropFirst(start.count)), fields: $0.value) }
        }
    }

    func listen(_ session: Session, from last: Snapshot?) -> AsyncThrowingStream<Snapshot, any Error> {
        AsyncThrowingStream { heard in
            state.withLock { state in
                guard !state.isDown else { return heard.finish(throwing: CloudError.unavailable) }
                state.listeners.append((session.uid, heard))
                heard.yield(state.snapshot(session.uid))
            }
        }
    }

    /// The network goes, and with it every connection.
    func goDown() {
        state.withLock { state in
            state.isDown = true
            for listener in state.listeners { listener.heard.finish(throwing: CloudError.unavailable) }
            state.listeners = []
        }
    }

    func commit(_ writes: [Write], _ session: Session) async throws(CloudError) -> ServerTime? {
        try check()
        let isTaken = state.withLock { state in
            var next = state.documents
            for write in writes {
                let at = path(write.path, session)
                switch write.kind {
                case .delete: next[at] = nil
                case .create where next[at] != nil: return false
                case .update where next[at] == nil: return false
                default:
                    guard let mask = write.mask else {
                        next[at] = write.fields
                        continue
                    }
                    for field in mask { next[at, default: [:]][field] = write.fields[field] }
                    for (field, change) in write.lists {
                        let list = next[at]?[field]?.strings ?? []
                        next[at, default: [:]][field] =
                            switch change {
                            case .append(let ids): .strings(list + ids.filter { !list.contains($0) })
                            case .remove(let ids): .strings(list.filter { !ids.contains($0) })
                            }
                    }
                }
            }
            guard writes.allSatisfy({ $0.kind == .delete }) || next[path("", session)] != nil else { return false }
            state.documents = next
            state.clock += 1
            for listener in state.listeners where listener.uid == session.uid {
                listener.heard.yield(state.snapshot(session.uid))
            }
            if state.stopsAfterCommit { (state.isDown, state.stopsAfterCommit) = (true, false) }
            return true
        }
        if !isTaken { throw .refused }
        return state.withLock { ServerTime(String(format: "%09d", $0.clock)) }
    }
}

private final class MemorySessions: SessionStore {
    private let kept = Mutex<Session?>(nil)
    func load() -> Session? { kept.withLock { $0 } }
    func save(_ session: Session) { kept.withLock { $0 = session } }
    func remove() { kept.withLock { $0 = nil } }
}

/// An account that never reaches a server, for pictures.
@MainActor
func account(_ preferences: Preferences, isSignedIn: Bool, usesGoogle: Bool = false) throws -> Account {
    let store = try #require(UserDefaults(suiteName: "patro-tests-\(UUID().uuidString)"))
    if isSignedIn { store.set("asmita@example.com", forKey: "accountEmail") }
    if usesGoogle { store.set(true, forKey: "accountGoogle") }
    return Account(preferences: preferences, cloud: MemoryCloud(), sessions: MemorySessions(), store: store)
}

@MainActor
struct AccountTests {
    private let memory = MemoryCloud()
    private let email = "\(UUID().uuidString.lowercased())@example.com"
    private let password = UUID().uuidString

    private static let emulator = ProcessInfo.processInfo.environment["PATRO_EMULATOR"]

    private func device() throws -> (Preferences, Account) {
        let preferences = try preferences()
        let cloud: any Cloud =
            Self.emulator.map { Firebase(project: "demo-patro", key: "demo", emulator: $0) } ?? memory
        let store = try #require(UserDefaults(suiteName: "patro-tests-\(UUID().uuidString)"))
        return (preferences, Account(preferences: preferences, cloud: cloud, sessions: MemorySessions(), store: store))
    }

    private func picture() throws -> ThemePicture {
        let image = NSImage(size: CGSize(width: 300, height: 200), flipped: false) { box in
            NSGradient(starting: .systemPink, ending: .systemTeal)?.draw(in: box, angle: 45)
            return true
        }
        return try #require(ThemePicture(drawing: image))
    }

    private func theme(_ name: String, _ picture: ThemePicture) -> OwnTheme {
        OwnTheme(
            id: ThemeMaker.newID(), name: name, hue: 200,
            art: ThemeArt(picture: ThemeMaker.newID(), aspect: picture.aspect, isCutOut: picture.isCutOut))
    }

    @Test func settingsAndThemesReachTheOtherDevice() async throws {
        let (first, account) = try device()
        first.language = .english
        first.toggle(.sydney)
        let picture = try picture()
        let made = theme("Village", picture)
        try first.themes.save(made, picture: picture)
        first.themes.use(.own(made))
        try await account.signUp(email: email, password: password)
        #expect(account.isSignedIn && !account.hasUnsent && !account.isWaiting)

        let (second, other) = try device()
        second.look = .dark
        second.language = .nepali
        try await other.signIn(email: email, password: password)
        #expect(second.language == .english)
        #expect(second.other?.id == "syd")
        #expect(second.themes.current.theme.id == made.id)
        #expect(second.themes.own.first?.art?.aspect == 1.5)
        #expect(second.themes.own.first.flatMap { second.themes.picture(of: $0) } != nil)

        // Each changes something else at the same time.
        second.typeface = .baloo
        var edited = try #require(second.themes.own.first)
        edited.art?.x = 90
        try second.themes.save(edited)
        await other.sync(reading: false)
        first.showsTithi = false
        first.toggle(.sydney)
        var renamed = try #require(first.themes.own.first)
        renamed.name = "My village"
        try first.themes.save(renamed)
        await account.sync(reading: true)
        await other.sync(reading: true)
        for preferences in [first, second] {
            #expect(preferences.look == .dark && preferences.typeface == .baloo && !preferences.showsTithi)
            #expect(preferences.other == nil)
            #expect(preferences.themes.own.first?.name == "My village" && preferences.themes.own.first?.art?.x == 90)
        }

        // The picture is taken away, then the whole theme.
        var bare = try #require(first.themes.own.first)
        bare.art = nil
        try first.themes.save(bare)
        await account.sync(reading: false)
        await other.sync(reading: true)
        #expect(second.themes.own.first?.art == nil && second.themes.own.count == 1)
        second.themes.remove(try #require(second.themes.own.first))
        await other.sync(reading: false)
        await account.sync(reading: true)
        #expect(first.themes.own.isEmpty && first.themes.current == .himal)
        #expect(!account.hasUnsent && !other.hasUnsent)
    }

    /// Waits for what another device did. It fails after three seconds.
    private func arrives(_ what: Comment, _ isHere: () -> Bool) async throws -> Duration {
        let clock = ContinuousClock()
        let start = clock.now
        while !isHere(), clock.now - start < .seconds(3) { try await Task.sleep(for: .milliseconds(5)) }
        #expect(isHere(), what)
        return clock.now - start
    }

    @Test func everySettingArrivesWhilePatroIsOpen() async throws {
        let (first, account) = try device()
        try await account.signUp(email: email, password: password)
        let (second, other) = try device()
        try await other.signIn(email: email, password: password)
        let doha = try #require(Place.byID("doh"))
        let picture = try picture()
        let made = theme("Village", picture)

        // Each change goes one way on one round and the other way on the next. Nobody asks for a sync.
        let changes: [(Comment, (Preferences) throws -> Void, (Preferences) -> Bool)] = [
            ("theme", { $0.themes.use(.drawn(.phewa)) }, { $0.themes.current.theme.id == "phewa" }),
            ("theme again", { $0.themes.use(.drawn(.lali)) }, { $0.themes.current.theme.id == "lali" }),
            ("language", { $0.language = .english }, { $0.language == .english }),
            ("language back", { $0.language = .nepali }, { $0.language == .nepali }),
            ("look", { $0.look = .dark }, { $0.look == .dark }),
            ("font", { $0.typeface = .baloo }, { $0.typeface == .baloo }),
            ("tithi", { $0.showsTithi = false }, { !$0.showsTithi }),
            ("holidays", { $0.showsHolidays = false }, { !$0.showsHolidays }),
            ("second date", { $0.showsSecondDate = false }, { !$0.showsSecondDate }),
            ("second clock", { $0.showsSecondClock = false }, { !$0.showsSecondClock }),
            ("a place", { $0.toggle(.sydney) }, { $0.others == [.sydney] }),
            ("another place", { $0.toggle(doha) }, { $0.others == [.sydney, doha] && $0.other == doha }),
            ("the place on the clock", { $0.show(.sydney) }, { $0.other == .sydney }),
            ("where it opens", { $0.opensWithOther = true }, { $0.opensWithOther }),
            (
                "the order of the places",
                { $0.take($0.shared.merging(["places": .strings(["ktm", "doh", "syd"])]) { $1 }) },
                { $0.others == [doha, .sydney] }
            ),
            ("a place taken away", { $0.toggle(.sydney) }, { $0.others == [doha] && $0.other == doha }),
            (
                "an own theme",
                {
                    try $0.themes.save(made, picture: picture)
                    $0.themes.use(.own(made))
                }, { $0.themes.current.theme.id == made.id && $0.themes.own.first.flatMap($0.themes.picture) != nil }
            ),
            ("an own theme deleted", { $0.themes.own.forEach($0.themes.remove) }, { $0.themes.own.isEmpty }),
        ]
        var slowest = Duration.zero
        for (from, to) in [(first, second), (second, first)] {
            for (what, change, isHere) in changes {
                try change(from)
                slowest = max(slowest, try await arrives(what) { isHere(to) })
                #expect(isHere(from), what)
            }
            for (preferences, name) in [(first, "first"), (second, "second")] {
                #expect(preferences.shared == first.shared, "\(name) differs")
            }
            // Back to the start for the other direction.
            from.take([:])
            _ = try await arrives("the start") { to.shared.isEmpty }
        }
        print("slowest:", slowest)
        #expect(slowest < .seconds(1.5))
        try await Task.sleep(for: .milliseconds(400))
        #expect(!account.hasUnsent && !other.hasUnsent)
    }

    @Test func placesAddedOnTwoDevicesBothStay() async throws {
        let (first, account) = try device()
        try await account.signUp(email: email, password: password)
        first.toggle(.sydney)
        await account.sync()
        let (second, other) = try device()
        try await other.signIn(email: email, password: password)
        first.toggle(try #require(Place.byID("doh")))
        second.toggle(try #require(Place.byID("nyc")))
        _ = try await arrives("both places") { first.others.count == 3 && second.others.count == 3 }
        #expect(Set(first.others.map(\.id)) == ["syd", "doh", "nyc"])
        #expect(first.others == second.others)
    }

    @Test func aDeletedAccountSignsTheOtherDeviceOutAtOnce() async throws {
        let (_, account) = try device()
        try await account.signUp(email: email, password: password)
        let (elsewhere, other) = try device()
        try await other.signIn(email: email, password: password)
        elsewhere.look = .dark
        try await account.delete(password: password)
        _ = try await arrives("signed out") { !other.isSignedIn }
        #expect(elsewhere.look == .dark)
    }

    @Test func signingOutTakesTheAccountsThemesAlong() async throws {
        let (preferences, account) = try device()
        try await account.signUp(email: email, password: password)
        try preferences.themes.save(OwnTheme(id: ThemeMaker.newID(), name: "Mine"))
        preferences.language = .english
        #expect(account.hasUnsent)
        #expect(await account.sendBeforeSigningOut())
        account.signOut()
        #expect(!account.isSignedIn && preferences.themes.own.isEmpty && preferences.language == .english)
        try await account.signIn(email: email, password: password)
        #expect(preferences.themes.own.map(\.name) == ["Mine"])
    }

    @Test func deletingTheAccountLeavesTheMacAsItIs() async throws {
        let (preferences, account) = try device()
        try await account.signUp(email: email, password: password)
        let picture = try picture()
        for index in 0..<9 { try preferences.themes.save(theme("Theme \(index)", picture), picture: picture) }
        await account.sync(reading: false)
        #expect(!account.hasUnsent)
        let (elsewhere, other) = try device()
        try await other.signIn(email: email, password: password)
        #expect(elsewhere.themes.own.count == 9)

        await #expect(throws: CloudError.wrongPassword) { try await account.delete(password: "something else") }
        #expect(account.isSignedIn)
        try await account.delete(password: password)
        #expect(!account.isSignedIn && preferences.themes.own.count == 9)
        #expect(preferences.themes.own.allSatisfy { $0.owner == nil })
        // The other device finds out when it wants to save something.
        elsewhere.look = .dark
        await other.sync(reading: false)
        #expect(!other.isSignedIn)
        await #expect(throws: CloudError.wrongPassword) {
            try await account.signIn(email: email, password: password)
        }
    }

    @Test func aDeletionCutShortGoesOnAndKeepsTheThemes() async throws {
        guard Self.emulator == nil else { return }
        let (preferences, account) = try device()
        try await account.signUp(email: email, password: password)
        try preferences.themes.save(OwnTheme(id: ThemeMaker.newID(), name: "Mine"))
        await account.sync(reading: false)
        // The account's own document is gone, and then the network.
        memory.state.withLock { state in
            state.stopsAfterCommit = true
        }
        await #expect(throws: CloudError.unavailable) { try await account.delete(password: password) }
        memory.state.withLock { $0.isDown = false }
        preferences.look = .dark
        await account.sync(reading: true)
        #expect(preferences.themes.own.count == 1)
        try await account.delete(password: password)
        #expect(!account.isSignedIn && preferences.themes.own.count == 1)
        #expect(memory.state.withLock { $0.documents.isEmpty && $0.users.isEmpty })
    }

    @Test func signingUpTwiceSignsInOrSaysSo() async throws {
        let (_, account) = try device()
        try await account.signUp(email: email, password: password)
        let (_, other) = try device()
        await #expect(throws: CloudError.emailTaken) {
            try await other.signUp(email: email, password: "another password")
        }
        try await other.signUp(email: email, password: password)
        #expect(other.isSignedIn)
    }

    /// Unsigned, which only the emulator takes.
    private func google(_ email: String) -> GoogleToken {
        func part(_ json: String) -> String {
            Data(json.utf8).base64EncodedString().replacing("+", with: "-").replacing("/", with: "_")
                .replacing("=", with: "")
        }
        let claims =
            #"{"iss":"https://accounts.google.com","sub":"\#(email)","email":"\#(email)","email_verified":true}"#
        return GoogleToken([part(#"{"alg":"none","typ":"JWT"}"#), part(claims), "x"].joined(separator: "."))
    }

    @Test func googleMakesAnAccountAndConfirmsItsDeletion() async throws {
        let (first, account) = try device()
        first.look = .dark
        try await account.signIn(google: google(email))
        #expect(account.isSignedIn && account.usesGoogle && account.email == email && !account.hasUnsent)
        let (second, other) = try device()
        try await other.signIn(google: google(email))
        #expect(second.look == .dark)
        await #expect(throws: CloudError.emailTaken) {
            try await other.signUp(email: email, password: password)
        }

        await #expect(throws: CloudError.otherAccount) {
            try await account.delete(google: google("someone-else@example.com"))
        }
        #expect(account.isSignedIn)
        try await account.delete(google: google(email))
        #expect(!account.isSignedIn && !account.usesGoogle)
    }

    @Test func googleAsksForThePasswordOfAnOlderAccount() async throws {
        guard Self.emulator == nil else { return }
        let (_, account) = try device()
        try await account.signUp(email: email, password: password)
        let (_, other) = try device()
        await #expect(throws: CloudError.needsPassword(email: email)) {
            try await other.signIn(google: google(email))
        }
        #expect(!other.isSignedIn)
        try await other.signIn(email: email, password: password)
        #expect(other.isSignedIn && !other.usesGoogle)
    }

    @Test func theSessionOutlivesARestart() async throws {
        let preferences = try preferences()
        let cloud: any Cloud =
            Self.emulator.map { Firebase(project: "demo-patro", key: "demo", emulator: $0) } ?? memory
        let store = try #require(UserDefaults(suiteName: "patro-tests-\(UUID().uuidString)"))
        let sessions = MemorySessions()
        let first = Account(preferences: preferences, cloud: cloud, sessions: sessions, store: store)
        try await first.signUp(email: email, password: password)
        // The keychain is written on its own.
        while sessions.load() == nil { await Task.yield() }

        let second = Account(preferences: preferences, cloud: cloud, sessions: sessions, store: store)
        #expect(second.isSignedIn)
        preferences.look = .dark
        await second.resume()
        _ = try await arrives("sent after the start") { !second.hasUnsent }
        #expect(second.isSignedIn && !second.isWaiting)

        sessions.remove()
        let third = Account(preferences: preferences, cloud: cloud, sessions: sessions, store: store)
        await third.resume()
        #expect(!third.isSignedIn && third.mustSignInAgain)
    }

    @Test func invitesOnceFromTheSecondDay() throws {
        let preferences = try preferences()
        let store = try #require(UserDefaults(suiteName: "patro-tests-\(UUID().uuidString)"))
        let today = Date.now
        let tomorrow = today.addingTimeInterval(86_400)
        let invitation = Invitation(store: store, now: today)
        func change(_ now: Date, isSignedIn: Bool = false, _ work: () -> Void) {
            invitation.settingsOpened(preferences)
            work()
            invitation.settingsClosed(preferences, isSignedIn: isSignedIn, now: now)
        }
        change(today) {
            preferences.look = .dark
            preferences.typeface = .noto
        }
        #expect(!invitation.isShown)
        change(tomorrow, isSignedIn: true) {}
        #expect(!invitation.isShown)
        change(tomorrow) {}
        #expect(invitation.isShown)
        invitation.answer()
        change(tomorrow) { preferences.look = .light }
        #expect(!invitation.isShown && !Invitation(store: store).isShown)
    }

    @Test func drawsThePage() throws {
        for face in Typeface.allCases {
            for language in Language.allCases {
                let preferences = try preferences()
                preferences.language = language
                preferences.typeface = face
                let dark = language == .english
                if face == .mukta { preferences.themes.use(.drawn(.phewa)) }
                for screen in [AccountPage.Screen.signUp, .signIn, .forgot, .account, .delete] {
                    let account = try account(preferences, isSignedIn: screen == .account || screen == .delete)
                    let page = AccountPage(account: account, preferences: preferences, screen: screen)
                        .environment(\.typeface, face).frame(height: 660)
                    try render(page, dark: dark, to: "account-\(screen)-\(language.rawValue)-\(face.rawValue)")
                }
                let google = AccountPage(
                    account: try account(preferences, isSignedIn: true, usesGoogle: true), preferences: preferences,
                    screen: .delete)
                try render(
                    google.environment(\.typeface, face).frame(height: 660), dark: dark,
                    to: "account-google-\(language.rawValue)-\(face.rawValue)")
                let store = try #require(UserDefaults(suiteName: "patro-tests-\(UUID().uuidString)"))
                store.set("shown", forKey: "accountInvitation")
                let model = PopoverModel(preferences: preferences, invitation: Invitation(store: store))
                try render(PopoverView(model: model), dark: dark, to: "invite-\(language.rawValue)-\(face.rawValue)")
            }
        }
    }

    @Test func changesWaitWhileThereIsNoNetwork() async throws {
        guard Self.emulator == nil else { return }
        let (preferences, account) = try device()
        try await account.signUp(email: email, password: password)
        memory.goDown()
        preferences.look = .dark
        await account.sync(reading: true)
        #expect(account.isWaiting && account.hasUnsent && preferences.look == .dark)
        memory.state.withLock { $0.isDown = false }
        await account.sync(reading: true)
        #expect(!account.isWaiting && !account.hasUnsent && preferences.look == .dark)
    }
}
