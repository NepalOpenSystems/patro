import AppKit
import PatroUI
import SwiftUI

/// The popover's window. It takes the keyboard without bringing the app to the front, like the system's own menus.
@MainActor
final class PopoverPanel: NSPanel {
    /// Room around the popover for its shadow.
    private static let margin = NSEdgeInsets(top: 6, left: 48, bottom: 70, right: 48)

    let model: PopoverModel
    private let anchor = PanelAnchor()
    private var outsideClicks: Any?
    private var clock: Timer?
    /// When it last closed because another window took over.
    private var lostKeys = Date.distantPast
    private weak var button: NSStatusBarButton?

    init(model: PopoverModel) {
        self.model = model
        let margin = Self.margin
        let size = CGSize(
            width: PopoverView.size.width + margin.left + margin.right,
            height: PopoverView.size.height + margin.top + margin.bottom)
        super.init(
            contentRect: CGRect(origin: .zero, size: size), styleMask: [.borderless, .nonactivatingPanel],
            backing: .buffered, defer: true)
        isOpaque = false
        backgroundColor = .clear
        hasShadow = false
        level = .popUpMenu
        collectionBehavior = [.canJoinAllSpaces, .fullScreenAuxiliary, .transient, .ignoresCycle]
        animationBehavior = .none
        isReleasedWhenClosed = false
        hidesOnDeactivate = false
        title = "Patro"
        NotificationCenter.default.addObserver(
            self, selector: #selector(appLeft), name: NSApplication.didResignActiveNotification, object: nil)
        let host = NSHostingView(rootView: PanelContent(model: model, anchor: anchor, margin: margin))
        host.sizingOptions = []
        host.safeAreaRegions = []
        contentView = host
    }

    override var canBecomeKey: Bool { true }

    /// Lays the popover out ahead of its first opening, which would otherwise take a fifth of a second.
    func prepare() {
        model.preferences.typeface.register()
        contentView?.layoutSubtreeIfNeeded()
        displayIfNeeded()
    }

    func toggle(under button: NSStatusBarButton?) {
        if model.isOpen { return dismiss() }
        // The click on the menu bar already took the keyboard away, which closed it.
        if Date.now.timeIntervalSince(lostKeys) < 0.3 { return }
        open(under: button)
    }

    /// Whether the pointer is on the menu bar item. A click there is the item's own to answer.
    private var isOnItem: Bool {
        guard let button, let window = button.window else { return false }
        return window.convertToScreen(button.convert(button.bounds, to: nil)).insetBy(dx: 0, dy: -4)
            .contains(NSEvent.mouseLocation)
    }

    func open(under button: NSStatusBarButton?) {
        guard let button, let window = button.window, let screen = window.screen ?? NSScreen.main, !model.isOpen
        else { return }
        self.button = button
        model.preferences.typeface.register()
        model.reset()
        let item = window.convertToScreen(button.convert(button.bounds, to: nil))
        let size = PopoverView.size
        let edge = screen.visibleFrame
        let left = min(max(item.midX - size.width * 0.6, edge.minX + 8), edge.maxX - size.width - 8)
        anchor.x = min(max((item.midX - left) / size.width, 0), 1)
        setFrameOrigin(
            CGPoint(x: left - Self.margin.left, y: item.minY - 2 - size.height - Self.margin.bottom))
        makeKeyAndOrderFront(nil)
        model.isOpen = true
        model.opened()
        // The button clears its highlight when the click ends.
        DispatchQueue.main.async { [weak self] in
            if self?.model.isOpen == true { button.highlight(true) }
        }
        outsideClicks = NSEvent.addGlobalMonitorForEvents(matching: [.leftMouseDown, .rightMouseDown]) {
            [weak self] _ in
            MainActor.assumeIsolated {
                guard let self, !self.isOnItem else { return }
                self.dismiss()
            }
        }
        let nextMinute = Date(timeIntervalSince1970: (Date.now.timeIntervalSince1970 / 60).rounded(.down) * 60 + 60)
        let clock = Timer(fire: nextMinute, interval: 60, repeats: true) { [weak self] _ in
            MainActor.assumeIsolated { self?.model.tick() }
        }
        clock.tolerance = 0.5
        RunLoop.main.add(clock, forMode: .common)
        self.clock = clock
    }

    func dismiss() {
        guard model.isOpen else { return }
        model.isOpen = false
        model.isMenuOpen = false
        button?.highlight(false)
        if let outsideClicks { NSEvent.removeMonitor(outsideClicks) }
        outsideClicks = nil
        clock?.invalidate()
        // After the fade.
        Task { [weak self] in
            try? await Task.sleep(for: .milliseconds(170))
            if let self, !self.model.isOpen { self.orderOut(nil) }
        }
    }

    override func resignKey() {
        super.resignKey()
        // The next window gets the keys right after this one lost them.
        DispatchQueue.main.async { [weak self] in
            guard let self, !isKeyWindow, !(NSApp.keyWindow is SettingsWindow) else { return }
            yield()
        }
    }

    @objc private func appLeft() { if !isKeyWindow { yield() } }

    private func yield() {
        guard model.isOpen else { return }
        if isOnItem { lostKeys = .now }
        dismiss()
    }

    /// Without the room for the shadow.
    var popoverFrame: CGRect {
        CGRect(
            origin: CGPoint(x: frame.minX + Self.margin.left, y: frame.minY + Self.margin.bottom),
            size: PopoverView.size)
    }

    override func cancelOperation(_ sender: Any?) {
        if model.isMenuOpen { model.isMenuOpen = false } else { dismiss() }
    }

    /// The app is not in front, so its menu does not see these keys.
    override func performKeyEquivalent(with event: NSEvent) -> Bool {
        guard event.modifierFlags.intersection(.deviceIndependentFlagsMask) == .command else {
            return super.performKeyEquivalent(with: event)
        }
        switch event.charactersIgnoringModifiers {
        case ",": model.openSettings(nil)
        case "q": model.quit()
        case "w": dismiss()
        default: return super.performKeyEquivalent(with: event)
        }
        return true
    }
}

/// Where the menu bar item is over the popover, 0 to 1. The popover grows out of it.
@MainActor @Observable
private final class PanelAnchor {
    var x = 0.6
}

private struct PanelContent: View {
    let model: PopoverModel
    let anchor: PanelAnchor
    let margin: NSEdgeInsets
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let isOpen = model.isOpen
        PopoverView(model: model)
            .background {
                RoundedRectangle(cornerRadius: 14).fill(.black)
                    .shadow(color: Color(hex: 0x080E28, opacity: 0.45), radius: 25, y: 18)
                RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0x080E28, opacity: 0.12), lineWidth: 2)
            }
            .compositingGroup()
            .scaleEffect(isOpen || reduceMotion ? 1 : 0.9, anchor: UnitPoint(x: anchor.x, y: 0))
            .animation(.spring(duration: 0.32, bounce: 0.28), value: isOpen)
            .opacity(isOpen ? 1 : 0)
            .animation(.easeInOut(duration: 0.16), value: isOpen)
            .padding(EdgeInsets(top: margin.top, leading: margin.left, bottom: margin.bottom, trailing: margin.right))
    }
}
