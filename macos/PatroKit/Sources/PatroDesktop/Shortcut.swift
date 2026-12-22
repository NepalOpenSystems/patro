import AppKit
import Carbon.HIToolbox

/// A key with at least one of Control, Option and Command.
public struct Shortcut: Hashable, Sendable {
    public let keyCode: UInt16
    public let modifiers: NSEvent.ModifierFlags
    public let key: String

    public static let standard = Shortcut(keyCode: UInt16(kVK_ANSI_P), modifiers: [.option, .command], key: "P")

    private static let symbols: [(NSEvent.ModifierFlags, String, Int)] = [
        (.control, "⌃", controlKey), (.option, "⌥", optionKey), (.shift, "⇧", shiftKey), (.command, "⌘", cmdKey),
    ]

    public static func == (a: Shortcut, b: Shortcut) -> Bool { a.stored == b.stored }
    public func hash(into hasher: inout Hasher) { hasher.combine(stored) }

    init(keyCode: UInt16, modifiers: NSEvent.ModifierFlags, key: String) {
        self.keyCode = keyCode
        self.modifiers = modifiers.intersection([.control, .option, .shift, .command])
        self.key = key
    }

    /// Nil unless the press is one letter or digit with a modifier.
    init?(keyCode: UInt16, modifiers: NSEvent.ModifierFlags, characters: String?) {
        guard !modifiers.isDisjoint(with: [.control, .option, .command]),
            let character = characters?.first, characters?.count == 1, character.isLetter || character.isNumber
        else { return nil }
        self.init(keyCode: keyCode, modifiers: modifiers, key: character.uppercased())
    }

    init?(stored: String) {
        let parts = stored.split(separator: " ")
        guard parts.count == 3, let code = UInt16(parts[0]), let flags = UInt(parts[1]) else { return nil }
        self.init(keyCode: code, modifiers: NSEvent.ModifierFlags(rawValue: flags), key: String(parts[2]))
    }

    var stored: String { "\(keyCode) \(modifiers.rawValue) \(key)" }

    public var label: String {
        (Self.symbols.filter { modifiers.contains($0.0) }.map(\.1) + [key]).joined(separator: " ")
    }

    fileprivate var carbonModifiers: UInt32 {
        UInt32(Self.symbols.filter { modifiers.contains($0.0) }.reduce(0) { $0 | $1.2 })
    }
}

/// A shortcut that works from any app. The system calls it, so nothing watches the keyboard and no permission is needed.
@MainActor
final class GlobalShortcut {
    private let action: () -> Void
    private var handler: EventHandlerRef?
    private var hotKey: EventHotKeyRef?

    init(action: @escaping () -> Void) {
        self.action = action
        var event = EventTypeSpec(eventClass: OSType(kEventClassKeyboard), eventKind: UInt32(kEventHotKeyPressed))
        InstallEventHandler(
            GetApplicationEventTarget(),
            { _, _, context in
                guard let context else { return OSStatus(eventNotHandledErr) }
                let address = UInt(bitPattern: context)
                MainActor.assumeIsolated {
                    guard let pointer = UnsafeRawPointer(bitPattern: address) else { return }
                    Unmanaged<GlobalShortcut>.fromOpaque(pointer).takeUnretainedValue().action()
                }
                return noErr
            }, 1, &event, Unmanaged.passUnretained(self).toOpaque(), &handler)
    }

    /// Replaces the current shortcut; nil turns it off. False when the system refuses it.
    @discardableResult
    func set(_ shortcut: Shortcut?) -> Bool {
        if let hotKey { UnregisterEventHotKey(hotKey) }
        hotKey = nil
        guard let shortcut else { return true }
        let id = EventHotKeyID(signature: 0x5041_5452, id: 1)
        return RegisterEventHotKey(
            UInt32(shortcut.keyCode), shortcut.carbonModifiers, id, GetApplicationEventTarget(), 0, &hotKey) == noErr
    }

    isolated deinit {
        set(nil)
        if let handler { RemoveEventHandler(handler) }
    }
}
