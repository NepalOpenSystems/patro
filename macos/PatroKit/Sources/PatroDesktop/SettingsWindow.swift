import AppKit
import PatroUI
import SwiftUI

/// The settings window. It is made when first opened and resizes to fit each pane.
@MainActor
final class SettingsWindow: NSWindow, NSWindowDelegate {
    let model: SettingsModel
    private var clock: Timer?
    var closed: () -> Void = {}

    init(model: SettingsModel) {
        self.model = model
        super.init(
            contentRect: CGRect(x: 0, y: 0, width: SettingsPane.width, height: model.height),
            styleMask: [.titled, .closable, .fullSizeContentView], backing: .buffered, defer: true)
        titlebarAppearsTransparent = true
        titleVisibility = .hidden
        isMovableByWindowBackground = true
        isReleasedWhenClosed = false
        collectionBehavior = [.moveToActiveSpace, .fullScreenNone]
        delegate = self
        // An empty toolbar gives the title bar the design's height.
        toolbar = NSToolbar()
        toolbarStyle = .unifiedCompact
        titlebarSeparatorStyle = .none
        let host = NSHostingView(rootView: SettingsView(model: model))
        host.sizingOptions = []
        host.safeAreaRegions = []
        contentView = host
        model.paneChanged = { [weak self] in self?.fit() }
        fit(animated: false)
        center()
    }

    /// The popover stays open, so that each choice shows in it at once. The window keeps out of its way.
    func show(beside popover: CGRect? = nil) {
        if let popover, let room = (screen ?? NSScreen.main)?.visibleFrame, frame.intersects(popover) || !isVisible {
            let left = popover.minX - 14 - frame.width
            let right = popover.maxX + 14
            if left >= room.minX {
                setFrameOrigin(CGPoint(x: left, y: popover.maxY - 14 - frame.height))
            } else if right + frame.width <= room.maxX {
                setFrameOrigin(CGPoint(x: right, y: popover.maxY - 14 - frame.height))
            }
        }
        if !isVisible { model.openings += 1 }
        title = model.preferences.language("पात्रो सेटिङ", "Patro Settings")
        model.refresh()
        NSApp.activate()
        makeKeyAndOrderFront(nil)
        clock?.invalidate()
        let clock = Timer(timeInterval: 10, repeats: true) { [weak self] _ in
            MainActor.assumeIsolated { self?.model.refresh() }
        }
        clock.tolerance = 2
        RunLoop.main.add(clock, forMode: .common)
        self.clock = clock
    }

    /// The top edge stays where it is.
    private func fit(animated: Bool = true) {
        var frame = frame
        frame.origin.y += frame.height - model.height
        frame.size = CGSize(width: SettingsPane.width, height: model.height)
        guard animated, isVisible, !NSWorkspace.shared.accessibilityDisplayShouldReduceMotion else {
            return setFrame(frame, display: true)
        }
        NSAnimationContext.runAnimationGroup { context in
            context.duration = 0.34
            context.timingFunction = CAMediaTimingFunction(controlPoints: 0.3, 1, 0.4, 1)
            animator().setFrame(frame, display: true)
        }
    }

    func windowDidResignKey(_ notification: Notification) { model.stopRecording() }

    func windowWillClose(_ notification: Notification) {
        model.stopRecording()
        clock?.invalidate()
        closed()
    }
}
