import AppKit
import Observation
import PatroCalendar
import PatroUI
import ServiceManagement

enum SettingsPane: String, CaseIterable {
    case general, bar, calendar, places, about

    static let width = 580.0

    /// The window's height, title bar included. General grows by the sign-up card.
    func height(withSync: Bool) -> Double {
        switch self {
        case .general: withSync ? 707 : 599
        case .bar: 489
        case .calendar: 409
        case .places: 532
        case .about: 695
        }
    }

    var icon: LineIcon.Name {
        switch self {
        case .general: .gear
        case .bar: .bar
        case .calendar: .calendar
        case .places: .globe
        case .about: .info
        }
    }

    func title(_ language: Language) -> String {
        switch self {
        case .general: language("सामान्य", "General")
        case .bar: language("मेनु बार", "Menu Bar")
        case .calendar: language("पात्रो", "Calendar")
        case .places: language("ठाउँहरू", "Places")
        case .about: language("बारेमा", "About")
        }
    }
}

/// The pages that open in a window of their own.
enum Page: CaseIterable { case themes, devices, openSource, dates, account, share }

@MainActor @Observable
public final class SettingsModel {
    let preferences: Preferences
    var pane = SettingsPane.general { didSet { paneChanged() } }
    private(set) var now: Date
    private(set) var opensAtLogin = false
    private(set) var isRecording = false
    private(set) var isShortcutTaken = false
    /// Counts the times the window has opened, for what starts afresh each time.
    var openings = 0

    let account: Account?
    /// Nil without a server to sign in to.
    var isSignedIn: Bool? { account?.isSignedIn }
    var height: Double { pane.height(withSync: isSignedIn != nil) }

    @ObservationIgnored var openPage: (Page) -> Void = { _ in }
    @ObservationIgnored var paneChanged: () -> Void = {}
    /// Turns the global shortcut on or off and says whether the system took it.
    @ObservationIgnored var setShortcut: (Shortcut?) -> Bool = { _ in true }
    @ObservationIgnored private var keys: Any?

    init(preferences: Preferences, account: Account? = nil, now: Date = .now) {
        self.preferences = preferences
        self.account = account
        self.now = now
    }

    func signUp() { openPage(.account) }

    func refresh(_ date: Date = .now) {
        now = date
        opensAtLogin = SMAppService.mainApp.status == .enabled
    }

    func setOpensAtLogin(_ on: Bool) {
        do {
            if on { try SMAppService.mainApp.register() } else { try SMAppService.mainApp.unregister() }
        } catch {
            // The person may have turned Patro off in System Settings, where only they can turn it back on.
            if on { SMAppService.openSystemSettingsLoginItems() }
        }
        refresh()
    }

    // MARK: Recording a shortcut

    func startRecording() {
        guard !isRecording else { return stopRecording() }
        isRecording = true
        // The old shortcut must not open the calendar while it is being replaced.
        _ = setShortcut(nil)
        keys = NSEvent.addLocalMonitorForEvents(matching: [.keyDown, .leftMouseDown]) { [weak self] event in
            MainActor.assumeIsolated { self?.record(event) ?? false } ? nil : event
        }
    }

    /// True when the press was used here.
    private func record(_ event: NSEvent) -> Bool {
        if event.type != .keyDown || event.keyCode == 48 {
            stopRecording()
            // The click only ends the recording, or a click on the button would start it again. Tab moves on.
            return event.type != .keyDown
        }
        if event.keyCode == 53 {
            stopRecording()
        } else if let shortcut = Shortcut(
            keyCode: event.keyCode, modifiers: event.modifierFlags, characters: event.charactersIgnoringModifiers)
        {
            finishRecording(shortcut)
        }
        return true
    }

    func finishRecording(_ shortcut: Shortcut) {
        let old = preferences.shortcut
        preferences.shortcut = shortcut
        stopRecording()
        if isShortcutTaken {
            preferences.shortcut = old
            _ = setShortcut(old)
        }
    }

    func stopRecording() {
        guard isRecording else { return }
        isRecording = false
        if let keys { NSEvent.removeMonitor(keys) }
        keys = nil
        isShortcutTaken = !setShortcut(preferences.shortcut)
    }
}
