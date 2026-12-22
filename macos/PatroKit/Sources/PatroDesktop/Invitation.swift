import Foundation
import Observation
import PatroCalendar
import PatroSync
import PatroUI
import SwiftUI

/// Decides when to mention the account: once, from the second day, after two changes worth keeping.
@MainActor @Observable
final class Invitation {
    private(set) var isShown = false

    @ObservationIgnored private let store: UserDefaults
    @ObservationIgnored private var before: Kept?

    private struct Kept {
        let settings: Merge.Settings
        let themes: Set<OwnTheme>
        let usesHere: Bool

        @MainActor init(_ preferences: Preferences) {
            settings = preferences.shared
            themes = Set(preferences.themes.own)
            usesHere = preferences.usesHere
        }

        func changes(since old: Kept) -> Int {
            Merge.changes(from: old.settings, to: settings).count + themes.subtracting(old.themes).count
                + (usesHere == old.usesHere ? 0 : 1)
        }
    }

    init(store: UserDefaults = .standard, now: Date = .now) {
        self.store = store
        if store.object(forKey: "firstUse") == nil { store.set(now, forKey: "firstUse") }
        isShown = store.string(forKey: "accountInvitation") == "shown"
    }

    func settingsOpened(_ preferences: Preferences) { if before == nil { before = Kept(preferences) } }

    func settingsClosed(_ preferences: Preferences, isSignedIn: Bool, now: Date = .now) {
        guard let old = before else { return }
        before = nil
        guard !isSignedIn, store.object(forKey: "accountInvitation") == nil else { return }
        let changes = store.integer(forKey: "keptChanges") + Kept(preferences).changes(since: old)
        store.set(changes, forKey: "keptChanges")
        let first = store.object(forKey: "firstUse") as? Date ?? now
        guard changes >= 2, !Calendar.current.isDate(first, inSameDayAs: now), now > first else { return }
        store.set("shown", forKey: "accountInvitation")
        isShown = true
    }

    /// Closing it means no, and it never comes back.
    func answer() {
        store.set("answered", forKey: "accountInvitation")
        isShown = false
    }
}

/// Stands where the day's details are, so nothing moves and no date is covered.
struct InvitationCard: View {
    let model: PopoverModel
    let palette: Palette

    var body: some View {
        let language = model.preferences.language
        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 0) {
                Text(language("यो सजावट जोगाउनुहोस्", "Keep it on every device")).type(15.5, .bold, line: 20)
                    .minimumScaleFactor(0.8)
                Text(language("निःशुल्क खाताले सबैतिर पुर्‍याउँछ", "Free, and your settings follow you")).type(13, line: 17)
                    .minimumScaleFactor(0.8)
                    .foregroundStyle(palette.mute)
            }
            Spacer(minLength: 0)
            Button {
                model.invitation?.answer()
                model.signUp()
            } label: {
                Text(language("खाता खोल्ने", "Sign up")).type(14.5, .bold).padding(.top, 3).padding(.horizontal, 13)
                    .frame(height: 34)
                    .foregroundStyle(.white)
                    .background(palette.accent, in: .rect(cornerRadius: 10))
            }
            .buttonStyle(PressStyle())
            .fixedSize()
            Button {
                model.invitation?.answer()
            } label: {
                LineIcon("M4 4l8 8M12 4l-8 8", box: 16, width: 1.8).frame(width: 24, height: 34)
                    .foregroundStyle(palette.mute)
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(language("अहिले होइन", "Not now"))
        }
        .padding(.top, 10)
        .overlay(alignment: .top) { palette.line.frame(height: 1) }
        .padding(.leading, 22)
        .padding(.trailing, 14)
        .padding(.bottom, 14)
        .frame(height: 65)
    }
}
