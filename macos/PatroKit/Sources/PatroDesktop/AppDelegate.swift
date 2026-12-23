import AppKit
import Observation
import PatroCalendar
import PatroUI

@MainActor
public final class AppDelegate: NSObject, NSApplicationDelegate {
    private let preferences = Preferences()
    private var statusItem: StatusItem?
    private var panel: PopoverPanel?
    private var settings: SettingsWindow?
    private var pages: Pages?
    private lazy var account = Account(preferences: preferences)
    private lazy var invitation = Invitation()
    private lazy var settingsModel = SettingsModel(preferences: preferences, account: account)
    private var shortcut: GlobalShortcut?

    /// Starts the app. It never returns.
    public static func run() {
        let app = NSApplication.shared
        let delegate = AppDelegate()
        app.delegate = delegate
        app.setActivationPolicy(.accessory)
        withExtendedLifetime(delegate) { app.run() }
    }

    public func applicationDidFinishLaunching(_ notification: Notification) {
        statusItem = StatusItem(preferences: preferences) { [weak self] in self?.toggle() }
        let shortcut = GlobalShortcut { [weak self] in self?.toggle() }
        shortcut.set(preferences.shortcut)
        self.shortcut = shortcut
        followLook()
        NSApp.mainMenu = mainMenu()
        // Once the Mac has settled after login.
        Task(priority: .background) {
            try? await Task.sleep(for: .seconds(3), tolerance: .seconds(2))
            makePanel().prepare()
            await account.resume()
        }
        let center = NotificationCenter.default
        for name in [NSNotification.Name.NSSystemClockDidChange, .NSSystemTimeZoneDidChange, .NSCalendarDayChanged] {
            center.addObserver(self, selector: #selector(clockChanged), name: name, object: nil)
        }
        NSWorkspace.shared.notificationCenter.addObserver(
            self, selector: #selector(woke), name: NSWorkspace.didWakeNotification, object: nil)
    }

    /// Opening the app again, from Finder or Spotlight, shows the calendar.
    public func applicationShouldHandleReopen(_ sender: NSApplication, hasVisibleWindows: Bool) -> Bool {
        // Also how a click on a widget arrives.
        makePanel().open(under: statusItem?.button)
        return false
    }

    /// The day notification comes on another thread.
    @objc private nonisolated func clockChanged() {
        Task { @MainActor in
            TimeZone.ReferenceType.resetSystemTimeZone()
            let here = Place.forZone(.current)
            if here != preferences.here { preferences.here = here }
            statusItem?.update()
        }
    }

    @objc private nonisolated func woke() {
        clockChanged()
        Task { @MainActor in account.wake() }
    }

    private func toggle() { makePanel().toggle(under: statusItem?.button) }

    private func makePanel() -> PopoverPanel {
        if let panel { return panel }
        let model = PopoverModel(preferences: preferences, invitation: invitation)
        model.opened = { [weak self] in self?.account.refresh() }
        model.signUp = { [weak self] in
            self?.openPage(.account)
        }
        model.openSettings = { [weak self] in self?.showSettings($0) }
        model.quit = { NSApp.terminate(nil) }
        let panel = PopoverPanel(model: model)
        self.panel = panel
        return panel
    }

    @objc private func settingsChosen() { showSettings() }

    private func showSettings(_ pane: SettingsPane? = nil) {
        if settings == nil {
            let model = settingsModel
            model.setShortcut = { [weak self] in self?.shortcut?.set($0) ?? false }
            model.openPage = { [weak self] in self?.openPage($0) }
            let window = SettingsWindow(model: model)
            window.closed = { [weak self] in
                guard let self else { return }
                invitation.settingsClosed(preferences, isSignedIn: account.isSignedIn)
            }
            settings = window
        }
        if let pane { settings?.model.pane = pane }
        invitation.settingsOpened(preferences)
        account.refresh()
        settings?.show(beside: panel?.model.isOpen == true ? panel?.popoverFrame : nil)
    }

    private func openPage(_ page: Page) {
        // It would lie on top of the page.
        panel?.dismiss()
        let pages = pages ?? Pages(settings: settingsModel)
        self.pages = pages
        pages.open(page)
    }

    private func followLook() {
        NSApp.appearance = withObservationTracking {
            preferences.look.appearance
        } onChange: { [weak self] in
            Task { @MainActor in self?.followLook() }
        }
    }

    /// Never seen, but its keys work in the settings window.
    private func mainMenu() -> NSMenu {
        let app = NSMenu()
        app.addItem(withTitle: "Settings", action: #selector(settingsChosen), keyEquivalent: ",").target = self
        app.addItem(withTitle: "Close", action: #selector(NSWindow.performClose), keyEquivalent: "w")
        app.addItem(withTitle: "Quit Patro", action: #selector(NSApplication.terminate), keyEquivalent: "q")
        let edit = NSMenu(title: "Edit")
        edit.addItem(withTitle: "Undo", action: Selector(("undo:")), keyEquivalent: "z")
        edit.addItem(withTitle: "Cut", action: #selector(NSText.cut), keyEquivalent: "x")
        edit.addItem(withTitle: "Copy", action: #selector(NSText.copy(_:)), keyEquivalent: "c")
        edit.addItem(withTitle: "Paste", action: #selector(NSText.paste), keyEquivalent: "v")
        edit.addItem(withTitle: "Select All", action: #selector(NSText.selectAll), keyEquivalent: "a")
        let main = NSMenu()
        for menu in [app, edit] {
            let item = NSMenuItem()
            item.submenu = menu
            main.addItem(item)
        }
        return main
    }
}
