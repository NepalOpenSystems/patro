import SwiftUI

extension Path {
    /// Reads the drawing commands the design uses: M, L, H, V, C, S and Z, in both cases.
    package init(svg: String) {
        self.init()
        var scanner = SVGScanner(svg)
        var command: UInt8 = 0
        var at = CGPoint.zero
        var start = CGPoint.zero
        // The last control point, which S mirrors.
        var control: CGPoint?
        while let next = scanner.command(after: command) {
            command = next
            let relative = command >= UInt8(ascii: "a")
            let base = relative ? at : .zero
            func point() -> CGPoint { CGPoint(x: base.x + scanner.number(), y: base.y + scanner.number()) }
            let mirrored = control.map { CGPoint(x: 2 * at.x - $0.x, y: 2 * at.y - $0.y) } ?? at
            control = nil
            switch command | 0x20 {
            case UInt8(ascii: "m"):
                at = point()
                start = at
                move(to: at)
                // More pairs after a move are lines.
                command = relative ? UInt8(ascii: "l") : UInt8(ascii: "L")
            case UInt8(ascii: "l"):
                at = point()
                addLine(to: at)
            case UInt8(ascii: "h"):
                at.x = base.x + scanner.number()
                addLine(to: at)
            case UInt8(ascii: "v"):
                at.y = base.y + scanner.number()
                addLine(to: at)
            case UInt8(ascii: "c"):
                let (a, b, end) = (point(), point(), point())
                addCurve(to: end, control1: a, control2: b)
                (at, control) = (end, b)
            case UInt8(ascii: "s"):
                let (b, end) = (point(), point())
                addCurve(to: end, control1: mirrored, control2: b)
                (at, control) = (end, b)
            case UInt8(ascii: "z"):
                closeSubpath()
                at = start
            default:
                assertionFailure("Unknown path command \(Character(Unicode.Scalar(command)))")
                return
            }
        }
    }
}

private struct SVGScanner {
    private let bytes: [UInt8]
    private var i = 0

    init(_ text: String) { bytes = Array(text.utf8) }

    private mutating func skipSpace() {
        while i < bytes.count, bytes[i] == UInt8(ascii: " ") || bytes[i] == UInt8(ascii: ",") { i += 1 }
    }

    /// The next command letter, or the last one again when numbers follow. Nil at the end.
    mutating func command(after last: UInt8) -> UInt8? {
        skipSpace()
        guard i < bytes.count else { return nil }
        guard bytes[i] >= UInt8(ascii: "A") else { return last | 0x20 == UInt8(ascii: "z") || last == 0 ? nil : last }
        defer { i += 1 }
        return bytes[i]
    }

    mutating func number() -> Double {
        skipSpace()
        let start = i
        var hasDot = false
        while i < bytes.count {
            let c = bytes[i]
            if c == UInt8(ascii: "."), !hasDot {
                hasDot = true
            } else if !(c == UInt8(ascii: "-") && i == start || (UInt8(ascii: "0")...UInt8(ascii: "9")).contains(c)) {
                break
            }
            i += 1
        }
        return Double(String(decoding: bytes[start..<i], as: UTF8.self)) ?? 0
    }
}
